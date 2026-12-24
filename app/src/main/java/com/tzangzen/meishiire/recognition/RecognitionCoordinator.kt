package com.tzangzen.meishiire.recognition

import com.tzangzen.meishiire.Meishi
import com.tzangzen.meishiire.parser.LibrarySnap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Collections

data class CoordinatorResult(
    val outcomes: Map<RecognitionPlanner.Method, RecognizeOutcome>,
    val successfulOutcomes: List<RecognizeOutcome.Success>,
    val notices: List<String>
)

class RecognitionCoordinator(
    private val recognizers: Map<RecognitionPlanner.Method, Recognizer>,
    private val timeoutMsFor: (RecognitionPlanner.Method) -> Long = { defaultTimeoutMs(it) },
    private val libraryProvider: (() -> List<Meishi>)? = null
) {

    suspend fun coordinate(
        input: RecognitionInput,
        externalAvailable: Boolean,
        localDirectAvailable: Boolean,
        onOutcome: (RecognizeOutcome) -> Unit = {}
    ): CoordinatorResult = coroutineScope {
        val startMs = System.currentTimeMillis()
        val initialPlan = RecognitionPlanner.plan(
            externalAvailable = externalAvailable,
            localDirectAvailable = localDirectAvailable,
        )
        val activeOutcomes = mutableMapOf<RecognitionPlanner.Method, RecognizeOutcome>()
        val deduplicatedNotices = mutableSetOf<String>()
        val attempts = Collections.synchronizedList(mutableListOf<RecognitionLog.Attempt>())

        val plannedMethods = initialPlan.toMutableList()

        suspend fun executeMethod(method: RecognitionPlanner.Method): RecognizeOutcome {
            val startNanos = System.nanoTime()
            val recognizer = recognizers[method]
            val outcome = if (recognizer == null) {
                RecognizeOutcome.Failure(
                    method = method,
                    errorType = RecognitionErrorType.MODEL_UNAVAILABLE,
                    message = "Recognizer not provided for $method"
                )
            } else {
                val timeoutMs = timeoutMsFor(method)
                try {
                    val innerOutcome = withTimeoutOrNull(timeoutMs) {
                        recognizer.recognize(input)
                    }
                    innerOutcome ?: RecognizeOutcome.Failure(
                        method = method,
                        errorType = RecognitionErrorType.TIMEOUT,
                        message = "Execution timed out after ${timeoutMs}ms"
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    RecognizeOutcome.Failure(
                        method = method,
                        errorType = RecognitionErrorType.UNKNOWN,
                        message = e.message
                    )
                }
            }
            if (RecognitionLog.isActive()) {
                val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)
                val result = when (outcome) {
                    is RecognizeOutcome.Success -> "OK"
                    is RecognizeOutcome.Failure -> outcome.errorType.name
                }
                attempts.add(
                    RecognitionLog.Attempt(
                        method = method,
                        label = recognizer?.logLabel,
                        elapsedMs = elapsedMs,
                        result = result
                    )
                )
            }
            return outcome
        }

        val initialDeferreds = plannedMethods.map { method ->
            async {
                val outcome = executeMethod(method)
                onOutcome(outcome)
                Pair(method, outcome)
            }
        }

        for (deferred in initialDeferreds) {
            val (method, outcome) = deferred.await()
            activeOutcomes[method] = outcome

            if (outcome is RecognizeOutcome.Failure) {
                val notice = "Method ${method.name} failed (${outcome.errorType.name})"
                deduplicatedNotices.add(notice)

                val fallback = RecognitionPlanner.fallbackFor(
                    failed = method,
                    plan = plannedMethods,
                    externalAvailable = externalAvailable,
                    localDirectAvailable = localDirectAvailable,
                        )
                if (fallback != null && fallback !in plannedMethods) {
                    plannedMethods.add(fallback)
                    val fallbackNotice = "Fallback triggered: switching to ${fallback.name}"
                    deduplicatedNotices.add(fallbackNotice)

                    val fallbackOutcome = executeMethod(fallback)
                    onOutcome(fallbackOutcome)
                    activeOutcomes[fallback] = fallbackOutcome
                    if (fallbackOutcome is RecognizeOutcome.Failure) {
                        deduplicatedNotices.add("Fallback ${fallback.name} failed (${fallbackOutcome.errorType.name})")
                    }
                }
            }
        }

        val rawSuccessful = RecognitionPlanner.FULL_PRIORITY_ORDER
            .mapNotNull { activeOutcomes[it] }
            .filterIsInstance<RecognizeOutcome.Success>()
        val first = rawSuccessful.firstOrNull()
        val rulesOutcome = activeOutcomes[RecognitionPlanner.Method.RULES] as? RecognizeOutcome.Success
        val fusedResult = when {
            first?.method == RecognitionPlanner.Method.EXTERNAL && rulesOutcome != null ->
                RuleFusion.fuseExternal(first.result, rulesOutcome.result)
            first?.method == RecognitionPlanner.Method.LOCAL_DIRECT && rulesOutcome != null ->
                RuleFusion.fuse(first.result, rulesOutcome.result)
            else -> null
        }
        val successful = if (first != null && fusedResult != null) {
            listOf(first.copy(result = fusedResult)) + rawSuccessful.drop(1)
        } else {
            rawSuccessful
        }

        if (RecognitionLog.isActive()) {
            val attemptsSnapshot = synchronized(attempts) { attempts.toList() }
            val fusion = if (first != null && fusedResult != null) {
                val b = first.result
                val bFullName = listOf(b.lastName, b.firstName).filter { it.isNotEmpty() }.joinToString(" ")
                val fFullName = listOf(fusedResult.lastName, fusedResult.firstName).filter { it.isNotEmpty() }.joinToString(" ")
                listOf(
                    "fullName" to (bFullName to fFullName),
                    "company" to (b.company to fusedResult.company),
                    "email" to (b.email to fusedResult.email),
                    "website" to (b.website to fusedResult.website),
                    "fax" to (b.fax to fusedResult.fax),
                    "phoneMain" to (b.phoneMain to fusedResult.phoneMain),
                    "phoneMobile" to (b.phoneMobile to fusedResult.phoneMobile),
                    "title" to (b.title to fusedResult.title),
                    "department" to (b.department to fusedResult.department)
                ).filter { (_, v) -> v.first != v.second }
                    .joinToString("；") { (k, v) -> "$k:「${v.first}」→「${v.second}」" }
            } else {
                ""
            }
            RecognitionLog.record(
                RecognitionLog.Entry(
                    timeMs = startMs,
                    attempts = attemptsSnapshot,
                    adopted = successful.firstOrNull()?.method,
                    fusion = fusion
                )
            )
        }

        val snappedSuccessful = if (libraryProvider != null && successful.isNotEmpty()) {
            val lib = try {
                withContext(Dispatchers.IO) { libraryProvider.invoke() }
            } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
            if (lib.isEmpty()) successful else successful.map { it.copy(result = LibrarySnap.snap(it.result, lib)) }
        } else {
            successful
        }

        CoordinatorResult(
            outcomes = activeOutcomes,
            successfulOutcomes = snappedSuccessful,
            notices = deduplicatedNotices.toList()
        )
    }

    companion object {
        const val EXTERNAL_TIMEOUT_MS = 30_000L
        const val DEFAULT_TIMEOUT_MS = 15_000L

        fun defaultTimeoutMs(method: RecognitionPlanner.Method): Long =
            if (method == RecognitionPlanner.Method.EXTERNAL) EXTERNAL_TIMEOUT_MS else DEFAULT_TIMEOUT_MS
    }
}
