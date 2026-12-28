package com.tzangzen.meishiire

enum class MeishiFieldTarget(val displayNameRes: Int) {
    NONE(R.string.csv_col_none),
    LAST_NAME(R.string.hint_last_name),
    FIRST_NAME(R.string.hint_first_name),
    FULL_NAME(R.string.csv_target_full_name),
    LAST_NAME_KANA(R.string.hint_last_name_kana),
    FIRST_NAME_KANA(R.string.hint_first_name_kana),
    FULL_NAME_KANA(R.string.sort_by_name_reading),
    COMPANY(R.string.hint_company),
    DEPARTMENT(R.string.hint_department),
    TITLE(R.string.hint_title),
    PHONE_MAIN(R.string.hint_phone_main),
    PHONE_DIRECT(R.string.hint_phone_direct),
    PHONE_MOBILE(R.string.hint_phone_mobile),
    FAX(R.string.hint_fax),
    EMAIL(R.string.hint_email),
    WEBSITE(R.string.hint_website),
    ADDRESS(R.string.hint_address),
    NOTES(R.string.label_notes),
    TAGS(R.string.label_tags),
    ID(R.string.csv_target_id);

    companion object {
        fun inferTarget(headerName: String): MeishiFieldTarget {
            val h = headerName.trim().lowercase()
                .replace(" ", "")
                .replace(" ", "")
                .replace("_", "")
                .replace("-", "")
                .replace("（", "(")
                .replace("）", ")")

            return when {
                h in listOf("姓", "苗字", "lastname", "surname", "familyname") -> LAST_NAME
                h in listOf("名", "下の名前", "firstname", "givenname") -> FIRST_NAME
                h in listOf("氏名", "名前", "お名前", "fullname", "name") -> FULL_NAME

                h in listOf("セイ", "姓カナ", "姓ふりがな", "姓(読み)", "姓(よみ)", "lastnamekana", "sei") -> LAST_NAME_KANA
                h in listOf("メイ", "名カナ", "名ふりがな", "名(読み)", "名(よみ)", "firstnamekana", "mei") -> FIRST_NAME_KANA
                h in listOf("フリガナ", "ふりがな", "カナ", "かな", "読み", "よみ", "kananame", "reading") -> FULL_NAME_KANA

                h in listOf("会社名", "企業名", "法人名", "勤務先", "所属企業", "会社", "company", "organization", "corp") -> COMPANY
                h in listOf("部署", "所属", "部門", "課", "本部", "所属部署", "部署名", "department", "division", "dept") -> DEPARTMENT
                h in listOf("役職", "肩書", "職位", "称号", "役職・肩書", "役職・肩書(..", "title", "position", "role") -> TITLE

                h in listOf("代表電話", "会社電話", "代表tel", "tel会社", "tel", "phone", "電話", "電話番号", "companyphone", "mainphone") -> PHONE_MAIN
                h in listOf("直通", "直通電話", "ダイヤルイン", "tel直通", "direct", "dialin", "directphone") -> PHONE_DIRECT
                h in listOf("携帯", "携帯電話", "モバイル", "携帯電話番号", "mobile", "cell", "cellphone", "mobilephone") -> PHONE_MOBILE
                h in listOf("fax", "fax番号", "会社fax", "ファックス", "ファクシミリ") -> FAX

                h in listOf("email", "e-mail", "mail", "メール", "メールアドレス") -> EMAIL
                h in listOf("web", "url", "hp", "ホームページ", "ウェブサイト", "website") -> WEBSITE
                h in listOf("住所", "所在地", "勤務先住所", "会社住所", "address", "location") -> ADDRESS
                h in listOf("備考", "メモ", "ノート", "notes", "memo", "comment", "remarks") -> NOTES
                h in listOf("タグ", "ラベル", "tags", "tag", "labels", "label", "分类", "类别", "标签") -> TAGS
                h in listOf("id", "名刺id", "cardid") -> ID

                else -> NONE
            }
        }
    }
}
