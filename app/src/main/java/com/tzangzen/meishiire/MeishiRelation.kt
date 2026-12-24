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
    val isSource: Boolean // true: current card links to target; false: target links to current card
)
