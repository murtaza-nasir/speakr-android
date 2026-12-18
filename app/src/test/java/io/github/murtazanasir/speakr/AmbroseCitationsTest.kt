package io.github.murtazanasir.speakr

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.github.murtazanasir.speakr.data.api.ChatCitationDto
import io.github.murtazanasir.speakr.data.api.TranscriptSegmentDto
import io.github.murtazanasir.speakr.ui.capture.CaptureOptions
import io.github.murtazanasir.speakr.ui.inquire.AmbroseCitationStreamBuffer
import io.github.murtazanasir.speakr.ui.inquire.parseAmbroseAnswer
import io.github.murtazanasir.speakr.ui.look.AsrLanguageCatalog
import io.github.murtazanasir.speakr.ui.look.applyInlineMarkdownFormat
import io.github.murtazanasir.speakr.ui.look.applyLinePrefixMarkdown
import io.github.murtazanasir.speakr.ui.look.handleSmartMarkdownEnter
import io.github.murtazanasir.speakr.ui.recordings.DetailTab
import io.github.murtazanasir.speakr.ui.recordings.TranscriptRow
import io.github.murtazanasir.speakr.ui.recordings.buildTranscriptRows
import io.github.murtazanasir.speakr.ui.recordings.computeSpeakerStats
import io.github.murtazanasir.speakr.ui.recordings.defaultDetailTab
import io.github.murtazanasir.speakr.ui.recordings.findActiveSegmentIndex
import io.github.murtazanasir.speakr.ui.recordings.groupSegmentsIntoSpeakerRuns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import kotlin.random.Random

class AmbroseCitationsTest {

    @Test
    fun parseAmbroseAnswer_usesServerNumbersAndTitlesAndRoomFallback() {
        val parsed = parseAmbroseAnswer(
            rawAnswer = "First hit [1] and second hit [2].",
            rawCitations = listOf(
                ChatCitationDto(n = 1, recordingId = 2403, title = "Masquerade Jam", startTime = 1.0),
                ChatCitationDto(n = 2, recordingId = 2320, title = null, startTime = 920.0),
            ),
            recordingTitlesById = mapOf(2320L to "Panel Show Anecdote"),
        )
        assertEquals(2, parsed.citations.size)
        assertEquals(1, parsed.citations[0].number)
        assertEquals("Masquerade Jam", parsed.citations[0].title)
        assertEquals(1.0, parsed.citations[0].startSec!!, 0.01)

        assertEquals(2, parsed.citations[1].number)
        assertEquals("Panel Show Anecdote", parsed.citations[1].title)
        assertEquals(920.0, parsed.citations[1].startSec!!, 0.01)
    }

    @Test
    fun parseAmbroseAnswer_rewritesRawMarkdownRecordingLinksIntoNumberedMarkers() {
        val parsed = parseAmbroseAnswer(
            rawAnswer = "See [Design Kickoff @ 12:34](/recordings/73?t=754) for details.",
            rawCitations = emptyList(),
        )
        assertEquals("See [1] for details.", parsed.normalizedText)
        assertEquals(1, parsed.citations.size)
        assertEquals(73L, parsed.citations[0].recordingId)
        assertEquals("Design Kickoff", parsed.citations[0].title)
        assertEquals(754.0, parsed.citations[0].startSec!!, 0.01)
    }

    @Test
    fun groupSegmentsIntoSpeakerRuns_mergesConsecutiveSameSpeaker() {
        val segs = listOf(
            0 to TranscriptSegmentDto(0, "SPEAKER_00", "Okay,", 0.0, 2.0),
            1 to TranscriptSegmentDto(1, "SPEAKER_00", "FS lines has 47,148", 2.0, 5.0),
            2 to TranscriptSegmentDto(2, "SPEAKER_01", "Got it.", 5.5, 7.0),
            3 to TranscriptSegmentDto(3, "SPEAKER_00", "Continuing now.", 7.5, 10.0),
        )
        val runs = groupSegmentsIntoSpeakerRuns(segs)
        assertEquals(3, runs.size)
        assertEquals("SPEAKER_00", runs[0].speaker)
        assertEquals(2, runs[0].segments.size)
        assertEquals("SPEAKER_01", runs[1].speaker)
        assertEquals("SPEAKER_00", runs[2].speaker)
    }

    @Test
    fun computeSpeakerStats_computesTalkTimeShareAndBestSample() {
        val segs = listOf(
            TranscriptSegmentDto(0, "SPEAKER_00", "Short.", 0.0, 2.0),
            TranscriptSegmentDto(1, "SPEAKER_00", "Much longer explanation here.", 10.0, 28.0),
            TranscriptSegmentDto(2, "SPEAKER_01", "Reply.", 30.0, 35.0),
        )
        val stats = computeSpeakerStats(segs)
        assertEquals(2, stats.size)
        assertEquals("SPEAKER_00", stats[0].label)
        assertEquals(20.0, stats[0].totalSeconds, 0.01)
        assertEquals(10.0, stats[0].sampleStartSec, 0.01)
        assertEquals(0.8f, stats[0].shareFraction, 0.01f)
    }

    @Test
    fun findActiveSegmentIndex_bridgesSilenceGapsWithoutSnappingBackToTop() {
        val segs = listOf(
            TranscriptSegmentDto(0, "Murtaza", "Intro.", 2.0, 5.0),
            TranscriptSegmentDto(1, "Murtaza", "Chapter 11.", 8.0, 12.0),
            TranscriptSegmentDto(2, "Murtaza", "Forecasting.", 15.0, 20.0),
        )
        assertEquals(-1, findActiveSegmentIndex(segs, 1.0))
        assertEquals(0, findActiveSegmentIndex(segs, 3.0))
        // Silence gap between 5.0 and 8.0 stays sticky on segment 0 (never -1!)
        assertEquals(0, findActiveSegmentIndex(segs, 6.5))
        assertEquals(1, findActiveSegmentIndex(segs, 10.0))
        // Silence gap between 12.0 and 15.0 stays sticky on segment 1
        assertEquals(1, findActiveSegmentIndex(segs, 13.5))
        assertEquals(2, findActiveSegmentIndex(segs, 22.0))
    }

    @Test
    fun buildTranscriptRows_flattensSoloMonologueIntoPerSegmentItems() {
        val segs = (0 until 5).map { i ->
            i to TranscriptSegmentDto(i, "Murtaza", "Line $i", i * 10.0, i * 10.0 + 8.0)
        }
        val runs = groupSegmentsIntoSpeakerRuns(segs)
        assertEquals(1, runs.size)
        val rows = buildTranscriptRows(runs, mapOf("Murtaza" to 0))
        // 1 header + 5 individual segment rows so LazyColumn can scroll to any segment
        assertEquals(6, rows.size)
        assertEquals(true, rows.first() is TranscriptRow.SpeakerHeader)
        assertEquals(5, rows.count { it is TranscriptRow.SegmentLine })
    }

    @Test
    fun streamBuffer_neverLeaksRawCitationPlaceholdersAcrossArbitrarySplits() {
        val raw = "Budget ships Friday [Design Kickoff @ 12:34](/recordings/73?t=754) and " +
            "see [the guide](https://example.com) plus array[0] and [note]. " +
            "Repeat [Design Kickoff @ 12:34](/recordings/73?t=754) and bracket [[r:88@120 \"confirm dates\"]]."
        val expected = "Budget ships Friday [1] and see [the guide](https://example.com) plus array[0] and [note]. " +
            "Repeat [1] and bracket [2]."

        val rng = Random(42)
        repeat(25) {
            val buffer = AmbroseCitationStreamBuffer(mapOf(88L to "Release Review"))
            val emitted = StringBuilder()
            var i = 0
            while (i < raw.length) {
                val j = minOf(raw.length, i + rng.nextInt(1, 9))
                val piece = buffer.feed(raw.substring(i, j))
                assertFalse("Leaked /recordings/ in chunk: $piece", piece.contains("/recordings/"))
                assertFalse("Leaked [[r: in chunk: $piece", piece.contains("[[r:"))
                emitted.append(piece)
                i = j
            }
            emitted.append(buffer.flush())
            assertEquals(expected, emitted.toString())
            assertEquals(2, buffer.citations.size)
            assertEquals(73L, buffer.citations[0].recordingId)
            assertEquals("Design Kickoff", buffer.citations[0].title)
            assertEquals(754.0, buffer.citations[0].resolvedStartSec!!, 0.01)
            assertEquals(88L, buffer.citations[1].recordingId)
            assertEquals("Release Review", buffer.citations[1].title)
            assertEquals("confirm dates", buffer.citations[1].quote)
        }
    }

    @Test
    fun streamBuffer_cleansTruncatedCitationAtEndOfStream() {
        val buffer = AmbroseCitationStreamBuffer()
        val first = buffer.feed("Answer [Roadmap](/recordings/42")
        assertEquals("Answer ", first)
        assertEquals("Roadmap", buffer.flush())
    }

    @Test
    fun defaultDetailTab_opensTranscriptWhenNoSummary() {
        assertEquals(DetailTab.TRANSCRIPT, defaultDetailTab(hasSummary = false))
        assertEquals(DetailTab.SUMMARY, defaultDetailTab(hasSummary = true))
    }

    @Test
    fun richMarkdownHelpers_wrapSelectionToggleAndContinueLists() {
        val wrapped = applyInlineMarkdownFormat(TextFieldValue("hello world", TextRange(6, 11)), "**", "**")
        assertEquals("hello **world**", wrapped.text)
        assertEquals(TextRange(8, 13), wrapped.selection)

        val unwrapped = applyInlineMarkdownFormat(wrapped, "**", "**")
        assertEquals("hello world", unwrapped.text)

        val heading = applyLinePrefixMarkdown(TextFieldValue("Agenda", TextRange(6)), "## ")
        assertEquals("## Agenda", heading.text)

        val contBullet = handleSmartMarkdownEnter(
            previous = TextFieldValue("- First item", TextRange(12)),
            incoming = TextFieldValue("- First item\n", TextRange(13)),
        )
        assertEquals("- First item\n- ", contBullet.text)

        val contNum = handleSmartMarkdownEnter(
            previous = TextFieldValue("2. Second", TextRange(9)),
            incoming = TextFieldValue("2. Second\n", TextRange(10)),
        )
        assertEquals("2. Second\n3. ", contNum.text)

        val contTask = handleSmartMarkdownEnter(
            previous = TextFieldValue("- [x] Done", TextRange(10)),
            incoming = TextFieldValue("- [x] Done\n", TextRange(11)),
        )
        assertEquals("- [x] Done\n- [ ] ", contTask.text)

        val exitEmpty = handleSmartMarkdownEnter(
            previous = TextFieldValue("- ", TextRange(2)),
            incoming = TextFieldValue("- \n", TextRange(3)),
        )
        assertEquals("", exitEmpty.text)
    }

    @Test
    fun captureOptionsAndLanguageCatalog_summarizeOverridesCleanly() {
        assertEquals("Server defaults", CaptureOptions().summaryLabel())
        val custom = CaptureOptions(language = "de", transcriptionModel = "large-v3", minSpeakers = "2", maxSpeakers = "4")
        assertEquals(3, custom.activeOverrideCount)
        assertEquals("German · large-v3 · 2–4 spk", custom.summaryLabel())
        assertEquals("German (de)", AsrLanguageCatalog.labelForTranscriptionCode("de"))
    }
}
