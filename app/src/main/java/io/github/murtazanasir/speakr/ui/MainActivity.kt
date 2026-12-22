package io.github.murtazanasir.speakr.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import androidx.window.layout.WindowInfoTracker
import io.github.murtazanasir.speakr.AppGraph
import io.github.murtazanasir.speakr.SpeakrApp
import io.github.murtazanasir.speakr.data.prefs.UserPrefs
import io.github.murtazanasir.speakr.ui.look.SpeakrTheme
import io.github.murtazanasir.speakr.ui.shell.AdaptiveLayoutState
import io.github.murtazanasir.speakr.ui.shell.AppRoot
import io.github.murtazanasir.speakr.ui.shell.FoldingPosture
import io.github.murtazanasir.speakr.ui.shell.LocalAdaptiveLayout
import io.github.murtazanasir.speakr.ui.shell.toFoldingPosture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class IncomingLaunch(
    val deepLink: Uri? = null,
    val sharedUris: List<Uri> = emptyList(),
    val nonce: Long = System.nanoTime(),
)

class MainActivity : ComponentActivity() {
    private val foldingPosture = MutableStateFlow<FoldingPosture>(FoldingPosture.Normal)
    private val incomingLaunch = MutableStateFlow<IncomingLaunch?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // A recreated activity has handled its intent already
        if (savedInstanceState == null) handleIntent(intent)

        lifecycleScope.launch {
            WindowInfoTracker.getOrCreate(this@MainActivity)
                .windowLayoutInfo(this@MainActivity)
                .collect { info ->
                    foldingPosture.value = info.toFoldingPosture()
                }
        }

        val graph = (application as SpeakrApp).graph

        // Keep the splash screen until the chosen theme is known
        var ready = false
        splash.setKeepOnScreenCondition { !ready }
        lifecycleScope.launch {
            val saved = graph.prefs.prefs.first()
            ready = true
            showApp(graph, saved)
        }
    }

    private fun showApp(graph: AppGraph, saved: UserPrefs) {
        setContent {
            val prefs by graph.prefs.prefs.collectAsState(initial = saved)
            val posture by foldingPosture.collectAsState()
            val launch by incomingLaunch.collectAsState()

            SpeakrTheme(
                themeMode = prefs.themeMode,
                colorScheme = prefs.colorScheme,
                lookStyle = prefs.lookStyle,
                dynamicColor = prefs.dynamicColor,
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val layoutState = AdaptiveLayoutState(
                        widthDp = maxWidth,
                        heightDp = maxHeight,
                        posture = posture,
                    )
                    CompositionLocalProvider(LocalAdaptiveLayout provides layoutState) {
                        AppRoot(
                            graph = graph,
                            prefs = prefs,
                            incomingLaunch = launch,
                            onConsumeLaunch = { incomingLaunch.value = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { uri ->
                    incomingLaunch.value = IncomingLaunch(deepLink = uri)
                }
            }
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null) {
                    incomingLaunch.value = IncomingLaunch(sharedUris = listOf(uri))
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!uris.isNullOrEmpty()) {
                    incomingLaunch.value = IncomingLaunch(sharedUris = uris)
                }
            }
        }
    }
}
