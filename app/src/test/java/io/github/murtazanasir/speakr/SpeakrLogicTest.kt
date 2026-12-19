package io.github.murtazanasir.speakr

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.murtazanasir.speakr.data.api.RecordingDto
import io.github.murtazanasir.speakr.data.api.isVideoMedia
import io.github.murtazanasir.speakr.data.api.TagDto
import io.github.murtazanasir.speakr.data.db.RecordingEntity
import io.github.murtazanasir.speakr.data.repo.RecordingItem
import io.github.murtazanasir.speakr.data.repo.mergeRecordingPatch
import io.github.murtazanasir.speakr.ui.look.SpeakrColorScheme
import io.github.murtazanasir.speakr.ui.look.SpeakrColors
import io.github.murtazanasir.speakr.ui.look.SpeakrTokens
import io.github.murtazanasir.speakr.ui.look.formatDuration
import io.github.murtazanasir.speakr.ui.look.formatFileSize
import io.github.murtazanasir.speakr.ui.recordings.RecordingFilterState
import io.github.murtazanasir.speakr.ui.recordings.RecordingSort
import io.github.murtazanasir.speakr.ui.recordings.applyRecordingFilters
import io.github.murtazanasir.speakr.ui.shell.AdaptiveLayoutState
import io.github.murtazanasir.speakr.ui.shell.FoldingPosture
import io.github.murtazanasir.speakr.ui.shell.LayoutWidthClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakrLogicTest {

    @Test
    fun speakerIndexing_preservesFirstAppearanceOrder() {
        val map = SpeakrColors.speakerIndex(listOf("Murtaza", "Alex", "Murtaza", "", "Priya"))
        assertEquals(mapOf("Murtaza" to 0, "Alex" to 1, "Priya" to 2), map)
    }

    @Test
    fun contrastOn_selectsBlackOnLightAndWhiteOnDark() {
        assertEquals(Color.Black, SpeakrColors.contrastOn(Color.White))
        assertEquals(Color.White, SpeakrColors.contrastOn(Color(0xFF2563EB)))
    }

    @Test
    fun formatters_renderExpectedStrings() {
        assertEquals("0:00", formatDuration(0.0))
        assertEquals("5:09", formatDuration(309.0))
        assertEquals("1:02:03", formatDuration(3723.0))
        assertEquals("512 B", formatFileSize(512))
        assertEquals("2.5 MB", formatFileSize((2.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun foldableAdaptiveBreakpoints_configurePhoneFoldAndTablet() {
        val phone = AdaptiveLayoutState(411.dp, 891.dp, FoldingPosture.Normal)
        assertEquals(LayoutWidthClass.COMPACT, phone.widthClass)
        assertFalse(phone.useNavigationRail)
        assertFalse(phone.showTwoPaneListDetail)

        val foldOpen = AdaptiveLayoutState(841.dp, 701.dp, FoldingPosture.Normal)
        assertEquals(LayoutWidthClass.EXPANDED, foldOpen.widthClass)
        assertTrue(foldOpen.useNavigationRail)
        assertTrue(foldOpen.showTwoPaneListDetail)
        assertFalse(foldOpen.showSplitDetailPanels)

        val foldBook = AdaptiveLayoutState(680.dp, 701.dp, FoldingPosture.Book(24, true))
        assertTrue(foldBook.showTwoPaneListDetail)
        assertEquals(0.48f, foldBook.listPaneWeight, 0.001f)

        val tablet = AdaptiveLayoutState(1280.dp, 800.dp, FoldingPosture.Normal)
        assertTrue(tablet.showTwoPaneListDetail)
        assertTrue(tablet.showSplitDetailPanels)
    }

    @Test
    fun allSixColorSchemes_produceValidLightAndDarkPalettes() {
        SpeakrColorScheme.entries.forEach { scheme ->
            val light = SpeakrTokens.palette(dark = false, scheme = scheme)
            val dark = SpeakrTokens.palette(dark = true, scheme = scheme)
            assertEquals(scheme.primary, light.primary)
            assertEquals(scheme.primary, dark.primary)
            assertFalse(light.dark)
            assertTrue(dark.dark)
        }
    }

    @Test
    fun recordingFilters_filterAndSortAccurately() {
        val sample = listOf(
            sampleRec(1, "Alpha Standup", duration = 120.0, starred = true, inbox = true),
            sampleRec(2, "Beta Architecture", duration = 900.0, folderId = 5, archived = false),
            sampleRec(3, "Old Archived Sync", duration = 300.0, archived = true),
        )
        assertEquals(listOf(2L, 1L), applyRecordingFilters(sample, RecordingFilterState(sort = RecordingSort.LONGEST)).map { it.id })
        assertEquals(listOf(1L, 2L), applyRecordingFilters(sample, RecordingFilterState(sort = RecordingSort.SHORTEST)).map { it.id })
        assertEquals(listOf(1L), applyRecordingFilters(sample, RecordingFilterState(onlyStarred = true)).map { it.id })
        assertEquals(listOf(1L), applyRecordingFilters(sample, RecordingFilterState(onlyInbox = true)).map { it.id })
        assertEquals(listOf(1L), applyRecordingFilters(sample, RecordingFilterState(onlyUnfiled = true)).map { it.id })
        assertEquals(listOf(3L), applyRecordingFilters(sample, RecordingFilterState(showArchived = true)).map { it.id })
        assertEquals(listOf(3L), applyRecordingFilters(sample, RecordingFilterState(query = "archived")).map { it.id })
        assertEquals(listOf(2L), applyRecordingFilters(sample, RecordingFilterState(folderId = 5)).map { it.id })
        assertEquals(listOf(2L), applyRecordingFilters(sample, RecordingFilterState(query = "architecture")).map { it.id })
        assertEquals(listOf(3L, 2L), applyRecordingFilters(sample, RecordingFilterState(query = "arch")).map { it.id })
        assertEquals(listOf(2L), applyRecordingFilters(sample, RecordingFilterState(dateFrom = "2026-12-12", dateTo = "2026-12-12")).map { it.id })
        assertEquals(listOf(2L, 1L), applyRecordingFilters(sample, RecordingFilterState(tagIds = setOf(1L))).map { it.id })
        assertEquals(emptyList<Long>(), applyRecordingFilters(sample, RecordingFilterState(tagIds = setOf(1L, 99L))).map { it.id })
    }

    @Test
    fun mergeRecordingPatch_preservesListFieldsOmittedFromServerPatchResponse() {
        val existing = RecordingEntity(
            id = 42L,
            title = "MIS Program Rebranding",
            status = "completed",
            audioDuration = 3625.0,
            fileSize = 18_000_000L,
            createdAt = "2026-10-06T14:00:00Z",
            updatedAt = "2026-10-06T14:05:00Z",
            meetingDate = "2026-10-05",
            participants = "Mehmet, Sue",
            folderId = 7L,
            folderName = "Faculty",
            folderColor = "#10B981",
            tagsJson = """[{"id":1,"name":"Important","color":"#2563EB"}]""",
            hasTranscription = true,
            hasSummary = true,
            hasTranslation = false,
            isInbox = true,
            isHighlighted = true,
            isArchived = false,
            isShared = false,
            keepAudioOnly = false,
            deletionExempt = true,
            audioDeleted = false,
            ownerName = null,
            sharePermission = null,
            attachmentCount = 2,
            summaryPreview = null,
        )
        // Mirrors actual PATCH /api/v1/recordings/<id> response which omits created_at, duration, tags, folder object
        // while returning the full markdown `summary`
        val partialPatch = RecordingDto(
            id = 42L,
            title = "MIS Program Rebranding",
            summary = "## Minutes\n\nDetailed notes...",
            isInbox = false,
            isHighlighted = true,
            isArchived = false,
            folderId = 7L,
            updatedAt = "2026-12-18T17:10:00Z",
        )

        val merged = mergeRecordingPatch(existing, partialPatch)
        assertFalse(merged.isInbox)
        assertEquals("2026-10-06T14:00:00Z", merged.createdAt)
        assertEquals(3625.0, merged.audioDuration!!, 0.001)
        assertEquals("Faculty", merged.folderName)
        assertEquals("#10B981", merged.folderColor)
        assertEquals(existing.tagsJson, merged.tagsJson)
        assertTrue(merged.hasTranscription)
        assertTrue(merged.hasSummary)
        assertEquals(2, merged.attachmentCount)
        assertEquals(null, merged.summaryPreview)
        assertEquals("2026-12-18T17:10:00Z", merged.updatedAt)
    }

    @Test
    fun recordingDto_detectsAudioAvailableFalseAndAudioDeletedAt() {
        assertEquals(true, RecordingDto(id = 74, audioAvailable = false).isAudioRemoved)
        assertEquals(true, RecordingDto(id = 75, audioDeletedAt = "2026-05-30T02:00:00Z").isAudioRemoved)
        assertEquals(true, RecordingDto(id = 76, audioDeleted = true).isAudioRemoved)
        assertEquals(false, RecordingDto(id = 77, audioAvailable = true).isAudioRemoved)
        assertEquals(false, RecordingDto(id = 78).isAudioRemoved)
    }

    private fun sampleRec(
        id: Long,
        title: String,
        duration: Double,
        starred: Boolean = false,
        inbox: Boolean = false,
        archived: Boolean = false,
        folderId: Long? = null,
    ) = RecordingItem(
        id = id,
        title = title,
        status = "completed",
        audioDuration = duration,
        fileSize = 1024,
        createdAt = "2026-12-1${id}T10:00:00Z",
        updatedAt = "2026-12-1${id}T10:00:00Z",
        meetingDate = null,
        participants = null,
        folderId = folderId,
        folderName = folderId?.let { "Engineering" },
        folderColor = "#10B981",
        tags = listOf(TagDto(id = 1, name = "Work", color = "#2563EB")),
        hasTranscription = true,
        hasSummary = true,
        hasTranslation = false,
        isInbox = inbox,
        isHighlighted = starred,
        isArchived = archived,
        isShared = false,
        keepAudioOnly = false,
        deletionExempt = false,
        audioDeleted = false,
        ownerName = null,
        sharePermission = null,
        attachmentCount = 0,
        summaryPreview = "Summary preview",
    )

    @Test
    fun `isVideoMedia matches video mime types and falls back to extension on older servers`() {
        assertTrue(isVideoMedia("video/mp4", "clip.m4a", keepAudioOnly = false))
        assertTrue(isVideoMedia("video/webm", null, keepAudioOnly = true))
        assertFalse(isVideoMedia("audio/mp4", "demo.mp4", keepAudioOnly = false))
        assertTrue(isVideoMedia(null, "demo.mp4", keepAudioOnly = false))
        assertTrue(isVideoMedia(null, "meeting.WEBM", keepAudioOnly = false))
        assertFalse(isVideoMedia(null, "demo.mp4", keepAudioOnly = true))
        assertFalse(isVideoMedia(null, "notes.m4a", keepAudioOnly = false))
    }

    @Test
    fun `showsVideoMark hides badge when audio has been deleted`() {
        val activeVideo = sampleRec(1, "Demo", 60.0).copy(mimeType = "video/mp4", audioDeleted = false)
        val removedVideo = activeVideo.copy(audioDeleted = true)
        assertTrue(activeVideo.isVideo)
        assertTrue(activeVideo.showsVideoMark)
        assertTrue(removedVideo.isVideo)
        assertFalse(removedVideo.showsVideoMark)
    }
}
