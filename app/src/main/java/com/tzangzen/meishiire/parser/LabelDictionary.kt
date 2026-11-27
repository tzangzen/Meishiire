package com.tzangzen.meishiire.parser

enum class LabelCategory {
    MAIN,
    DIRECT,
    MOBILE,
    FAX,
    TOLL_FREE,
    EMAIL,
    WEBSITE,
    ADDRESS
}

object LabelDictionary {
    val MAIN_LABELS = listOf(
        "代表電話", "代表", "電話", "电话", "Office", "Main", "TEL", "Tel", "tel", "T"
    )

    val DIRECT_LABELS = listOf(
        "直通電話", "直通", "直线", "Direct", "DID", "D.L.", "DL", "D"
    )

    val MOBILE_LABELS = listOf(
        "携帯電話", "携帯", "手機", "手机", "Mobile", "Cell", "携", "M"
    )

    val FAX_LABELS = listOf(
        "ファックス", "ファクス", "傳真", "传真", "FAX", "Fax", "fax", "F"
    )

    val TOLL_FREE_LABELS = listOf(
        "フリーダイヤル", "Toll Free", "Toll-Free"
    )

    // 切分同一行多个“标签+号码”片段：支持 TEL/FAX/携帯/Mobile/Direct/DID/D.L./T/D/M/F 等
    val MULTI_PHONE_SPLIT_REGEX = Regex(
        """(?<=\s|^)(?=(?:TEL|Tel|tel|FAX|Fax|fax|Mobile|Cell|Direct|DID|D\.L\.|DL|フリーダイヤル|代表電話|直通電話|携帯電話|電話|电话|直通|直线|携帯|手机|手機|ファックス|ファクス|传真|傳真)\b|[(（]?(?:代表|直通|携帯|FAX|TEL|Main|Direct|Mobile)[)）]?\s*[:：]?|[TDMF]\s*[:：.]?\s*\+?\d)""",
        RegexOption.IGNORE_CASE
    )
}
