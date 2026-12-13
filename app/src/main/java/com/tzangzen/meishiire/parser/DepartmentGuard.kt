package com.tzangzen.meishiire.parser

object DepartmentGuard {

    // 截断本地AI误拼在部门尾部的职位串（取最靠前的“部门词＋职位词”切点，不含“兼”单字分支以免误伤兼任部门）
    private val TRAILING_TITLE_REGEX = Regex(
        """^(.*?(?:部|課|室|所|センター|グループ|チーム|G|科|係|局|本部|工場|支社|支店|事業部|営業所|研究所|事務所|ラボ))(?:取締役|執行役員|理事|部長|副部長|次長|課長|副課長|係長|主任|主幹|主査|主席|室長|所長|センター長|工場長|支店長|リーダー|マネージャー|マネジャー|統括|代理|担当|兼務).*$"""
    )

    fun guard(department: String): String {
        if (department.isEmpty()) return department
        val match = TRAILING_TITLE_REGEX.matchEntire(department) ?: return department
        val head = match.groupValues[1]
        return head.ifEmpty { department }
    }
}
