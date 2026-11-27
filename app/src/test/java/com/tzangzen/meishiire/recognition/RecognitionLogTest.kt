package com.tzangzen.meishiire.recognition

import com.tzangzen.meishiire.BuildConfig
import com.tzangzen.meishiire.OcrResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

class RecognitionLogTest {

    private class FakeRecognizer(
        override val method: RecognitionPlanner.Method,
        private val labelValue: String? = null,
        private val failureType: RecognitionErrorType? = null
    ) : Recognizer {
        val logLabelReadCount = AtomicInteger(0)

        override val logLabel: String?
            get() {
                logLabelReadCount.incrementAndGet()
                return labelValue
            }

        override suspend fun recognize(input: RecognitionInput): RecognizeOutcome {
            return if (failureType != null) {
                RecognizeOutcome.Failure(method, failureType, "Simulated failure")
            } else {
                RecognizeOutcome.Success(method, OcrResult(company = "Test Co"))
            }
        }
    }

    @Before
    fun setUp() {
        RecognitionLog.debugBuild = true
        RecognitionLog.enabled = true
        RecognitionLog.clear()
    }

    @After
    fun tearDown() {
        RecognitionLog.debugBuild = BuildConfig.DEBUG
        RecognitionLog.enabled = false
        RecognitionLog.clear()
    }

    @Test
    fun record_whenDebugBuildFalse_doesNotRecord() {
        RecognitionLog.debugBuild = false
        RecognitionLog.record(
            RecognitionLog.Entry(
                timeMs = 1_700_000_000_000L,
                attempts = listOf(RecognitionLog.Attempt(RecognitionPlanner.Method.RULES, null, 10L, "OK")),
                adopted = RecognitionPlanner.Method.RULES
            )
        )
        assertTrue(RecognitionLog.snapshot().isEmpty())
    }

    @Test
    fun record_whenEnabledFalse_doesNotRecord() {
        RecognitionLog.enabled = false
        RecognitionLog.record(
            RecognitionLog.Entry(
                timeMs = 1_700_000_000_000L,
                attempts = listOf(RecognitionLog.Attempt(RecognitionPlanner.Method.RULES, null, 10L, "OK")),
                adopted = RecognitionPlanner.Method.RULES
            )
        )
        assertTrue(RecognitionLog.snapshot().isEmpty())
    }

    @Test
    fun record_moreThanMaxEntries_dropsOldestAndKeepsNewestAtEnd() {
        for (i in 0 until 51) {
            RecognitionLog.record(
                RecognitionLog.Entry(
                    timeMs = 1_000L + i,
                    attempts = listOf(RecognitionLog.Attempt(RecognitionPlanner.Method.RULES, null, i.toLong(), "OK")),
                    adopted = RecognitionPlanner.Method.RULES
                )
            )
        }
        val snapshot = RecognitionLog.snapshot()
        assertEquals(RecognitionLog.MAX_ENTRIES, snapshot.size)
        assertEquals(1_001L, snapshot.first().timeMs)
        assertEquals(1_050L, snapshot.last().timeMs)
    }

    @Test
    fun clear_emptiesSnapshot() {
        RecognitionLog.record(
            RecognitionLog.Entry(
                timeMs = 1_700_000_000_000L,
                attempts = listOf(RecognitionLog.Attempt(RecognitionPlanner.Method.RULES, null, 15L, "OK")),
                adopted = RecognitionPlanner.Method.RULES
            )
        )
        assertEquals(1, RecognitionLog.snapshot().size)
        RecognitionLog.clear()
        assertTrue(RecognitionLog.snapshot().isEmpty())
    }

    @Test
    fun formatLine_withLabelAndWithoutLabel_matchesExactFormat() {
        val fixedTimeMs = 1_700_000_000_000L
        val timePrefix = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date(fixedTimeMs))

        val withLabelEntry = RecognitionLog.Entry(
            timeMs = fixedTimeMs,
            attempts = listOf(
                RecognitionLog.Attempt(RecognitionPlanner.Method.EXTERNAL, "anthropic/claude-haiku-5-5", 8123L, "OK"),
                RecognitionLog.Attempt(RecognitionPlanner.Method.RULES, null, 40L, "OK")
            ),
            adopted = RecognitionPlanner.Method.EXTERNAL
        )
        assertEquals(
            "$timePrefix | EXTERNAL[anthropic/claude-haiku-5-5] 8123ms OK | RULES 40ms OK | 采用=EXTERNAL",
            RecognitionLog.formatLine(withLabelEntry)
        )

        val withoutLabelEntry = RecognitionLog.Entry(
            timeMs = fixedTimeMs,
            attempts = listOf(
                RecognitionLog.Attempt(RecognitionPlanner.Method.LOCAL_DIRECT, null, 120L, "PARSING_FAILED")
            ),
            adopted = null
        )
        assertEquals(
            "$timePrefix | LOCAL_DIRECT 120ms PARSING_FAILED | 采用=无",
            RecognitionLog.formatLine(withoutLabelEntry)
        )
    }

    @Test
    fun formatAll_newestFirstAndEmptyWhenNoEntries() {
        assertEquals("", RecognitionLog.formatAll())

        val older = RecognitionLog.Entry(
            timeMs = 1_700_000_000_000L,
            attempts = listOf(RecognitionLog.Attempt(RecognitionPlanner.Method.RULES, null, 20L, "OK")),
            adopted = RecognitionPlanner.Method.RULES
        )
        val newer = RecognitionLog.Entry(
            timeMs = 1_700_000_060_000L,
            attempts = listOf(RecognitionLog.Attempt(RecognitionPlanner.Method.EXTERNAL, "gemini/gemini-2.5-flash-lite", 500L, "OK")),
            adopted = RecognitionPlanner.Method.EXTERNAL
        )
        RecognitionLog.record(older)
        RecognitionLog.record(newer)

        val expected = "${RecognitionLog.formatLine(newer)}\n${RecognitionLog.formatLine(older)}"
        assertEquals(expected, RecognitionLog.formatAll())
    }

    @Test
    fun coordinate_whenEnabled_recordsAttemptsAndAdopted() = runBlocking {
        val externalFake = FakeRecognizer(
            method = RecognitionPlanner.Method.EXTERNAL,
            labelValue = "anthropic/claude-haiku-5-5",
            failureType = RecognitionErrorType.TIMEOUT
        )
        val rulesFake = FakeRecognizer(
            method = RecognitionPlanner.Method.RULES,
            labelValue = null,
            failureType = null
        )

        val coordinator = RecognitionCoordinator(
            recognizers = mapOf(
                RecognitionPlanner.Method.EXTERNAL to externalFake,
                RecognitionPlanner.Method.RULES to rulesFake
            )
        )

        coordinator.coordinate(
            input = RecognitionInput(bitmap = null),
            externalAvailable = true,
            localDirectAvailable = false
        )

        val snapshot = RecognitionLog.snapshot()
        assertEquals(1, snapshot.size)
        val entry = snapshot[0]
        assertEquals(RecognitionPlanner.Method.RULES, entry.adopted)
        assertEquals(2, entry.attempts.size)

        val externalAttempt = entry.attempts.find { it.method == RecognitionPlanner.Method.EXTERNAL }
        val rulesAttempt = entry.attempts.find { it.method == RecognitionPlanner.Method.RULES }
        assertNotNull(externalAttempt)
        assertNotNull(rulesAttempt)
        assertEquals("TIMEOUT", externalAttempt!!.result)
        assertEquals("anthropic/claude-haiku-5-5", externalAttempt.label)
        assertTrue(externalAttempt.elapsedMs >= 0L)
        assertEquals("OK", rulesAttempt!!.result)
        assertNull(rulesAttempt.label)
        assertTrue(rulesAttempt.elapsedMs >= 0L)
    }

    @Test
    fun coordinate_whenDisabled_doesNotRecordAndDoesNotReadLogLabel() = runBlocking {
        RecognitionLog.enabled = false
        val externalFake = FakeRecognizer(
            method = RecognitionPlanner.Method.EXTERNAL,
            labelValue = "anthropic/claude-haiku-5-5",
            failureType = RecognitionErrorType.TIMEOUT
        )
        val rulesFake = FakeRecognizer(
            method = RecognitionPlanner.Method.RULES,
            labelValue = null,
            failureType = null
        )

        val coordinator = RecognitionCoordinator(
            recognizers = mapOf(
                RecognitionPlanner.Method.EXTERNAL to externalFake,
                RecognitionPlanner.Method.RULES to rulesFake
            )
        )

        coordinator.coordinate(
            input = RecognitionInput(bitmap = null),
            externalAvailable = true,
            localDirectAvailable = false
        )

        assertTrue(RecognitionLog.snapshot().isEmpty())
        assertEquals(0, externalFake.logLabelReadCount.get())
        assertEquals(0, rulesFake.logLabelReadCount.get())
    }
}
