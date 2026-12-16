package com.tzangzen.meishiire

import android.content.Context
import java.text.Normalizer

enum class PickSide { EXISTING, INCOMING }

enum class DiffLockState {
    UNLOCKED,
    LOCKED_TO_EXISTING, // 导入方为空，只能选已有
    LOCKED_TO_INCOMING  // 已有方为空，只能选导入
}

data class FieldDiffItem(
    val fieldKey: String,
    val fieldLabelResId: Int,
    val existingValue: String,
    val incomingValue: String,
    val isDifferent: Boolean,
    val lockState: DiffLockState,
    var selectedSide: PickSide,
    val hintResId: Int
)

data class DuplicateReasonItem(
    val title: String,
    val matchedValue: String
)

object DuplicateDiffEngine {

    /**
     * 将全角字符（英数、符号、空格）转为半角，并转小写
     */
    fun normalizeForComparison(input: String, isPhoneOrFax: Boolean = false): String {
        if (input.isBlank()) return ""
        // Unicode NFKC 标准化（全角字母数字及符号转为半角）
        var s = Normalizer.normalize(input, Normalizer.Form.NFKC)
            .trim()
            .lowercase()
        // 去除常见的全半角空白
        s = s.replace(Regex("[\\s ]+"), " ")

        if (isPhoneOrFax) {
            // 剔除电话中的连字符、括号、空格与前导+
            s = s.replace(Regex("[\\-\\s()（）+.]"), "")
            if (s.startsWith("81")) {
                s = "0" + s.substring(2)
            }
        }
        return s
    }

    /**
     * 判断两个字符串在规范化后是否相同
     */
    fun areValuesEquivalent(a: String, b: String, isPhoneOrFax: Boolean = false): Boolean {
        val normA = normalizeForComparison(a, isPhoneOrFax)
        val normB = normalizeForComparison(b, isPhoneOrFax)
        return normA == normB
    }

    /**
     * 对比已有与导入的名片字段列表
     */
    fun compareFields(context: Context, existing: Meishi, incoming: Meishi): List<FieldDiffItem> {
        val definitions = listOf(
            Triple("name", R.string.field_full_name, Pair("${existing.lastName} ${existing.firstName}".trim(), "${incoming.lastName} ${incoming.firstName}".trim())),
            Triple("kana", R.string.field_kana, Pair("${existing.lastNameKana} ${existing.firstNameKana}".trim(), "${incoming.lastNameKana} ${incoming.firstNameKana}".trim())),
            Triple("company", R.string.field_company, Pair(existing.company, incoming.company)),
            Triple("department", R.string.field_department, Pair(existing.department, incoming.department)),
            Triple("title", R.string.field_title, Pair(existing.title, incoming.title)),
            Triple("phoneMain", R.string.field_phone_main, Pair(existing.phoneMain, incoming.phoneMain)),
            Triple("phoneDirect", R.string.field_phone_direct, Pair(existing.phoneDirect, incoming.phoneDirect)),
            Triple("phoneMobile", R.string.field_phone_mobile, Pair(existing.phoneMobile, incoming.phoneMobile)),
            Triple("fax", R.string.field_fax, Pair(existing.fax, incoming.fax)),
            Triple("email", R.string.field_email, Pair(existing.email, incoming.email)),
            Triple("website", R.string.field_website, Pair(existing.website, incoming.website)),
            Triple("address", R.string.field_address, Pair(existing.address, incoming.address))
        )

        return definitions.map { (key, labelRes, values) ->
            val valA = values.first.trim()
            val valB = values.second.trim()
            val isPhone = key.startsWith("phone") || key == "fax"
            val equivalent = areValuesEquivalent(valA, valB, isPhone)

            if (equivalent) {
                FieldDiffItem(
                    fieldKey = key,
                    fieldLabelResId = labelRes,
                    existingValue = valA,
                    incomingValue = valB,
                    isDifferent = false,
                    lockState = DiffLockState.UNLOCKED,
                    selectedSide = PickSide.EXISTING,
                    hintResId = 0
                )
            } else {
                val lockState: DiffLockState
                val defaultPick: PickSide
                val hintRes: Int

                when {
                    valB.isEmpty() -> {
                        lockState = DiffLockState.LOCKED_TO_EXISTING
                        defaultPick = PickSide.EXISTING
                        hintRes = R.string.dup_hint_incoming_empty
                    }
                    valA.isEmpty() -> {
                        lockState = DiffLockState.LOCKED_TO_INCOMING
                        defaultPick = PickSide.INCOMING
                        hintRes = R.string.dup_hint_existing_empty
                    }
                    valA.contains(valB, ignoreCase = true) && !valB.contains(valA, ignoreCase = true) -> {
                        lockState = DiffLockState.UNLOCKED
                        defaultPick = PickSide.EXISTING
                        hintRes = R.string.dup_hint_existing_more_complete
                    }
                    valB.contains(valA, ignoreCase = true) && !valA.contains(valB, ignoreCase = true) -> {
                        lockState = DiffLockState.UNLOCKED
                        defaultPick = PickSide.INCOMING
                        hintRes = R.string.dup_hint_incoming_more_complete
                    }
                    else -> {
                        lockState = DiffLockState.UNLOCKED
                        defaultPick = PickSide.INCOMING
                        hintRes = R.string.dup_hint_different_default_incoming
                    }
                }

                FieldDiffItem(
                    fieldKey = key,
                    fieldLabelResId = labelRes,
                    existingValue = valA,
                    incomingValue = valB,
                    isDifferent = true,
                    lockState = lockState,
                    selectedSide = defaultPick,
                    hintResId = hintRes
                )
            }
        }
    }

    /**
     * 基于用户的挑选结果生成最终合并后的 Meishi 对象
     */
    fun createMergedMeishi(
        existing: Meishi,
        incoming: Meishi,
        choices: Map<String, PickSide>,
        labelOf: ((Int) -> String)? = null
    ): Pair<Meishi, List<String>> {
        val updatedFieldLabels = mutableListOf<String>()

        fun pickStr(key: String, oldV: String, newV: String, labelRes: Int): String {
            val choice = choices[key] ?: (if (newV.isNotBlank()) PickSide.INCOMING else PickSide.EXISTING)
            return if (choice == PickSide.INCOMING) {
                if (newV.isNotBlank() && newV.trim() != oldV.trim()) {
                    labelOf?.let { updatedFieldLabels.add(it(labelRes)) }
                }
                newV.trim()
            } else {
                oldV.trim()
            }
        }

        // 姓名与假名按整体或者组件继承
        val nameChoice = choices["name"] ?: PickSide.EXISTING
        val lastName = if (nameChoice == PickSide.INCOMING && incoming.lastName.isNotBlank()) {
            if (incoming.lastName != existing.lastName) labelOf?.let { updatedFieldLabels.add(it(R.string.field_name)) }
            incoming.lastName
        } else existing.lastName

        val firstName = if (nameChoice == PickSide.INCOMING && incoming.firstName.isNotBlank()) {
            incoming.firstName
        } else existing.firstName

        val kanaChoice = choices["kana"] ?: PickSide.EXISTING
        val lastNameKana = if (kanaChoice == PickSide.INCOMING && incoming.lastNameKana.isNotBlank()) {
            if (incoming.lastNameKana != existing.lastNameKana) labelOf?.let { updatedFieldLabels.add(it(R.string.field_kana)) }
            incoming.lastNameKana
        } else existing.lastNameKana

        val firstNameKana = if (kanaChoice == PickSide.INCOMING && incoming.firstNameKana.isNotBlank()) {
            incoming.firstNameKana
        } else existing.firstNameKana

        val finalImagePath = if (existing.imagePath.isNotBlank()) existing.imagePath else incoming.imagePath
        val finalBackImagePath = if (existing.backImagePath.isNotBlank()) existing.backImagePath else incoming.backImagePath

        val merged = existing.copy(
            lastName = lastName,
            firstName = firstName,
            lastNameKana = lastNameKana,
            firstNameKana = firstNameKana,
            company = pickStr("company", existing.company, incoming.company, R.string.field_company),
            department = pickStr("department", existing.department, incoming.department, R.string.field_department),
            title = pickStr("title", existing.title, incoming.title, R.string.field_title),
            phoneMain = pickStr("phoneMain", existing.phoneMain, incoming.phoneMain, R.string.field_phone_main),
            phoneDirect = pickStr("phoneDirect", existing.phoneDirect, incoming.phoneDirect, R.string.field_phone_direct),
            phoneMobile = pickStr("phoneMobile", existing.phoneMobile, incoming.phoneMobile, R.string.field_phone_mobile),
            fax = pickStr("fax", existing.fax, incoming.fax, R.string.field_fax),
            email = pickStr("email", existing.email, incoming.email, R.string.field_email),
            website = pickStr("website", existing.website, incoming.website, R.string.field_website),
            address = pickStr("address", existing.address, incoming.address, R.string.field_address),
            notes = existing.notes.ifBlank { incoming.notes },
            imagePath = finalImagePath,
            backImagePath = finalBackImagePath,
            cardLang = existing.cardLang?.ifBlank { null } ?: incoming.cardLang
        )
        return Pair(merged, updatedFieldLabels.distinct())
    }

    /**
     * 分析已有与导入的名片，生成带实际匹配值的理由列表及是否仅姓名相同的标志
     */
    fun analyzeDuplicateReasons(context: Context, existing: Meishi, incoming: Meishi): Pair<List<DuplicateReasonItem>, Boolean> {
        val reasons = mutableListOf<DuplicateReasonItem>()

        val normPhoneEx = normalizeForComparison(existing.phoneMobile, true)
        val normPhoneIn = normalizeForComparison(incoming.phoneMobile, true)
        val normDirectEx = normalizeForComparison(existing.phoneDirect, true)
        val normDirectIn = normalizeForComparison(incoming.phoneDirect, true)

        var hasPhoneMatch = false
        if (normPhoneIn.isNotEmpty() && (normPhoneIn == normPhoneEx || normPhoneIn == normDirectEx)) {
            val title = context.getString(R.string.dup_reason_title_format, context.getString(R.string.field_phone_mobile))
            reasons.add(DuplicateReasonItem(title, incoming.phoneMobile.trim()))
            hasPhoneMatch = true
        } else if (normDirectIn.isNotEmpty() && (normDirectIn == normPhoneEx || normDirectIn == normDirectEx)) {
            val title = context.getString(R.string.dup_reason_title_format, context.getString(R.string.field_phone_direct))
            reasons.add(DuplicateReasonItem(title, incoming.phoneDirect.trim()))
            hasPhoneMatch = true
        }

        val normEmailEx = normalizeForComparison(existing.email)
        val normEmailIn = normalizeForComparison(incoming.email)
        var hasEmailMatch = false
        if (normEmailIn.isNotEmpty() && normEmailEx == normEmailIn) {
            val title = context.getString(R.string.dup_reason_title_format, context.getString(R.string.field_email))
            reasons.add(DuplicateReasonItem(title, incoming.email.trim()))
            hasEmailMatch = true
        }

        val nameEx = "${existing.lastName} ${existing.firstName}".trim()
        val nameIn = "${incoming.lastName} ${incoming.firstName}".trim()
        val normNameEx = normalizeForComparison(nameEx)
        val normNameIn = normalizeForComparison(nameIn)
        var hasNameMatch = false
        if (normNameIn.isNotEmpty() && normNameEx == normNameIn) {
            val title = context.getString(R.string.dup_reason_title_format, context.getString(R.string.field_full_name))
            reasons.add(DuplicateReasonItem(title, nameIn))
            hasNameMatch = true
        }

        val normCompEx = normalizeForComparison(existing.company)
        val normCompIn = normalizeForComparison(incoming.company)
        if (normCompIn.isNotEmpty() && (normCompEx == normCompIn || normCompEx.contains(normCompIn) || normCompIn.contains(normCompEx))) {
            val title = context.getString(R.string.dup_reason_title_format, context.getString(R.string.field_company))
            reasons.add(DuplicateReasonItem(title, incoming.company.trim()))
        }

        val isNameOnly = hasNameMatch && !hasPhoneMatch && !hasEmailMatch
        return Pair(reasons, isNameOnly)
    }
}
