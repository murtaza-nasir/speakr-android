package io.github.murtazanasir.speakr

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import io.github.murtazanasir.speakr.data.recorder.PendingClip
import io.github.murtazanasir.speakr.data.recorder.PendingClips
import io.github.murtazanasir.speakr.data.recorder.RecordPreset
import io.github.murtazanasir.speakr.data.recorder.RecorderState
import io.github.murtazanasir.speakr.data.recorder.RecordingService
import io.github.murtazanasir.speakr.data.recorder.WidgetPresets
import io.github.murtazanasir.speakr.data.widget.RecordWidget
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Recordings started from a widget, the Quick Settings tile or the launcher shortcut. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuickRecordTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private lateinit var service: ServiceController<RecordingService>
    private val preset = RecordPreset("Lecture", listOf(3L, 5L), 7L, "en", uploadOnStop = false)

    @Before
    fun setUp() {
        service = Robolectric.buildService(RecordingService::class.java).create()
    }

    @After
    fun tearDown() {
        if (RecordingService.state.value.isRecording) send(RecordingService.ACTION_CANCEL)
        RecordingService.clearCompleted()
    }

    private fun send(action: String, edit: Intent.() -> Unit = {}) {
        val intent = Intent(context, RecordingService::class.java).setAction(action).apply(edit)
        service.get().onStartCommand(intent, 0, 1)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun start() = send(RecordingService.ACTION_START) {
        putExtra(RecordingService.EXTRA_PRESET, preset.toJson())
        putExtra(RecordingService.EXTRA_OUTSIDE_APP, true)
    }

    private fun notification(): Notification? =
        shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).getNotification(4101)
            ?: shadowOf(service.get()).lastForegroundNotification

    private fun actions() = notification()!!.actions.map { it.title.toString() }

    @Test
    fun presetIsKeptWithTheRecording() {
        start()
        assertTrue(RecordingService.state.value.isRecording)
        assertEquals(preset, RecordingService.state.value.preset)
        assertEquals(listOf("Pause", "Stop & Save", "Discard"), actions())
    }

    @Test
    fun discardIsAskedForAndKeepGoesOn() {
        start()
        val file = RecordingService.state.value.currentFile!!.apply { writeText("x") }
        send(RecordingService.ACTION_ASK_DISCARD)
        assertEquals(listOf("Discard", "Keep"), actions())
        assertTrue(RecordingService.state.value.isRecording)
        send(RecordingService.ACTION_KEEP)
        assertEquals(listOf("Pause", "Stop & Save", "Discard"), actions())
        send(RecordingService.ACTION_CANCEL)
        assertFalse(RecordingService.state.value.isRecording)
        assertFalse(file.exists())
    }

    @Test
    fun secondStartDoesNotReplaceTheRecording() {
        start()
        val file = RecordingService.state.value.currentFile
        send(RecordingService.ACTION_START)
        assertEquals(file, RecordingService.state.value.currentFile)
        assertEquals(preset, RecordingService.state.value.preset)
    }

    @Test
    fun stopWithoutARecordingIsHarmless() {
        send(RecordingService.ACTION_STOP)
        assertNull(RecordingService.state.value.completedFile)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }

    @Test
    fun clipsAreFoundAgainAfterARestart() {
        val kept = File(context.filesDir, "a.m4a").apply { writeText("x") }
        val gone = File(context.filesDir, "b.m4a")
        PendingClips(context).apply {
            add(PendingClip(kept.path, 12.5, preset))
            add(PendingClip(gone.path, 1.0))
        }
        assertEquals(listOf(PendingClip(kept.path, 12.5, preset)), PendingClips(context).clips.value)
        PendingClips(context).remove(kept.path)
        assertEquals(emptyList<PendingClip>(), PendingClips(context).clips.value)
    }

    @Test
    fun widgetShowsItsNameAndThenTheTime() {
        WidgetPresets(context)[11] = preset
        for (layout in listOf(R.layout.widget_record_small, R.layout.widget_record_wide)) {
            val idle = RecordWidget.build(context, 11, layout, RecorderState()).apply(context, FrameLayout(context))
            assertEquals("Lecture", idle.findViewById<TextView>(R.id.widget_name).text.toString())
            assertEquals("Start recording: Lecture", idle.contentDescription)
            assertEquals(View.GONE, idle.findViewById<View>(R.id.widget_time).visibility)

            val running = RecordWidget.build(context, 11, layout, RecorderState(isRecording = true, elapsedMs = 65_000))
                .apply(context, FrameLayout(context))
            assertEquals(View.GONE, running.findViewById<View>(R.id.widget_name).visibility)
            assertEquals("01:05", running.findViewById<TextView>(R.id.widget_time).text.toString())
            assertEquals("Stop recording", running.contentDescription)
        }
        WidgetPresets(context).move(11, 12)
        assertNull(WidgetPresets(context)[11])
        assertEquals(preset, WidgetPresets(context)[12])
    }
}
