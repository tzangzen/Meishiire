package com.tzangzen.meishiire

data class MeetingMemo(
    val id: Long = 0,
    val meishiId: Long,
    val meetingDate: String = "",
    val location: String = "",
    val notes: String = "",
    val followUp: String = "",
    val createdAt: String = ""
)
