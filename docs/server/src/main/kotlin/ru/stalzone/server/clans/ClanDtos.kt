package ru.stalzone.server.clans

import kotlinx.serialization.Serializable
import ru.stalzone.server.common.Page

/** Клан в результатах поиска (схема ClanShort). */
@Serializable
data class ClanShortDto(
    val id: String,
    val name: String,
    val tag: String,
    val level: Int,
    val memberCount: Int,
    val alliance: String,
)

/** Свежесть списка кланов (схема Meta). */
@Serializable
data class MetaDto(val fetchedAt: String, val fromCache: Boolean, val maxAgeSeconds: Long)

/** Ответ поиска кланов (схема ClanPageResponse). */
@Serializable
data class ClanPageResponse(val data: Page<ClanShortDto>, val meta: MetaDto)
