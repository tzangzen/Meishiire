package com.tzangzen.meishiire.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecognitionPlannerTest {

    @Test
    fun plan_allAvailable_takesTopTwo() {
        val plan = RecognitionPlanner.plan(
            externalAvailable = true,
            localDirectAvailable = true
        )
        assertEquals(
            listOf(RecognitionPlanner.Method.EXTERNAL, RecognitionPlanner.Method.LOCAL_DIRECT),
            plan
        )
    }

    @Test
    fun plan_externalAndRulesOnly() {
        val plan = RecognitionPlanner.plan(
            externalAvailable = true,
            localDirectAvailable = false
        )
        assertEquals(
            listOf(RecognitionPlanner.Method.EXTERNAL, RecognitionPlanner.Method.RULES),
            plan
        )
    }

    @Test
    fun plan_directAndRulesOnly() {
        val plan = RecognitionPlanner.plan(
            externalAvailable = false,
            localDirectAvailable = true
        )
        assertEquals(
            listOf(RecognitionPlanner.Method.LOCAL_DIRECT, RecognitionPlanner.Method.RULES),
            plan
        )
    }

    @Test
    fun plan_rulesOnly() {
        val plan = RecognitionPlanner.plan(
            externalAvailable = false,
            localDirectAvailable = false
        )
        assertEquals(
            listOf(RecognitionPlanner.Method.RULES),
            plan
        )
    }

    @Test
    fun fallbackFor_externalFails_directAvailable_returnsDirect() {
        val fallback = RecognitionPlanner.fallbackFor(
            failed = RecognitionPlanner.Method.EXTERNAL,
            plan = listOf(RecognitionPlanner.Method.EXTERNAL, RecognitionPlanner.Method.RULES),
            externalAvailable = true,
            localDirectAvailable = true
        )
        assertEquals(RecognitionPlanner.Method.LOCAL_DIRECT, fallback)
    }

    @Test
    fun fallbackFor_externalFails_directAlreadyInPlan_returnsRules() {
        val fallback = RecognitionPlanner.fallbackFor(
            failed = RecognitionPlanner.Method.EXTERNAL,
            plan = listOf(RecognitionPlanner.Method.EXTERNAL, RecognitionPlanner.Method.LOCAL_DIRECT),
            externalAvailable = true,
            localDirectAvailable = true
        )
        assertEquals(RecognitionPlanner.Method.RULES, fallback)
    }

    @Test
    fun fallbackFor_allAvailableAlreadyInPlan_returnsNull() {
        val fallback = RecognitionPlanner.fallbackFor(
            failed = RecognitionPlanner.Method.EXTERNAL,
            plan = listOf(RecognitionPlanner.Method.EXTERNAL, RecognitionPlanner.Method.LOCAL_DIRECT, RecognitionPlanner.Method.RULES),
            externalAvailable = true,
            localDirectAvailable = true
        )
        assertNull(fallback)
    }

    @Test
    fun fallbackFor_directFails_returnsRulesIfNotInPlan() {
        val fallback = RecognitionPlanner.fallbackFor(
            failed = RecognitionPlanner.Method.LOCAL_DIRECT,
            plan = listOf(RecognitionPlanner.Method.EXTERNAL, RecognitionPlanner.Method.LOCAL_DIRECT),
            externalAvailable = true,
            localDirectAvailable = true
        )
        assertEquals(RecognitionPlanner.Method.RULES, fallback)
    }
}
