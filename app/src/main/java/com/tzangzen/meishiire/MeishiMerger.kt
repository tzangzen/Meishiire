package com.tzangzen.meishiire

import android.content.Context
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object MeishiMerger {

    fun merge(context: Context, existing: Meishi, incoming: Meishi): Meishi {
        val replacedNotes = mutableListOf<String>()

        fun pick(fieldName: String, oldVal: String, newVal: String): String {
            val cleanOld = oldVal.trim()
            val cleanNew = newVal.trim()
            return when {
                cleanNew.isEmpty() -> cleanOld
                cleanOld.isEmpty() -> cleanNew
                cleanOld == cleanNew -> cleanOld
                else -> {
                    replacedNotes.add("$fieldName: $cleanOld")
                    cleanNew
                }
            }
        }

        val mergedLastName = pick("姓", existing.lastName, incoming.lastName)
        val mergedFirstName = pick("名", existing.firstName, incoming.firstName)
        val mergedLastNameKana = pick("姓カナ", existing.lastNameKana, incoming.lastNameKana)
        val mergedFirstNameKana = pick("名カナ", existing.firstNameKana, incoming.firstNameKana)
        val mergedCompany = pick("会社名", existing.company, incoming.company)
        val mergedDepartment = pick("部署", existing.department, incoming.department)
        val mergedTitle = pick("役職", existing.title, incoming.title)
        val mergedPhoneMain = pick("代表電話", existing.phoneMain, incoming.phoneMain)
        val mergedPhoneDirect = pick("直通電話", existing.phoneDirect, incoming.phoneDirect)
        val mergedPhoneMobile = pick("携帯電話", existing.phoneMobile, incoming.phoneMobile)
        val mergedFax = pick("FAX", existing.fax, incoming.fax)
        val mergedEmail = pick("Email", existing.email, incoming.email)
        val mergedWebsite = pick("Web", existing.website, incoming.website)
        val mergedAddress = pick("住所", existing.address, incoming.address)

        // 图片资源保护：如果新名片附带了照片，使用新照片；若无新照片，沿用既有名片的正反面原图
        val mergedFrontImg = incoming.imagePath.ifBlank { existing.imagePath }
        val mergedBackImg = incoming.backImagePath.ifBlank { existing.backImagePath }

        // 历史备注整合
        val noteParts = mutableListOf<String>()
        if (existing.notes.isNotBlank()) {
            noteParts.add(existing.notes.trim())
        }
        if (incoming.notes.isNotBlank() && incoming.notes.trim() != existing.notes.trim()) {
            noteParts.add(incoming.notes.trim())
        }
        if (replacedNotes.isNotEmpty()) {
            val dateStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
            val historyTag = context.getString(
                R.string.merge_history_tag,
                dateStr,
                replacedNotes.joinToString(", ")
            )
            noteParts.add(historyTag)
        }

        return Meishi(
            id = existing.id,
            lastName = mergedLastName,
            firstName = mergedFirstName,
            lastNameKana = mergedLastNameKana,
            firstNameKana = mergedFirstNameKana,
            company = mergedCompany,
            department = mergedDepartment,
            title = mergedTitle,
            phoneMain = mergedPhoneMain,
            phoneDirect = mergedPhoneDirect,
            phoneMobile = mergedPhoneMobile,
            fax = mergedFax,
            email = mergedEmail,
            website = mergedWebsite,
            address = mergedAddress,
            notes = noteParts.distinct().joinToString("\n\n"),
            imagePath = mergedFrontImg,
            backImagePath = mergedBackImg,
            createdAt = existing.createdAt // 保留原有初次录入时间
        )
    }
}
