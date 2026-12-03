package ru.stalzone.server.catalog

import kotlinx.serialization.Serializable

/** Одна характеристика предмета (схема ItemStat). */
@Serializable
data class ItemStatDto(val key: String, val name: String, val value: Double, val unit: String = "")

/** Предмет справочника (схема CatalogItem). */
@Serializable
data class CatalogItemDto(
    val id: String,
    val name: String,
    val category: String,
    val rank: String? = null,
    val iconUrl: String,
    val slots: Int? = null,
    val hasModel: Boolean,
    val stats: List<ItemStatDto>,
)

/** Справочник целиком (схема Catalog). */
@Serializable
data class CatalogDto(val version: String, val items: List<CatalogItemDto>)

/** Версия справочника (схема CatalogVersion). */
@Serializable
data class CatalogVersionDto(val version: String, val itemCount: Int, val sizeBytes: Long, val updatedAt: String)
