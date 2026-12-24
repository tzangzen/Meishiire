package com.tzangzen.meishiire.recognition

object RecognitionPlanner {

    enum class Method {
        EXTERNAL,
        LOCAL_DIRECT,
        RULES
    }

    val FULL_PRIORITY_ORDER = listOf(
        Method.EXTERNAL,
        Method.LOCAL_DIRECT,
        Method.RULES
    )

    /**
     * Select execution methods from engine availability. When external is available, always return [EXTERNAL, RULES]
     * (fusion requires rule results); otherwise pick Local Direct -> Rules. Rules are always available.
     */
    fun plan(
        externalAvailable: Boolean,
        localDirectAvailable: Boolean
    ): List<Method> {
        if (externalAvailable) {
            return listOf(Method.EXTERNAL, Method.RULES)
        }
        val availableMethods = mutableListOf<Method>()
        if (localDirectAvailable) {
            availableMethods.add(Method.LOCAL_DIRECT)
        }
        availableMethods.add(Method.RULES)

        return availableMethods.take(2)
    }

    /**
     * Find a fallback method when a planned method fails at runtime.
     * Rule: return the first available method after `failed` in FULL_PRIORITY_ORDER that is not already in `plan`.
     */
    fun fallbackFor(
        failed: Method,
        plan: List<Method>,
        externalAvailable: Boolean,
        localDirectAvailable: Boolean
    ): Method? {
        val failedIndex = FULL_PRIORITY_ORDER.indexOf(failed)
        if (failedIndex == -1) return null

        for (i in (failedIndex + 1) until FULL_PRIORITY_ORDER.size) {
            val candidate = FULL_PRIORITY_ORDER[i]
            if (candidate in plan) continue

            val isCandidateAvailable = when (candidate) {
                Method.EXTERNAL -> externalAvailable
                Method.LOCAL_DIRECT -> localDirectAvailable
                Method.RULES -> true
            }

            if (isCandidateAvailable) {
                return candidate
            }
        }

        return null
    }
}
