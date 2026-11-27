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
     * 根据各引擎的可用性，按照 External -> Local Direct -> Rules 顺序
     * 选取可用方式，最多返回前 2 个。Rules 永远可用。
     */
    fun plan(
        externalAvailable: Boolean,
        localDirectAvailable: Boolean
    ): List<Method> {
        val availableMethods = mutableListOf<Method>()
        if (externalAvailable) {
            availableMethods.add(Method.EXTERNAL)
        }
        if (localDirectAvailable) {
            availableMethods.add(Method.LOCAL_DIRECT)
        }
        availableMethods.add(Method.RULES)

        return availableMethods.take(2)
    }

    /**
     * 当计划中的某个方式运行中失败时，寻找替补方式。
     * 规则：在全量优先级队列中寻找排在 failed 之后、当前计划之外、且当前可用的第一个方式。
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
