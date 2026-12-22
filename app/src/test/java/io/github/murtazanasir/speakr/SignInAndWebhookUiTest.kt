package io.github.murtazanasir.speakr

import android.app.Application
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.murtazanasir.speakr.data.api.NativeAuthConfigDto
import io.github.murtazanasir.speakr.data.api.SsoStatusDto
import io.github.murtazanasir.speakr.data.auth.ServerProbeResult
import io.github.murtazanasir.speakr.data.auth.StoredSession
import io.github.murtazanasir.speakr.ui.look.SpeakrTheme
import io.github.murtazanasir.speakr.ui.onboarding.OnboardingScreen
import io.github.murtazanasir.speakr.ui.settings.WebhookDraft
import io.github.murtazanasir.speakr.ui.settings.WebhookForm
import io.github.murtazanasir.speakr.ui.shell.SIGN_IN_ENDED_MESSAGE
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class SignInAndWebhookUiTest {
    @get:Rule
    val compose = createComposeRule()

    // A dialog with a text field never becomes idle under Robolectric, so the form is shown without it.
    @Test
    fun anHttpWebhookNeedsTheOption() {
        var draft by mutableStateOf(WebhookDraft())
        compose.setContent { SpeakrTheme { Surface { WebhookForm(draft) { draft = it } } } }
        val option = "Allow http:// (not encrypted)"

        assertFalse(draft.canCreate)
        compose.onNode(hasSetTextAction() and hasText("Webhook name")).performTextInput("Home")
        assertFalse(draft.canCreate)                                             // only "https://"

        compose.onNode(hasSetTextAction() and hasText("Target URL")).performTextReplacement("https://hooks.example.com/x")
        compose.onNodeWithText(option).assertDoesNotExist()
        assertTrue(draft.canCreate)

        compose.onNode(hasSetTextAction() and hasText("Target URL")).performTextReplacement("http://hooks.example.com/x")
        assertFalse(draft.canCreate)
        compose.onNodeWithText(option).performClick()
        assertTrue(draft.canCreate && draft.allowHttp)
        captureScreenRoboImage("build/outputs/roborazzi/webhook-http.png")
    }

    @Test
    fun theNextSignInStartsWithTheServerAndTheUsername() {
        compose.setContent {
            SpeakrTheme {
                Surface {
                    OnboardingScreen(
                        initialServer = "https://speakr.example.com",
                        initialUsername = "sam",
                        probeResult = ServerProbeResult(
                            normalizedUrl = "https://speakr.example.com",
                            reachable = true,
                            ssoStatus = SsoStatusDto(false, null),
                            nativeConfig = NativeAuthConfigDto(passwordLogin = true),
                        ),
                        isBusy = false,
                        errorMessage = SIGN_IN_ENDED_MESSAGE,
                        onProbeServer = {},
                        onChangeServer = {},
                        onSignInWithToken = { _, _ -> },
                        onSignInWithPassword = { _, _, _ -> },
                        onSignInWithSso = { _, _ -> },
                    )
                }
            }
        }
        compose.onNodeWithText("sam").assertIsDisplayed()
        compose.onNodeWithText(SIGN_IN_ENDED_MESSAGE).performScrollTo().assertIsDisplayed()
        captureScreenRoboImage("build/outputs/roborazzi/sign-in-again.png")
    }
}
