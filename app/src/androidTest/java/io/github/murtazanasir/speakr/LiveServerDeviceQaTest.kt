package io.github.murtazanasir.speakr

import android.Manifest
import android.view.WindowManager
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import io.github.murtazanasir.speakr.data.repo.RecordingItem
import io.github.murtazanasir.speakr.ui.MainActivity
import io.github.murtazanasir.speakr.ui.recordings.RecordingFilterState
import io.github.murtazanasir.speakr.ui.recordings.applyRecordingFilters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Live end-to-end on-device QA suite that drives the real installed Speakr app against
 * whichever self-hosted Speakr instance the device is currently signed into.
 *
 * Opt in via:
 *   adb shell am instrument -w -e liveServer true \
 *     -e class io.github.murtazanasir.speakr.LiveServerDeviceQaTest \
 *     io.github.murtazanasir.speakr.debug.test/androidx.test.runner.AndroidJUnitRunner
 */
@RunWith(AndroidJUnit4::class)
class LiveServerDeviceQaTest {

    @get:Rule(order = 0)
    val micPermissionRule: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.RECORD_AUDIO,
    )

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private lateinit var app: SpeakrApp

    @Before
    fun checkLiveOptInAndSignedIn() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(
            "Skipped unless -e liveServer true is passed (use tools/run_device_qa.sh)",
            args.getString("liveServer")?.equals("true", ignoreCase = true) == true,
        )
        app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SpeakrApp
        assertTrue(
            "Device must be signed into a Speakr server before running live QA",
            app.graph.sessionStore.session.value.isSignedIn,
        )
        // Keep the display awake only while the test Activity is in the foreground
        compose.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun waitUntilExists(matcher: SemanticsMatcher, timeoutMs: Long = 20_000L) {
        compose.waitUntil(timeoutMs) {
            compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun hasNode(matcher: SemanticsMatcher): Boolean =
        compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun waitForCompletedRecordingWithTranscript(): RecordingItem {
        var found: RecordingItem? = null
        compose.waitUntil(25_000L) {
            val all = runBlocking { app.graph.repository.recordings.first() }
            val visible = applyRecordingFilters(all, RecordingFilterState())
            found = visible.firstOrNull {
                it.status.equals("completed", ignoreCase = true) && it.hasTranscription
            } ?: visible.firstOrNull()
            found != null
        }
        return requireNotNull(found) { "No non-archived recordings found on the signed-in account" }
    }

    private fun openRecording(rec: RecordingItem) {
        waitUntilExists(hasText(rec.title))
        compose.onAllNodesWithText(rec.title).onFirst().performClick()
        compose.waitForIdle()
        waitUntilExists(hasContentDescription("Share"))
    }

    @Test
    fun qa01_librarySyncFiltersAndNotifications() {
        val rec = waitForCompletedRecordingWithTranscript()
        waitUntilExists(hasText(rec.title))

        // Sync button
        compose.onNodeWithContentDescription("Sync recordings").performClick()
        compose.waitForIdle()

        // Filter chips (Inbox -> Starred -> back off)
        if (hasNode(hasText("Starred"))) {
            compose.onAllNodesWithText("Starred").onFirst().performClick()
            compose.waitForIdle()
            compose.onAllNodesWithText("Starred").onFirst().performClick()
            compose.waitForIdle()
        }

        // Notifications sheet opens cleanly
        compose.onNodeWithContentDescription("Notifications").performClick()
        waitUntilExists(hasText("Notifications"))
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    @Test
    fun qa02_recordingDetailTabsTranscriptEditSpeakersAndShare() {
        val rec = waitForCompletedRecordingWithTranscript()
        openRecording(rec)

        // Walk through core detail tabs cleanly
        val tabs = listOf("Summary", "Transcript", "Notes", "Ambrose", "Stats", "Events", "Files", "Details")
        for (label in tabs) {
            if (hasNode(hasText(label))) {
                compose.onAllNodesWithText(label).onFirst().performClick()
                compose.waitForIdle()
            }
        }

        // Transcript tools: Follow toggle, Edit mode banner, Find bar
        if (hasNode(hasText("Transcript"))) {
            compose.onAllNodesWithText("Transcript").onFirst().performClick()
            compose.waitForIdle()
        }
        if (hasNode(hasText("Edit"))) {
            compose.onAllNodesWithText("Edit").onFirst().performClick()
            waitUntilExists(hasText("Edit mode — tap any line to edit text"))
            compose.onAllNodesWithText("Done").onFirst().performClick()
            compose.waitForIdle()
        }
        if (hasNode(hasContentDescription("Find & replace"))) {
            compose.onNodeWithContentDescription("Find & replace").performClick()
            waitUntilExists(hasText("Find words or speaker..."))
            compose.onNodeWithContentDescription("Find & replace").performClick()
            compose.waitForIdle()
        }

        // Speaker Identification modal
        if (hasNode(hasText("Speakers"))) {
            compose.onAllNodesWithText("Speakers").onFirst().performClick()
            waitUntilExists(hasText("Identify Speakers"))
            compose.onNodeWithText("Cancel").performClick()
            compose.waitForIdle()
        }

        // Share sheet (People & Public Link)
        compose.onNodeWithContentDescription("Share").performClick()
        waitUntilExists(hasText("Share recording", ignoreCase = true))
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    @Test
    fun qa03_liveSummaryRegenerationUpdatesOpenScreenAutomatically() {
        val rec = waitForCompletedRecordingWithTranscript()
        openRecording(rec)

        // Ensure Summary tab is visible
        if (hasNode(hasText("Summary"))) {
            compose.onAllNodesWithText("Summary").onFirst().performClick()
            compose.waitForIdle()
        }

        // Wait until any pre-existing detail load settles
        compose.waitUntil(15_000L) {
            hasNode(hasText("Regenerate")) || hasNode(hasText("Generate")) || hasNode(hasText("Generating…"))
        }

        // Trigger Generate / Regenerate if not already generating
        if (!hasNode(hasText("Generating…"))) {
            if (hasNode(hasText("Regenerate"))) {
                compose.onAllNodesWithText("Regenerate").onFirst().performClick()
            } else {
                compose.onAllNodesWithText("Generate").onFirst().performClick()
            }
            waitUntilExists(hasText("Generate Summary"))
            compose.onNodeWithText("Generate Summary").performClick()
            compose.waitForIdle()
        }

        // Wait for ProcessingJobTracker to finish AND refresh the open summary in place
        // without navigating away from this recording!
        compose.waitUntil(90_000L) {
            val detail = runBlocking { app.graph.repository.observeDetail(rec.id).first() }
            val active = app.graph.jobTracker.activeJobsByRecording.value[rec.id]
            active == null &&
                !detail?.summaryMarkdown.isNullOrBlank() &&
                !hasNode(hasText("Generating…")) &&
                !hasNode(hasText("Generating AI summary"))
        }

        // Verify live banner is gone and the Regenerate button is re-enabled on the same open screen
        compose.onNodeWithText("Generating AI summary").assertDoesNotExist()
        compose.onAllNodesWithText("Regenerate").onFirst().assertIsDisplayed()
    }

    @Test
    fun qa04_unfoldedCollapsibleSidebarsAndMainTabs() {
        val rec = waitForCompletedRecordingWithTranscript()
        openRecording(rec)

        // If running on unfolded Fold or tablet, exercise collapsible sidebar in Recordings
        if (hasNode(hasContentDescription("Collapse sidebar"))) {
            compose.onNodeWithContentDescription("Collapse sidebar").performClick()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("Expand sidebar").assertIsDisplayed()
            // On unfolded Fold, collapsing the list unlocks side-by-side Transcript + Summary!
            waitUntilExists(hasText("Summary"))
            waitUntilExists(hasText("Follow"))
            compose.onNodeWithContentDescription("Expand sidebar").performClick()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("Collapse sidebar").assertIsDisplayed()
        } else if (hasNode(hasContentDescription("Back"))) {
            compose.onNodeWithContentDescription("Back").performClick()
            compose.waitForIdle()
        }

        // Switch through Record, Ambrose, and Settings tabs
        compose.onAllNodesWithText("Record").onFirst().performClick()
        compose.waitForIdle()

        compose.onAllNodesWithText("Ambrose").onFirst().performClick()
        compose.waitForIdle()
        if (hasNode(hasContentDescription("Collapse sidebar"))) {
            compose.onNodeWithContentDescription("Collapse sidebar").performClick()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("Expand sidebar").performClick()
            compose.waitForIdle()
        }

        compose.onAllNodesWithText("Settings").onFirst().performClick()
        compose.waitForIdle()
        waitUntilExists(hasText("Folders, Tags & Speakers"))

        val sections = listOf(
            "Folders, Tags & Speakers",
            "Appearance & Theme",
            "Processing Queue",
            "Tokens, Webhooks & Shares",
            "Account & Storage",
        )
        for (section in sections) {
            if (hasNode(hasText(section))) {
                compose.onAllNodesWithText(section).onFirst().performClick()
                compose.waitForIdle()
                if (hasNode(hasContentDescription("Back"))) {
                    compose.onNodeWithContentDescription("Back").performClick()
                    compose.waitForIdle()
                }
            }
        }

        // Return cleanly to Recordings tab
        compose.onAllNodesWithText("Recordings").onFirst().performClick()
        compose.waitForIdle()
    }
}
