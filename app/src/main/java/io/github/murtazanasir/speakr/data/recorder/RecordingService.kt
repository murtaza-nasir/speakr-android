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
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import androidx.core.app.NotificationCompat
import io.github.murtazanasir.speakr.R
import io.github.murtazanasir.speakr.SpeakrApp
import io.github.murtazanasir.speakr.data.prefs.RecordingQuality
import io.github.murtazanasir.speakr.data.widget.RecordWidget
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
    /** Settings of the widget the recording was started from. */
    val preset: RecordPreset? = null,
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
        const val ACTION_ASK_DISCARD = "speakr.recorder.ASK_DISCARD"
        const val ACTION_KEEP = "speakr.recorder.KEEP"
        const val EXTRA_QUALITY = "quality"
        const val EXTRA_PRESET = "preset"
        const val EXTRA_OUTSIDE_APP = "outside_app"
        const val EXTRA_REVIEW = "review"
        private const val NOTIFICATION_ID = 4101
        private const val REVIEW_NOTIFICATION_ID = 4102

        /** Whether a title or notes are written in the Record tab; such a recording is not uploaded without a review. */
        @Volatile
        var hasDraft: Boolean = false

        private val _state = MutableStateFlow(RecorderState())
        val state: StateFlow<RecorderState> = _state.asStateFlow()

        fun clearCompleted() {
            _state.value = _state.value.copy(completedFile = null, completedDurationSec = 0.0, error = null)
        }

        /** outsideApp: started from a widget, the tile or the shortcut; the start and the stop are then felt as a vibration. */
        fun start(
            context: Context,
            quality: RecordingQuality,
            preset: RecordPreset? = null,
            outsideApp: Boolean = false,
        ) {
            val intent = Intent(context, RecordingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_QUALITY, quality.id)
                putExtra(EXTRA_PRESET, preset?.toJson())
                putExtra(EXTRA_OUTSIDE_APP, outsideApp)
            }
            context.startForegroundService(intent)
        }

        fun sendAction(context: Context, action: String) {
            context.startService(Intent(context, RecordingService::class.java).setAction(action))
        }

        /** Stops the recording from the Record tab, where it is always reviewed before the upload. */
        fun stopForReview(context: Context) {
            context.startService(
                Intent(context, RecordingService::class.java).setAction(ACTION_STOP).putExtra(EXTRA_REVIEW, true),
            )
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
    private var outsideApp: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val quality = RecordingQuality.fromId(intent.getStringExtra(EXTRA_QUALITY))
                beginRecording(
                    quality,
                    RecordPreset.fromJson(intent.getStringExtra(EXTRA_PRESET)),
                    intent.getBooleanExtra(EXTRA_OUTSIDE_APP, false),
                )
            }
            ACTION_PAUSE -> pauseRecording()
            ACTION_RESUME -> resumeRecording()
            ACTION_STOP -> stopRecording(save = true, review = intent.getBooleanExtra(EXTRA_REVIEW, false))
            ACTION_ASK_DISCARD -> showNotification(askDiscard = true)
            ACTION_KEEP -> showNotification()
            ACTION_CANCEL -> stopRecording(save = false)
        }
        return START_NOT_STICKY
    }

    private fun beginRecording(quality: RecordingQuality, preset: RecordPreset?, outsideApp: Boolean) {
        // Android ends the app when a service started for the foreground does not
        // show its notification, so this comes before anything that can fail.
        val foreground = runCatching {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(_state.value.isPaused, false),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        }
        if (_state.value.isRecording) return
        val file = File(
            File(filesDir, "recordings").apply { mkdirs() },
            "speakr_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.m4a",
        )
        var mr: MediaRecorder? = null
        try {
            foreground.getOrThrow()
            this.outsideApp = outsideApp
            // Before the microphone is open, so that it is not heard in the recording
            if (outsideApp) vibrate()
            mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
            mr.setOnErrorListener { _, _, _ -> stopRecording(save = true, review = true) }
            mr.prepare()
            mr.start()
            recorder = mr
            outputFile = file

            acquireWakeLock()
            accumulatedMs = 0L
            resumeEpochMs = SystemClock.elapsedRealtime()
            quietTicks = 0

            _state.value = RecorderState(isRecording = true, currentFile = file, preset = preset)
            startMeter()
            RecordWidget.updateAll(this)
        } catch (e: Exception) {
            runCatching { mr?.release() }
            file.delete()
            _state.value = RecorderState(error = e.message ?: "Unable to start microphone recording")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun pauseRecording() {
        val mr = recorder ?: return
        if (!_state.value.isRecording || _state.value.isPaused) return
        runCatching { mr.pause() }
        accumulatedMs += (SystemClock.elapsedRealtime() - resumeEpochMs)
        meterJob?.cancel()
        _state.value = _state.value.copy(isPaused = true, elapsedMs = accumulatedMs)
        showNotification()
        RecordWidget.updateAll(this)
    }

    private fun resumeRecording() {
        val mr = recorder ?: return
        if (!_state.value.isRecording || !_state.value.isPaused) return
        runCatching { mr.resume() }
        resumeEpochMs = SystemClock.elapsedRealtime()
        quietTicks = 0
        _state.value = _state.value.copy(isPaused = false)
        showNotification()
        RecordWidget.updateAll(this)
        startMeter()
    }

    private fun stopRecording(save: Boolean, review: Boolean = false) {
        val mr = recorder
        if (mr == null) {
            // Nothing is recorded, for example after the end of the process
            RecordWidget.updateAll(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        recorder = null
        meterJob?.cancel()
        val elapsed = if (_state.value.isPaused) {
            accumulatedMs
        } else {
            accumulatedMs + SystemClock.elapsedRealtime() - resumeEpochMs
        }
        // stop() fails when nothing was written yet; the file is then unusable
        val written = runCatching { mr.stop() }.isSuccess
        runCatching { mr.release() }
        releaseWakeLock()

        val file = outputFile
        outputFile = null
        val preset = _state.value.preset
        when {
            !save || file == null -> {
                file?.delete()
                _state.value = RecorderState()
            }
            !written -> {
                file.delete()
                _state.value = RecorderState(error = "Nothing was recorded")
                if (outsideApp) toast("Nothing was recorded")
            }
            else -> keep(PendingClip(file.absolutePath, elapsed / 1000.0, preset), review)
        }
        if (outsideApp) vibrate()
        RecordWidget.updateAll(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun keep(clip: PendingClip, review: Boolean) {
        val app = application as? SpeakrApp
        val upload = app != null && clip.preset?.uploadOnStop == true && !review && !hasDraft
        app?.graph?.pendingClips?.add(clip.copy(review = !upload))
        if (app != null && upload) {
            _state.value = RecorderState()
            app.graph.queuePresetClip(clip)
            if (outsideApp) toast("Recording saved. The upload is queued.")
        } else {
            _state.value = RecorderState(completedFile = File(clip.path), completedDurationSec = clip.durationSec)
            if (outsideApp && !review) {
                val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
                nm.notify(
                    REVIEW_NOTIFICATION_ID,
                    NotificationCompat.Builder(this, SpeakrApp.CHANNEL_TRANSCRIPTION)
                        .setSmallIcon(R.drawable.ic_launcher_monochrome)
                        .setContentTitle("Recording saved")
                        .setContentText("Open Speakr to review and upload it.")
                        .setContentIntent(openRecordTab())
                        .setAutoCancel(true)
                        .build(),
                )
            }
        }
    }

    private fun toast(message: String) = Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()

    private fun vibrate() {
        @Suppress("DEPRECATION")
        val vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return
        runCatching { vibrator.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE)) }
    }

    private fun startMeter() {
        meterJob?.cancel()
        meterJob = scope.launch {
            while (isActive && _state.value.isRecording && !_state.value.isPaused) {
                val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val normalized = (amp / 22000f).coerceIn(0.05f, 1f)
                if (amp < 450) quietTicks++ else quietTicks = 0
                val elapsed = accumulatedMs + (SystemClock.elapsedRealtime() - resumeEpochMs)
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

    private fun openRecordTab(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = android.net.Uri.parse("speakr://record")
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(requestCode: Int, name: String): PendingIntent = PendingIntent.getService(
        this,
        requestCode,
        Intent(this, RecordingService::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun buildNotification(paused: Boolean, askDiscard: Boolean): Notification {
        val builder = NotificationCompat.Builder(this, SpeakrApp.CHANNEL_RECORDING)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openRecordTab())
        if (askDiscard) {
            return builder
                .setContentTitle("Discard this recording?")
                .setContentText("The audio is deleted.")
                .addAction(0, "Discard", action(3, ACTION_CANCEL))
                .addAction(0, "Keep", action(4, ACTION_KEEP))
                .build()
        }
        return builder
            .setContentTitle("Speakr Recorder")
            .setContentText(if (paused) "Recording paused" else "Recording audio...")
            .setWhen(System.currentTimeMillis() - _state.value.elapsedMs)
            .setUsesChronometer(!paused)
            .addAction(0, if (paused) "Resume" else "Pause", action(1, if (paused) ACTION_RESUME else ACTION_PAUSE))
            .addAction(0, "Stop & Save", action(2, ACTION_STOP))
            .addAction(0, "Discard", action(5, ACTION_ASK_DISCARD))
            .build()
    }

    private fun showNotification(askDiscard: Boolean = false) {
        if (!_state.value.isRecording) return
        val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(_state.value.isPaused, askDiscard))
    }

    override fun onDestroy() {
        if (recorder != null) stopRecording(save = true)
        meterJob?.cancel()
        releaseWakeLock()
        super.onDestroy()
    }
}
