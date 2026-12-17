package com.tzangzen.meishiire.recognition

import com.tzangzen.meishiire.OcrResult
import java.text.Normalizer

object RuleFusion {

    // 仅用于跨引擎字段比对：消除全半角、常见括号/分隔符与「兼」差异，取值仍用原串
    private val STRIP_FOR_COMPARE = Regex("""[・·•･()（）\[\]【】「」\s/、,;；兼]""")

    fun fuse(local: OcrResult, rules: OcrResult): OcrResult = local.copy(
        // 离线 tune 修27／伤0、val 修5／伤0
        fax = fillIfBlank(local.fax, rules.fax),
        // 离线 tune 修9／伤0、val 修4／伤1
        phoneMain = fillIfBlank(local.phoneMain, rules.phoneMain),
        // 离线 tune 修4／伤0、val 修1／伤0
        phoneMobile = fillIfBlank(local.phoneMobile, rules.phoneMobile),
        // 离线 tune 修53／伤3、val 修12／伤1
        title = fuseTitle(local.title, rules.title),
        // 离线 tune 修54／伤4、val 修20／伤0
        department = fuseDepartment(local.department, rules.department)
    )

    private fun n(s: String): String =
        STRIP_FOR_COMPARE.replace(Normalizer.normalize(s, Normalizer.Form.NFKC), "")

    private fun fillIfBlank(localVal: String, rulesVal: String): String =
        if (n(localVal).isEmpty() && n(rulesVal).isNotEmpty()) rulesVal else localVal

    private fun fuseTitle(localTitle: String, rulesTitle: String): String {
        val a = n(localTitle)
        val r = n(rulesTitle)
        return if (r.isNotEmpty() && (a.isEmpty() || r in a || a in r)) rulesTitle else localTitle
    }

    private fun fuseDepartment(localDept: String, rulesDept: String): String {
        val a = n(localDept)
        val r = n(rulesDept)
        if (a.isEmpty() || r == a || !r.endsWith(a)) return localDept
        val p = r.removeSuffix(a)
        return if (p.length >= 2 && a !in p) rulesDept else localDept
    }
}
