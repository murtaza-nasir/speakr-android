package io.github.murtazanasir.speakr.ui.capture

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import io.github.murtazanasir.speakr.SpeakrApp
import io.github.murtazanasir.speakr.data.recorder.RecordPreset
import io.github.murtazanasir.speakr.data.recorder.RecordingService
import io.github.murtazanasir.speakr.data.recorder.WidgetPresets
import io.github.murtazanasir.speakr.ui.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Starts or stops a recording for the widgets, the Quick Settings tile and the
 * launcher shortcut, without a screen of its own. Android allows the microphone
 * only to an app that is in the foreground at the start of the recording, so
 * the activity stays until the recorder has started.
 */
class QuickRecordActivity : ComponentActivity() {
    private var asked = false
    private val askForMicrophone = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else closeWith("Microphone permission is required to record")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            // Recreated: the answer to the permission question still arrives, the rest has been done
            asked = savedInstanceState.getBoolean(KEY_ASKED)
            if (!asked) finish()
            return
        }
        val app = application as SpeakrApp
        when {
            RecordingService.state.value.isRecording -> {
                if (intent.action == ACTION_TOGGLE) {
                    RecordingService.sendAction(this, RecordingService.ACTION_STOP)
                    finish()
                } else {
                    openApp()
                }
            }
            !app.graph.sessionStore.session.value.isSignedIn -> openApp()
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                startRecording()
            else -> {
                asked = true
                askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_ASKED, asked)
    }

    private fun startRecording() {
        lifecycleScope.launch {
            val prefs = (application as SpeakrApp).graph.prefs.prefs.first()
            val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            val preset = if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                null
            } else {
                WidgetPresets(this@QuickRecordActivity)[widgetId] ?: RecordPreset(folderId = prefs.defaultFolderId)
            }
            RecordingService.clearCompleted()
            RecordingService.start(this@QuickRecordActivity, prefs.recordingQuality, preset, outsideApp = true)
            val state = withTimeoutOrNull(4_000) {
                RecordingService.state.first { it.isRecording || it.error != null }
            }
            if (state?.isRecording == true) finish() else closeWith(state?.error ?: "The recording could not be started")
        }
    }

    private fun closeWith(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
        finish()
    }

    private fun openApp() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse("speakr://record"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }

    companion object {
        const val ACTION_TOGGLE = "speakr.quickrecord.TOGGLE"
        private const val KEY_ASKED = "asked"

        fun toggleIntent(context: Context, widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID): Intent =
            Intent(context, QuickRecordActivity::class.java)
                .setAction(ACTION_TOGGLE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
