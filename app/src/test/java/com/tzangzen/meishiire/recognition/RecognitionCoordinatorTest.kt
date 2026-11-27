package com.tzangzen.meishiire.recognition

import com.tzangzen.meishiire.OcrResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean

class RecognitionCoordinatorTest {

    private class FakeRecognizer(
        override val method: RecognitionPlanner.Method,
        private val delayMs: Long = 0,
        private val failureType: RecognitionErrorType? = null,
        private val onCancel: () -> Unit = {}
    ) : Recognizer {
        val wasCalled = AtomicBoolean(false)

        override suspend fun recognize(input: RecognitionInput): RecognizeOutcome {
            wasCalled.set(true)
            try {
                if (delayMs > 0) {
                    delay(delayMs)
                }
            } catch (e: CancellationException) {
                onCancel()
                throw e
            }

            return if (failureType != null) {
                RecognizeOutcome.Failure(method, failureType, "Simulated error")
            } else {
                RecognizeOutcome.Success(
                    method = method,
                    result = OcrResult(company = "Company ${method.name}")
                )
            }
        }
    }

    @Test
    fun coordinate_bothSucceed_orderedByPriority() = runBlocking {
        val externalRecognizer = FakeRecognizer(RecognitionPlanner.Method.EXTERNAL)
        val localDirectRecognizer = FakeRecognizer(RecognitionPlanner.Method.LOCAL_DIRECT)
        val rulesRecognizer = FakeRecognizer(RecognitionPlanner.Method.RULES)

        val coordinator = RecognitionCoordinator(
            recognizers = mapOf(
                RecognitionPlanner.Method.EXTERNAL to externalRecognizer,
                RecognitionPlanner.Method.LOCAL_DIRECT to localDirectRecognizer,
                RecognitionPlanner.Method.RULES to rulesRecognizer
            )
        )

        val result = coordinator.coordinate(
            input = RecognitionInput(),
            externalAvailable = true,
            localDirectAvailable = true
        )

        assertEquals(2, result.successfulOutcomes.size)
        assertEquals(RecognitionPlanner.Method.EXTERNAL, result.successfulOutcomes[0].method)
        assertEquals(RecognitionPlanner.Method.LOCAL_DIRECT, result.successfulOutcomes[1].method)
        assertTrue(result.notices.isEmpty())
    }

    @Test
    fun coordinate_firstFails_triggersFallbackSuccessfully() = runBlocking {
        val externalRecognizer = FakeRecognizer(
            RecognitionPlanner.Method.EXTERNAL,
            failureType = RecognitionErrorType.TIMEOUT
        )
        val localDirectRecognizer = FakeRecognizer(RecognitionPlanner.Method.LOCAL_DIRECT)
        val rulesRecognizer = FakeRecognizer(RecognitionPlanner.Method.RULES)

        val coordinator = RecognitionCoordinator(
            recognizers = mapOf(
                RecognitionPlanner.Method.EXTERNAL to externalRecognizer,
                RecognitionPlanner.Method.LOCAL_DIRECT to localDirectRecognizer,
                RecognitionPlanner.Method.RULES to rulesRecognizer
            )
        )

        val result = coordinator.coordinate(
            input = RecognitionInput(),
            externalAvailable = true,
            localDirectAvailable = true
        )

        assertTrue(rulesRecognizer.wasCalled.get())
        val successfulMethods = result.successfulOutcomes.map { it.method }
        assertEquals(listOf(RecognitionPlanner.Method.LOCAL_DIRECT, RecognitionPlanner.Method.RULES), successfulMethods)
        assertTrue(result.notices.any { it.contains("Fallback triggered") })
    }

    @Test
    fun coordinate_coroutineCancellation_abortsAllUnderlyingRecognizers() = runBlocking {
        val externalCancelled = AtomicBoolean(false)
        val directCancelled = AtomicBoolean(false)

        val externalRecognizer = FakeRecognizer(
            RecognitionPlanner.Method.EXTERNAL,
            delayMs = 2000,
            onCancel = { externalCancelled.set(true) }
        )
        val directRecognizer = FakeRecognizer(
            RecognitionPlanner.Method.LOCAL_DIRECT,
            delayMs = 2000,
            onCancel = { directCancelled.set(true) }
        )

        val coordinator = RecognitionCoordinator(
            recognizers = mapOf(
                RecognitionPlanner.Method.EXTERNAL to externalRecognizer,
                RecognitionPlanner.Method.LOCAL_DIRECT to directRecognizer
            )
        )

        val job = launch {
            coordinator.coordinate(
                input = RecognitionInput(),
                externalAvailable = true,
                localDirectAvailable = true
            )
        }

        delay(50)
        job.cancelAndJoin()

        assertTrue(externalCancelled.get())
        assertTrue(directCancelled.get())
    }

    @Test
    fun defaultTimeout_externalIs30s_othersAre15s() {
        assertEquals(30_000L, RecognitionCoordinator.defaultTimeoutMs(RecognitionPlanner.Method.EXTERNAL))
        assertEquals(15_000L, RecognitionCoordinator.defaultTimeoutMs(RecognitionPlanner.Method.LOCAL_DIRECT))
        assertEquals(15_000L, RecognitionCoordinator.defaultTimeoutMs(RecognitionPlanner.Method.RULES))
    }

    @Test
    fun coordinate_appliesPerMethodTimeout() = runBlocking {
        val externalRecognizer = FakeRecognizer(RecognitionPlanner.Method.EXTERNAL, delayMs = 150)
        val localDirectRecognizer = FakeRecognizer(RecognitionPlanner.Method.LOCAL_DIRECT, delayMs = 150)
        val rulesRecognizer = FakeRecognizer(RecognitionPlanner.Method.RULES)

        val coordinator = RecognitionCoordinator(
            recognizers = mapOf(
                RecognitionPlanner.Method.EXTERNAL to externalRecognizer,
                RecognitionPlanner.Method.LOCAL_DIRECT to localDirectRecognizer,
                RecognitionPlanner.Method.RULES to rulesRecognizer
            ),
            timeoutMsFor = { method ->
                if (method == RecognitionPlanner.Method.EXTERNAL) 500L else 50L
            }
        )

        val result = coordinator.coordinate(
            input = RecognitionInput(),
            externalAvailable = true,
            localDirectAvailable = true
        )

        assertTrue(result.outcomes[RecognitionPlanner.Method.EXTERNAL] is RecognizeOutcome.Success)
        val localOutcome = result.outcomes[RecognitionPlanner.Method.LOCAL_DIRECT]
        assertTrue(localOutcome is RecognizeOutcome.Failure)
        assertEquals(RecognitionErrorType.TIMEOUT, (localOutcome as RecognizeOutcome.Failure).errorType)
    }
}
