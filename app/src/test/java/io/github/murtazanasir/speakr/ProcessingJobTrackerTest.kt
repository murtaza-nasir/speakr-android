package io.github.murtazanasir.speakr

import io.github.murtazanasir.speakr.data.repo.isShown
import io.github.murtazanasir.speakr.data.repo.withRecordingStatus
import io.github.murtazanasir.speakr.data.repo.JobCompletionEvent
import io.github.murtazanasir.speakr.data.api.JobStatusDto
import io.github.murtazanasir.speakr.data.repo.OptimisticJob
import io.github.murtazanasir.speakr.data.repo.diffJobTransitions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessingJobTrackerTest {

    @Test
    fun `queued job transitioning to completed triggers refresh and success event`() {
        val prev = listOf(
            JobStatusDto(id = 10, recordingId = 5, recordingTitle = "Standup", jobType = "reprocess_summary", jobStatus = "processing"),
        )
        val fresh = listOf(
            JobStatusDto(id = 10, recordingId = 5, recordingTitle = "Standup", jobType = "reprocess_summary", jobStatus = "completed"),
        )

        val diff = diffJobTransitions(prev, fresh, emptyMap(), nowMs = 10_000L)

        assertTrue(diff.shouldSyncAll)
        assertEquals(setOf(5L), diff.finishedRecordingIds)
        assertEquals(1, diff.events.size)
        assertTrue(diff.events.first().succeeded)
        assertEquals("reprocess_summary", diff.events.first().jobType)
    }

    @Test
    fun `concurrent jobs refresh completed recording without waiting for other active jobs`() {
        val prev = listOf(
            JobStatusDto(id = 10, recordingId = 5, recordingTitle = "Rec 5", jobType = "reprocess_summary", jobStatus = "processing"),
            JobStatusDto(id = 11, recordingId = 6, recordingTitle = "Rec 6", jobType = "reprocess_transcription", jobStatus = "processing"),
        )
        val fresh = listOf(
            JobStatusDto(id = 10, recordingId = 5, recordingTitle = "Rec 5", jobType = "reprocess_summary", jobStatus = "completed"),
            JobStatusDto(id = 11, recordingId = 6, recordingTitle = "Rec 6", jobType = "reprocess_transcription", jobStatus = "processing"),
        )

        val diff = diffJobTransitions(prev, fresh, emptyMap(), nowMs = 10_000L)

        assertTrue(diff.shouldSyncAll)
        assertEquals(setOf(5L), diff.finishedRecordingIds)
        assertEquals(1, diff.events.size)
        assertEquals(10L, diff.events.first().jobId)
    }

    @Test
    fun `fast-finishing optimistic job already completed on first poll still refreshes`() {
        val optimistic = mapOf(
            5L to OptimisticJob(recordingId = 5L, jobType = "reprocess_summary", jobId = 42L, createdAtMs = 1_000L),
        )
        val fresh = listOf(
            JobStatusDto(id = 42, recordingId = 5, recordingTitle = "Quick Note", jobType = "reprocess_summary", jobStatus = "completed"),
        )

        val diff = diffJobTransitions(emptyList(), fresh, optimistic, nowMs = 2_000L)

        assertTrue(diff.shouldSyncAll)
        assertEquals(setOf(5L), diff.finishedRecordingIds)
        assertTrue(diff.remainingOptimistic.isEmpty())
        assertEquals(1, diff.events.size)
        assertTrue(diff.events.first().succeeded)
    }

    @Test
    fun `optimistic job without jobId does not falsely match an older already-completed job`() {
        val oldCompleted = JobStatusDto(
            id = 7,
            recordingId = 5,
            recordingTitle = "Standup",
            jobType = "reprocess_summary",
            jobStatus = "completed",
        )
        val optimistic = mapOf(
            5L to OptimisticJob(recordingId = 5L, jobType = "reprocess_summary", jobId = null, createdAtMs = 5_000L),
        )

        val diff = diffJobTransitions(
            previousJobs = listOf(oldCompleted),
            freshJobs = listOf(oldCompleted),
            optimistic = optimistic,
            nowMs = 7_000L,
        )

        assertFalse(diff.shouldSyncAll)
        assertTrue(diff.finishedRecordingIds.isEmpty())
        assertTrue(diff.events.isEmpty())
        assertTrue(5L in diff.remainingOptimistic)
    }

    @Test
    fun `failed job emits failure event with error message and refreshes recording`() {
        val prev = listOf(
            JobStatusDto(id = 21, recordingId = 8, recordingTitle = "Call", jobType = "reprocess_summary", jobStatus = "processing"),
        )
        val fresh = listOf(
            JobStatusDto(
                id = 21,
                recordingId = 8,
                recordingTitle = "Call",
                jobType = "reprocess_summary",
                jobStatus = "failed",
                errorMessage = "LLM timeout",
            ),
        )

        val diff = diffJobTransitions(prev, fresh, emptyMap(), nowMs = 20_000L)

        assertTrue(diff.shouldSyncAll)
        assertEquals(setOf(8L), diff.finishedRecordingIds)
        assertEquals(1, diff.events.size)
        assertFalse(diff.events.first().succeeded)
        assertEquals("LLM timeout", diff.events.first().errorMessage)
    }

    @Test
    fun `optimistic job past grace timeout falls back to refreshing recording instead of spinning forever`() {
        val optimistic = mapOf(
            9L to OptimisticJob(recordingId = 9L, jobType = "translate_transcription", jobId = null, createdAtMs = 1_000L),
        )

        val diff = diffJobTransitions(emptyList(), emptyList(), optimistic, nowMs = 20_000L)

        assertTrue(diff.shouldSyncAll)
        assertEquals(setOf(9L), diff.finishedRecordingIds)
        assertTrue(diff.remainingOptimistic.isEmpty())
    }

    @Test
    fun aTranscriptionWithoutTextIsNotReportedAsReady() {
        val event = JobCompletionEvent(13, 3, "Silence", "transcribe", succeeded = true)
        val failed = event.withRecordingStatus("FAILED")
        assertFalse(failed.succeeded)
        assertEquals(0L, failed.jobId)
        assertTrue(event.withRecordingStatus("COMPLETED").succeeded)
        assertTrue(event.withRecordingStatus(null).succeeded)
        assertTrue(event.copy(jobType = "convert").withRecordingStatus("FAILED").succeeded)
    }

    @Test
    fun onlyTheFailureOfAStepInBetweenIsShown() {
        val convert = JobCompletionEvent(12, 3, "Talk", "convert", succeeded = true)
        assertFalse(convert.isShown())
        assertTrue(convert.copy(succeeded = false).isShown())
        assertTrue(convert.copy(jobType = "transcribe").isShown())
    }
}
