package io.github.murtazanasir.speakr.data.repo

import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.view.Surface
import androidx.core.content.ContextCompat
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
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

data class PlaybackState(
    val recordingId: Long? = null,
    val title: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val error: String? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
) {
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val positionSec: Double get() = positionMs / 1000.0
    val videoAspectRatio: Float
        get() = if (videoWidth > 0 && videoHeight > 0) {
            (videoWidth.toFloat() / videoHeight.toFloat()).coerceIn(0.5f, 2.4f)
        } else {
            16f / 9f
        }
}

/**
 * Streams or caches recording audio locally and provides synchronized playback controls
 * (seek, ±15s skip, 0.5x–2.5x speed, and live position updates for transcript highlighting).
 */
class AudioPlayerController(
    private val context: Context,
    private val okHttp: OkHttpClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: MediaPlayer? = null
    private var tickerJob: Job? = null
    private var loadGeneration: Long = 0L
    private var currentSurface: Surface? = null
    private var surfaceOwnerRecordingId: Long? = null

    /**
     * Binds a [Surface] (inline TextureView or fullscreen dialog TextureView) so video frames
     * render directly from the active [MediaPlayer]. Re-binds immediately if this recording is
     * already loaded; otherwise remembered and applied as soon as preparation finishes.
     */
    fun attachVideoSurface(recordingId: Long, surface: Surface?) {
        currentSurface = surface
        surfaceOwnerRecordingId = if (surface != null) recordingId else null
        val mp = player ?: return
        if (_state.value.recordingId == recordingId) {
            runCatching { mp.setSurface(surface) }
        }
    }

    /**
     * Releases the video surface binding only if [surface] is still the active surface.
     * Checking identity prevents a closing inline TextureView from clobbering a newly
     * attached fullscreen TextureView (and vice versa).
     */
    fun detachVideoSurface(surface: Surface?) {
        if (surface != null && surface !== currentSurface) return
        currentSurface = null
        surfaceOwnerRecordingId = null
        runCatching { player?.setSurface(null) }
    }

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(speechAudioAttributes())
        .setOnAudioFocusChangeListener { change ->
            // A call or another player takes over; the system itself lowers the volume for short sounds
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause()
        }
        .build()
    private val headphonesRemoved = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = pause()
    }
    private var holdsAudio = false

    private fun startPlaying(mp: MediaPlayer): Boolean {
        if (audioManager.requestAudioFocus(focusRequest) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        if (!holdsAudio) {
            holdsAudio = true
            ContextCompat.registerReceiver(
                context, headphonesRemoved, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        mp.start()
        return true
    }

    private fun releaseAudio() {
        if (!holdsAudio) return
        holdsAudio = false
        audioManager.abandonAudioFocusRequest(focusRequest)
        context.unregisterReceiver(headphonesRemoved)
    }

    private fun pause() {
        if (_state.value.isPlaying) togglePlayPause()
    }

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    /**
     * High-frequency playback position stream (updated every 200ms while playing).
     * Kept separate from [state] so root composables ([AppRoot], [AdaptiveShell],
     * [RecordingDetailPane]) do not recompose 5x/sec while audio is playing.
     */
    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    fun loadAndPlay(
        recordingId: Long,
        title: String,
        streamUrl: String,
        headers: Map<String, String>,
        initialPositionSec: Double? = null,
    ) {
        if (_state.value.recordingId == recordingId && player != null && _state.value.error == null) {
            if (initialPositionSec != null) seekToSec(initialPositionSec)
            if (!_state.value.isPlaying) togglePlayPause()
            return
        }

        val gen = ++loadGeneration
        releasePlayer()
        val initialPosMs = ((initialPositionSec ?: 0.0) * 1000).toLong().coerceAtLeast(0L)
        _positionMs.value = initialPosMs
        _state.value = _state.value.copy(
            recordingId = recordingId,
            title = title,
            isPlaying = false,
            isBuffering = true,
            positionMs = initialPosMs,
            error = null,
            videoWidth = 0,
            videoHeight = 0,
        )

        scope.launch {
            val cached = existingCachedFile(recordingId)
            if (cached != null) {
                prepareAsyncFromFile(gen, cached, initialPositionSec)
            } else {
                // Fast pre-flight Range probe (<30ms) so missing/deleted audio (HTTP 404/410)
                // fails immediately instead of letting Android MediaPlayer retry 10x (~30s).
                val probeError = probeAudioStream(streamUrl, headers)
                if (gen != loadGeneration) return@launch
                if (probeError != null) {
                    _state.value = _state.value.copy(
                        isBuffering = false,
                        isPlaying = false,
                        error = probeError,
                    )
                    return@launch
                }
                // Stream directly over HTTP Range requests with prepareAsync() so playback
                // starts quickly without downloading the full file.
                prepareAsyncStreaming(gen, recordingId, streamUrl, headers, initialPositionSec)
            }
        }
    }

    /**
     * Checks that the remote audio endpoint is reachable and returns 200/206 before handing
     * the URL to Android's MediaPlayer (which otherwise retries HTTP 404 for ~30 seconds).
     */
    private suspend fun probeAudioStream(
        streamUrl: String,
        headers: Map<String, String>,
    ): String? = withContext(Dispatchers.IO) {
        try {
            val reqBuilder = Request.Builder()
                .url(streamUrl)
                .header("Range", "bytes=0-0")
            headers.forEach { (k, v) -> reqBuilder.header(k, v) }
            okHttp.newCall(reqBuilder.build()).execute().use { resp ->
                when (resp.code) {
                    200, 206 -> null
                    404, 410 -> "Audio file is not available on server"
                    401, 403 -> "Not authorized to play this audio"
                    else -> "Unable to load audio (HTTP ${resp.code})"
                }
            }
        } catch (e: Exception) {
            e.message ?: "Unable to reach server for audio playback"
        }
    }

    private fun prepareAsyncStreaming(
        gen: Long,
        recordingId: Long,
        streamUrl: String,
        headers: Map<String, String>,
        initialPositionSec: Double?,
    ) {
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(speechAudioAttributes())
                setDataSource(context, Uri.parse(streamUrl), headers)
                if (currentSurface != null && surfaceOwnerRecordingId == recordingId) {
                    runCatching { setSurface(currentSurface) }
                }
                setOnVideoSizeChangedListener { _, width, height ->
                    if (gen == loadGeneration && width > 0 && height > 0) {
                        _state.value = _state.value.copy(videoWidth = width, videoHeight = height)
                    }
                }
                setOnPreparedListener { ready ->
                    if (gen != loadGeneration) {
                        runCatching { ready.release() }
                        return@setOnPreparedListener
                    }
                    onPlayerPrepared(ready, initialPositionSec)
                }
                setOnCompletionListener { finished ->
                    if (gen != loadGeneration) return@setOnCompletionListener
                    val endMs = finished.duration.toLong().coerceAtLeast(0L)
                    _positionMs.value = endMs
                    _state.value = _state.value.copy(isPlaying = false, positionMs = endMs)
                    releaseAudio()
                    tickerJob?.cancel()
                }
                setOnErrorListener { failed, _, _ ->
                    if (gen != loadGeneration) {
                        runCatching { failed.release() }
                        return@setOnErrorListener true
                    }
                    // Fall back once to authenticated download + local file playback
                    // in case a reverse proxy or codec rejects MediaPlayer HTTP streaming.
                    releasePlayer()
                    scope.launch {
                        try {
                            val localFile = downloadOrGetCached(recordingId, streamUrl, headers)
                            if (gen == loadGeneration) {
                                prepareAsyncFromFile(gen, localFile, initialPositionSec)
                            }
                        } catch (e: Exception) {
                            if (gen == loadGeneration) {
                                _state.value = _state.value.copy(
                                    isBuffering = false,
                                    isPlaying = false,
                                    error = e.message ?: "Unable to play audio",
                                )
                            }
                        }
                    }
                    true
                }
            }
            player = mp
            mp.prepareAsync()
        } catch (e: Exception) {
            releasePlayer()
            scope.launch {
                try {
                    val localFile = downloadOrGetCached(recordingId, streamUrl, headers)
                    if (gen == loadGeneration) {
                        prepareAsyncFromFile(gen, localFile, initialPositionSec)
                    }
                } catch (fallbackErr: Exception) {
                    if (gen == loadGeneration) {
                        _state.value = _state.value.copy(
                            isBuffering = false,
                            isPlaying = false,
                            error = fallbackErr.message ?: e.message ?: "Unable to play audio",
                        )
                    }
                }
            }
        }
    }

    private fun prepareAsyncFromFile(
        gen: Long,
        localFile: File,
        initialPositionSec: Double?,
    ) {
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(speechAudioAttributes())
                setDataSource(context, Uri.fromFile(localFile))
                if (currentSurface != null && surfaceOwnerRecordingId == _state.value.recordingId) {
                    runCatching { setSurface(currentSurface) }
                }
                setOnVideoSizeChangedListener { _, width, height ->
                    if (gen == loadGeneration && width > 0 && height > 0) {
                        _state.value = _state.value.copy(videoWidth = width, videoHeight = height)
                    }
                }
                setOnPreparedListener { ready ->
                    if (gen != loadGeneration) {
                        runCatching { ready.release() }
                        return@setOnPreparedListener
                    }
                    onPlayerPrepared(ready, initialPositionSec)
                }
                setOnCompletionListener { finished ->
                    if (gen != loadGeneration) return@setOnCompletionListener
                    val endMs = finished.duration.toLong().coerceAtLeast(0L)
                    _positionMs.value = endMs
                    _state.value = _state.value.copy(isPlaying = false, positionMs = endMs)
                    releaseAudio()
                    tickerJob?.cancel()
                }
                setOnErrorListener { _, what, extra ->
                    if (gen == loadGeneration) {
                        _state.value = _state.value.copy(
                            isBuffering = false,
                            isPlaying = false,
                            error = "Audio playback error ($what/$extra)",
                        )
                    }
                    true
                }
            }
            player = mp
            mp.prepareAsync()
        } catch (e: Exception) {
            if (gen == loadGeneration) {
                _state.value = _state.value.copy(
                    isBuffering = false,
                    isPlaying = false,
                    error = e.message ?: "Unable to play audio",
                )
            }
        }
    }

    private fun onPlayerPrepared(mp: MediaPlayer, initialPositionSec: Double?) {
        if (currentSurface != null && surfaceOwnerRecordingId == _state.value.recordingId) {
            runCatching { mp.setSurface(currentSurface) }
        }
        val spd = _state.value.speed
        runCatching { mp.playbackParams = PlaybackParams().setSpeed(spd) }
        val dur = mp.duration.coerceAtLeast(0)
        val vw = runCatching { mp.videoWidth }.getOrDefault(0)
        val vh = runCatching { mp.videoHeight }.getOrDefault(0)
        if (initialPositionSec != null && initialPositionSec > 0 && dur > 0) {
            mp.seekTo((initialPositionSec * 1000).toInt().coerceIn(0, dur))
        }
        val started = startPlaying(mp)
        val posMs = mp.currentPosition.toLong().coerceAtLeast(0L)
        _positionMs.value = posMs
        _state.value = _state.value.copy(
            isBuffering = false,
            isPlaying = started,
            durationMs = dur.toLong(),
            positionMs = posMs,
            videoWidth = if (vw > 0) vw else _state.value.videoWidth,
            videoHeight = if (vh > 0) vh else _state.value.videoHeight,
        )
        startTicker()
    }

    private fun speechAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

    private fun existingCachedFile(recordingId: Long): File? {
        val target = File(File(context.cacheDir, "audio"), "rec_$recordingId.audio")
        if (target.exists() && target.length() > 1024) {
            target.setLastModified(System.currentTimeMillis())
            return target
        }
        return null
    }

    private suspend fun downloadOrGetCached(
        recordingId: Long,
        streamUrl: String,
        headers: Map<String, String>,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "audio").apply { mkdirs() }
        val target = File(dir, "rec_$recordingId.audio")
        if (target.exists() && target.length() > 1024) {
            target.setLastModified(System.currentTimeMillis())
            return@withContext target
        }
        val reqBuilder = Request.Builder().url(streamUrl)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        okHttp.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Audio HTTP ${resp.code}")
            val tmp = File(dir, "rec_$recordingId.tmp")
            resp.body?.byteStream()?.use { input ->
                tmp.outputStream().use { out -> input.copyTo(out) }
            } ?: throw IllegalStateException("Empty audio response")
            tmp.renameTo(target)
        }
        pruneAudioCache(dir, maxBytes = 150L * 1024L * 1024L)
        target
    }

    private fun pruneAudioCache(dir: File, maxBytes: Long) {
        val files = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".audio") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= maxBytes) break
            val len = file.length()
            if (file.delete()) total -= len
        }
    }

    fun togglePlayPause() {
        val mp = player ?: return
        if (_state.value.isBuffering) return
        if (mp.isPlaying) {
            mp.pause()
            releaseAudio()
            tickerJob?.cancel()
            val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
            _positionMs.value = pos
            _state.value = _state.value.copy(isPlaying = false, positionMs = pos)
        } else if (startPlaying(mp)) {
            _state.value = _state.value.copy(isPlaying = true)
            startTicker()
        }
    }

    fun seekToFraction(fraction: Float) {
        val mp = player ?: return
        val dur = mp.duration.takeIf { it > 0 } ?: return
        val target = (dur * fraction.coerceIn(0f, 1f)).toInt()
        mp.seekTo(target)
        _positionMs.value = target.toLong()
    }

    fun seekToSec(seconds: Double) {
        val mp = player ?: return
        val target = (seconds * 1000).toInt().coerceIn(0, mp.duration.coerceAtLeast(0))
        mp.seekTo(target)
        _positionMs.value = target.toLong()
    }

    fun skipBySec(deltaSec: Int) {
        val mp = player ?: return
        val next = (mp.currentPosition + deltaSec * 1000).coerceIn(0, mp.duration.coerceAtLeast(0))
        mp.seekTo(next)
        _positionMs.value = next.toLong()
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        _state.value = _state.value.copy(speed = clamped)
        player?.let { mp ->
            if (!_state.value.isBuffering) {
                val wasPlaying = mp.isPlaying
                runCatching { mp.playbackParams = PlaybackParams().setSpeed(clamped) }
                if (!wasPlaying && mp.isPlaying) mp.pause()
            }
        }
    }

    fun stop() {
        loadGeneration++
        releasePlayer()
        _positionMs.value = 0L
        _state.value = PlaybackState(speed = _state.value.speed)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val mp = player ?: break
                if (mp.isPlaying) {
                    _positionMs.value = mp.currentPosition.toLong().coerceAtLeast(0L)
                }
                delay(200)
            }
        }
    }

    private fun releasePlayer() {
        releaseAudio()
        tickerJob?.cancel()
        runCatching {
            player?.setSurface(null)
            player?.stop()
            player?.release()
        }
        player = null
    }
}
