package com.tzangzen.meishiire.debug

import java.text.Normalizer
import java.util.Locale

object LocalAiFieldCompare {

    val FIELDS: List<String> = listOf(
        "lastName", "firstName", "fullName", "lastNameKana", "firstNameKana",
        "company", "department", "title", "phoneMain", "phoneDirect",
        "phoneMobile", "fax", "email", "website", "address",
    )

    enum class Category { MATCH, BOTH_EMPTY, MISSING, EXTRA, DIFF }

    enum class NameDiffKind {
        ONE_CHAR, MULTI_CHAR_SAME_LEN, LEN_DIFF_CONTAINED, LEN_DIFF_OTHER, SPLIT_ONLY,
    }

    private val PHONE_FIELDS = setOf("phoneMain", "phoneDirect", "phoneMobile", "fax")
    private val POSTAL_REGEX = Regex("""(\d{3})[-‐－ー―](\d{4})""")
    private val SPLIT_DIFF_CATS = setOf(Category.DIFF, Category.MISSING, Category.EXTRA)

    fun norm(field: String, s: String?): String {
        val nfkc = Normalizer.normalize(s.orEmpty(), Normalizer.Form.NFKC)
        if (field == "title") {
            return nfkc.split('\n', '\r', '/')
                .map { it.filterNot(Char::isWhitespace) }
                .filter { it.isNotEmpty() }
                .joinToString("")
        }
        val base = nfkc.filterNot(Char::isWhitespace)
        return when (field) {
            "email" -> base.lowercase(Locale.ROOT)
            "website" -> base.lowercase(Locale.ROOT)
                .removePrefix("https://")
                .removePrefix("http://")
                .trimEnd('/')
            in PHONE_FIELDS -> base.filter { it in '0'..'9' }
            "address" -> base.replace("〒", "").replace(POSTAL_REGEX, "$1$2")
            else -> base
        }
    }

    fun normFullName(last: String?, first: String?): String =
        norm("lastName", last) + norm("firstName", first)

    fun classify(db: String, ai: String): Category = when {
        db.isEmpty() && ai.isEmpty() -> Category.BOTH_EMPTY
        db.isEmpty() -> Category.EXTRA
        ai.isEmpty() -> Category.MISSING
        db == ai -> Category.MATCH
        else -> Category.DIFF
    }

    fun nameDiffKind(db: String, ai: String): NameDiffKind {
        if (db.length == ai.length) {
            val diffs = db.indices.count { db[it] != ai[it] }
            return if (diffs <= 1) NameDiffKind.ONE_CHAR else NameDiffKind.MULTI_CHAR_SAME_LEN
        }
        if (db.isNotEmpty() && ai.isNotEmpty() && (db.contains(ai) || ai.contains(db))) {
            return NameDiffKind.LEN_DIFF_CONTAINED
        }
        return NameDiffKind.LEN_DIFF_OTHER
    }

    fun fullNameKind(
        fullCat: Category,
        lastCat: Category,
        firstCat: Category,
        dbFull: String,
        aiFull: String,
    ): NameDiffKind? = when {
        fullCat == Category.DIFF -> nameDiffKind(dbFull, aiFull)
        fullCat == Category.MATCH && (lastCat in SPLIT_DIFF_CATS || firstCat in SPLIT_DIFF_CATS) ->
            NameDiffKind.SPLIT_ONLY
        else -> null
    }
}
