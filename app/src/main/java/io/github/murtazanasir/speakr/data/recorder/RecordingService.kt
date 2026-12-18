package io.github.murtazanasir.speakr.data.recorder

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import io.github.murtazanasir.speakr.R
import io.github.murtazanasir.speakr.SpeakrApp
import io.github.murtazanasir.speakr.data.prefs.RecordingQuality
import io.github.murtazanasir.speakr.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RecorderState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitudes: List<Float> = emptyList(),
    val silenceWarning: Boolean = false,
    val currentFile: File? = null,
    val completedFile: File? = null,
    val completedDurationSec: Double = 0.0,
    val error: String? = null,
)

/**
 * Foreground microphone capture service with WakeLock, AAC/M4A encoding, pause/resume,
 * live amplitude waveform stream, and silence monitoring.
 */
class RecordingService : Service() {
    companion object {
        const val ACTION_START = "speakr.recorder.START"
        const val ACTION_PAUSE = "speakr.recorder.PAUSE"
        const val ACTION_RESUME = "speakr.recorder.RESUME"
        const val ACTION_STOP = "speakr.recorder.STOP"
        const val ACTION_CANCEL = "speakr.recorder.CANCEL"
        const val EXTRA_QUALITY = "quality"
        private const val NOTIFICATION_ID = 4101

        private val _state = MutableStateFlow(RecorderState())
        val state: StateFlow<RecorderState> = _state.asStateFlow()

        fun clearCompleted() {
            _state.value = _state.value.copy(completedFile = null, completedDurationSec = 0.0, error = null)
        }

        fun start(context: Context, quality: RecordingQuality) {
            val intent = Intent(context, RecordingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_QUALITY, quality.id)
            }
            context.startForegroundService(intent)
        }

        fun sendAction(context: Context, action: String) {
            context.startService(Intent(context, RecordingService::class.java).setAction(action))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recorder: MediaRecorder? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var meterJob: Job? = null
    private var outputFile: File? = null
    private var accumulatedMs: Long = 0L
    private var resumeEpochMs: Long = 0L
    private var quietTicks: Int = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val quality = RecordingQuality.fromId(intent.getStringExtra(EXTRA_QUALITY))
                beginRecording(quality)
            }
            ACTION_PAUSE -> pauseRecording()
            ACTION_RESUME -> resumeRecording()
            ACTION_STOP -> stopRecording(save = true)
            ACTION_CANCEL -> stopRecording(save = false)
        }
        return START_NOT_STICKY
    }

    private fun beginRecording(quality: RecordingQuality) {
        if (_state.value.isRecording) return
        try {
            val dir = File(filesDir, "recordings").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(dir, "speakr_$stamp.m4a")
            outputFile = file

            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(quality.bitrate)
            mr.setAudioSamplingRate(quality.sampleRate)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr

            acquireWakeLock()
            accumulatedMs = 0L
            resumeEpochMs = System.currentTimeMillis()
            quietTicks = 0

            val notif = buildNotification("Recording audio...", paused = false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIFICATION_ID, notif)
            }

            _state.value = RecorderState(
                isRecording = true,
                isPaused = false,
                elapsedMs = 0L,
                amplitudes = emptyList(),
                currentFile = file,
            )
            startMeter()
        } catch (e: Exception) {
            _state.value = RecorderState(error = e.message ?: "Unable to start microphone recording")
            stopSelf()
        }
    }

    private fun pauseRecording() {
        val mr = recorder ?: return
        if (!_state.value.isRecording || _state.value.isPaused) return
        runCatching { mr.pause() }
        accumulatedMs += (System.currentTimeMillis() - resumeEpochMs).coerceAtLeast(0L)
        meterJob?.cancel()
        _state.value = _state.value.copy(isPaused = true, elapsedMs = accumulatedMs)
        updateNotification("Recording paused", paused = true)
    }

    private fun resumeRecording() {
        val mr = recorder ?: return
        if (!_state.value.isRecording || !_state.value.isPaused) return
        runCatching { mr.resume() }
        resumeEpochMs = System.currentTimeMillis()
        quietTicks = 0
        _state.value = _state.value.copy(isPaused = false)
        updateNotification("Recording audio...", paused = false)
        startMeter()
    }

    private fun stopRecording(save: Boolean) {
        meterJob?.cancel()
        val elapsed = if (_state.value.isPaused) {
            accumulatedMs
        } else {
            accumulatedMs + (System.currentTimeMillis() - resumeEpochMs).coerceAtLeast(0L)
        }
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        releaseWakeLock()

        val file = outputFile
        outputFile = null
        if (!save) {
            file?.delete()
            _state.value = RecorderState()
        } else {
            _state.value = RecorderState(
                isRecording = false,
                completedFile = file,
                completedDurationSec = elapsed / 1000.0,
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startMeter() {
        meterJob?.cancel()
        meterJob = scope.launch {
            while (isActive && _state.value.isRecording && !_state.value.isPaused) {
                val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val normalized = (amp / 22000f).coerceIn(0.05f, 1f)
                if (amp < 450) quietTicks++ else quietTicks = 0
                val elapsed = accumulatedMs + (System.currentTimeMillis() - resumeEpochMs).coerceAtLeast(0L)
                val nextBars = (_state.value.amplitudes + normalized).takeLast(64)
                _state.value = _state.value.copy(
                    elapsedMs = elapsed,
                    amplitudes = nextBars,
                    silenceWarning = quietTicks >= 80, // ~12 seconds of continuous near-silence
                )
                delay(150)
            }
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Speakr::RecordingLock").apply {
            acquire(6 * 60 * 60 * 1000L) // Up to 6h continuous session
        }
    }

    private fun releaseWakeLock() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
    }

    private fun buildNotification(text: String, paused: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = android.net.Uri.parse("speakr://record")
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val toggleAction = PendingIntent.getService(
            this,
            1,
            Intent(this, RecordingService::class.java).setAction(if (paused) ACTION_RESUME else ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopAction = PendingIntent.getService(
            this,
            2,
            Intent(this, RecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, SpeakrApp.CHANNEL_RECORDING)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Speakr Recorder")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, if (paused) "Resume" else "Pause", toggleAction)
            .addAction(0, "Stop & Save", stopAction)
            .build()
    }

    private fun updateNotification(text: String, paused: Boolean) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(text, paused))
    }

    override fun onDestroy() {
        meterJob?.cancel()
        releaseWakeLock()
        super.onDestroy()
    }
}
