package com.tzangzen.meishiire

data class MeishiRelation(
    val id: Long = 0,
    val fromMeishiId: Long,
    val toMeishiId: Long,
    val relationType: String = "",
    val createdAt: String = ""
)

data class RelatedMeishiItem(
    val relationId: Long,
    val targetMeishi: Meishi,
    val relationType: String,
    val isSource: Boolean // true: 当前名片关联了对方; false: 对方关联了当前名片
)
