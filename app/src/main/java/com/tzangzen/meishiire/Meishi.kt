package com.tzangzen.meishiire

import java.io.Serializable

data class Meishi(
    val id: Long = 0,
    val lastName: String,
    val firstName: String,
    val lastNameKana: String = "",
    val firstNameKana: String = "",
    val company: String = "",
    val department: String = "",
    val title: String = "",
    val phoneMain: String = "",
    val phoneDirect: String = "",
    val phoneMobile: String = "",
    val fax: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val notes: String = "",
    val imagePath: String = "",
    val backImagePath: String = "",
    val createdAt: String = "",
    val tags: List<String> = emptyList(),
    val cardLang: String? = null
) : Serializable {
    val fullName: String
        get() = "$lastName $firstName".trim()

    val fullKana: String
        get() = "$lastNameKana $firstNameKana".trim()

    val formattedTitleInline: String
        get() = title.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" / ")

    val companyAndRole: String
        get() = listOf(department, formattedTitleInline).filter { it.isNotEmpty() }.joinToString(" / ")

    val displayPhone: String
        get() = when {
            phoneMobile.isNotEmpty() -> phoneMobile
            phoneDirect.isNotEmpty() -> phoneDirect
            phoneMain.isNotEmpty() -> phoneMain
            else -> ""
        }
}
