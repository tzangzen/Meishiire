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
        private val onCancel: () -> Unit = {},
        private val result: OcrResult = OcrResult(company = "Company ${method.name}"),
        private val uncertainFields: Set<String> = emptySet()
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
                    result = result,
                    uncertainFields = uncertainFields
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

    @Test
    fun coordinate_localDirectAndRulesSucceed_fusesFirstAndKeepsRawRulesSecond() = runBlocking {
        val localResult = OcrResult(
            company = "株式会社テスト",
            department = "第一設計部",
            title = "部長",
            fax = "",
            email = "ai@test.co.jp"
        )
        val rulesResult = OcrResult(
            company = "別会社",
            department = "三田製作所第一設計部",
            title = "営業部長",
            fax = "03-1234-5678",
            email = "rules@test.co.jp"
        )
        val localDirectRecognizer = FakeRecognizer(
            method = RecognitionPlanner.Method.LOCAL_DIRECT,
            result = localResult,
            uncertainFields = setOf("title")
        )
        val rulesRecognizer = FakeRecognizer(
            method = RecognitionPlanner.Method.RULES,
            result = rulesResult
        )

        val coordinator = RecognitionCoordinator(
            recognizers = mapOf(
                RecognitionPlanner.Method.LOCAL_DIRECT to localDirectRecognizer,
                RecognitionPlanner.Method.RULES to rulesRecognizer
            )
        )

        val result = coordinator.coordinate(
            input = RecognitionInput(),
            externalAvailable = false,
            localDirectAvailable = true
        )

        assertEquals(2, result.successfulOutcomes.size)
        val fusedOutcome = result.successfulOutcomes[0]
        assertEquals(RecognitionPlanner.Method.LOCAL_DIRECT, fusedOutcome.method)
        assertEquals(setOf("title"), fusedOutcome.uncertainFields)
        assertEquals("三田製作所第一設計部", fusedOutcome.result.department)
        assertEquals("営業部長", fusedOutcome.result.title)
        assertEquals("03-1234-5678", fusedOutcome.result.fax)
        assertEquals("株式会社テスト", fusedOutcome.result.company)
        assertEquals("ai@test.co.jp", fusedOutcome.result.email)

        val rawRulesOutcome = result.successfulOutcomes[1]
        assertEquals(RecognitionPlanner.Method.RULES, rawRulesOutcome.method)
        assertEquals(rulesResult, rawRulesOutcome.result)
    }

    @Test
    fun coordinate_localDirectFails_returnsRawRulesOutcome() = runBlocking {
        val rulesResult = OcrResult(
            company = "規則会社",
            department = "営業部",
            title = "課長",
            fax = "03-9999-8888"
        )
        val localDirectRecognizer = FakeRecognizer(
            method = RecognitionPlanner.Method.LOCAL_DIRECT,
            failureType = RecognitionErrorType.TIMEOUT
        )
        val rulesRecognizer = FakeRecognizer(
            method = RecognitionPlanner.Method.RULES,
            result = rulesResult
        )

        val coordinator = RecognitionCoordinator(
            recognizers = mapOf(
                RecognitionPlanner.Method.LOCAL_DIRECT to localDirectRecognizer,
                RecognitionPlanner.Method.RULES to rulesRecognizer
            )
        )

        val result = coordinator.coordinate(
            input = RecognitionInput(),
            externalAvailable = false,
            localDirectAvailable = true
        )

        assertEquals(1, result.successfulOutcomes.size)
        assertEquals(RecognitionPlanner.Method.RULES, result.successfulOutcomes[0].method)
        assertEquals(rulesResult, result.successfulOutcomes[0].result)
    }
}
