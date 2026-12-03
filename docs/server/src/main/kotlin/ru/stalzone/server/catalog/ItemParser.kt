package ru.stalzone.server.catalog

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Предмет, разобранный из файла базы EXBO. */
data class ParsedItem(
    val id: String,
    val name: String,
    val category: String,
    val rank: String?,
    val slots: Int?,
    val stats: List<ItemStatDto>,
)

/**
 * Разбирает файл предмета из открытой базы EXBO (github.com/EXBO-Studio/stalcraft-database).
 * Берёт название на русском, категорию, ранг и числовые характеристики.
 */
object ItemParser {
    private const val CONTAINER_SIZE_KEY = "backpack.info.size"
    private val json = Json { ignoreUnknownKeys = true }
    private val leadingNumber = Regex("^[+\\-−]?[\\d\\s\\u00A0.,]+")
    private val ranks = mapOf(
        "RANK_NEWBIE" to "NEWBIE",
        "RANK_STALKER" to "STALKER",
        "RANK_VETERAN" to "VETERAN",
        "RANK_MASTER" to "MASTER",
        "RANK_LEGEND" to "LEGEND",
    )

    /**
     * Разбирает JSON предмета.
     * @param text содержимое файла items/…/<id>.json
     * @param language язык названий (ru или en)
     * @return предмет или null, если в файле нет id или категории
     */
    fun parse(text: String, language: String = "ru"): ParsedItem? {
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        val id = root.string("id") ?: return null
        val category = root.string("category") ?: return null
        val stats = root["infoBlocks"].arrayOrEmpty()
            .flatMap { it.objectOrNull()?.get("elements").arrayOrEmpty() }
            .mapNotNull { it.objectOrNull()?.let { el -> numericStat(el, language) } }
            .distinctBy { it.key }
        // У контейнера число мест для артефактов записано в характеристике «…backpack.info.size» (формат «0/4»).
        val slots = stats.firstOrNull { it.key.endsWith(CONTAINER_SIZE_KEY) }?.value?.toInt()
            ?.takeIf { category.startsWith("containers") }
        return ParsedItem(
            id = id,
            name = translation(root["name"], language) ?: id,
            category = category,
            rank = ranks[root.string("color")],
            slots = slots,
            stats = stats,
        )
    }

    private fun numericStat(element: JsonObject, language: String): ItemStatDto? {
        if (element.string("type") != "numeric") return null
        val nameObj = element["name"]?.objectOrNull() ?: return null
        val value = element["value"]?.jsonPrimitive?.doubleOrNull ?: return null
        val key = nameObj.string("key") ?: return null
        val formatted = element["formatted"]?.objectOrNull()?.get("value")?.objectOrNull()?.string(language).orEmpty()
        return ItemStatDto(
            key = key,
            name = translation(nameObj, language) ?: key,
            value = value,
            unit = if (key.endsWith(CONTAINER_SIZE_KEY)) "" else formatted.replace(leadingNumber, "").trim(),
        )
    }

    private fun translation(element: JsonElement?, language: String): String? {
        val obj = element?.objectOrNull() ?: return null
        val lines = obj["lines"]?.objectOrNull()
        return lines?.string(language) ?: lines?.string("en") ?: obj.string("text")
    }

    private fun JsonObject.string(name: String): String? =
        (this[name] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonElement.objectOrNull(): JsonObject? = this as? JsonObject

    private fun JsonElement?.arrayOrEmpty(): List<JsonElement> = (this as? JsonArray)?.jsonArray ?: emptyList()
}
