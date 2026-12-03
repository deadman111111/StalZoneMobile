package ru.stalzone.server.db

import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone
import org.jetbrains.exposed.sql.json.jsonb
import ru.stalzone.server.catalog.ItemStatDto

/*
 * Описание таблиц для Exposed. Сами таблицы создаёт миграция V1__init.sql,
 * здесь только соответствие колонок и типов Kotlin.
 */

/** Токены устройств (хранится только SHA-256 токена). */
object DeviceTokensTable : Table("device_tokens") {
    val id = long("id").autoIncrement()
    val installId = uuid("install_id")
    val tokenHash = char("token_hash", 64)
    val appVersion = varchar("app_version", 20)
    val createdAt = timestampWithTimeZone("created_at")
    val expiresAt = timestampWithTimeZone("expires_at")
    val lastSeenAt = timestampWithTimeZone("last_seen_at")
    override val primaryKey = PrimaryKey(id)
}

/** Журнал ошибок сервера. */
object ErrorLogTable : Table("error_log") {
    val id = long("id").autoIncrement()
    val requestId = varchar("request_id", 32)
    val deviceTokenId = long("device_token_id").nullable()
    val method = varchar("method", 8)
    val path = text("path")
    val status = short("status")
    val code = varchar("code", 40)
    val message = text("message")
    val durationMs = integer("duration_ms")
    val createdAt = timestampWithTimeZone("created_at")
    override val primaryKey = PrimaryKey(id)
}

/** Токены приложения EXBO в зашифрованном виде. */
object ExboTokensTable : Table("exbo_tokens") {
    val id = long("id").autoIncrement()
    val apiUrl = text("api_url")
    val accessTokenEnc = binary("access_token_enc")
    val isDemo = bool("is_demo")
    val obtainedAt = timestampWithTimeZone("obtained_at")
    val expiresAt = timestampWithTimeZone("expires_at")
    val revokedAt = timestampWithTimeZone("revoked_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

/** Когда последний раз загружен список кланов региона. */
object ClanSyncTable : Table("clan_sync") {
    val region = varchar("region", 8)
    val syncedAt = timestampWithTimeZone("synced_at")
    val clanCount = integer("clan_count")
    val status = varchar("status", 16)
    override val primaryKey = PrimaryKey(region)
}

/** Список кланов для поиска по названию. */
object ClansTable : Table("clans") {
    val id = uuid("id")
    val region = varchar("region", 8)
    val name = text("name")
    val nameLower = text("name_lower")
    val tag = varchar("tag", 16)
    val level = short("level")
    val memberCount = integer("member_count")
    val alliance = varchar("alliance", 32)
    override val primaryKey = PrimaryKey(id, region)
}

/** Версии справочника предметов. */
object CatalogVersionsTable : Table("catalog_versions") {
    val version = varchar("version", 32)
    val sourceCommit = char("source_commit", 40).nullable()
    val itemCount = integer("item_count")
    val sizeBytes = long("size_bytes")
    val sha256 = char("sha256", 64)
    val createdAt = timestampWithTimeZone("created_at")
    override val primaryKey = PrimaryKey(version)
}

/** Предметы справочника. */
object ItemsTable : Table("items") {
    val id = varchar("id", 10)
    val catalogVersion = varchar("catalog_version", 32)
    val name = text("name")
    val nameLower = text("name_lower")
    val category = varchar("category", 64)
    val rank = varchar("rank", 16).nullable()
    val slots = short("slots").nullable()
    val iconPath = text("icon_path")
    val stats = jsonb<List<ItemStatDto>>("stats", Json)
    override val primaryKey = PrimaryKey(id)
}

/** Каталог 3D-моделей оружия. */
object WeaponModelsTable : Table("weapon_models") {
    val id = long("id").autoIncrement()
    val itemId = varchar("item_id", 10)
    val title = varchar("title", 80)
    val filePath = text("file_path")
    val sizeBytes = long("size_bytes")
    val sha256 = char("sha256", 64)
    val author = varchar("author", 80).nullable()
    val license = varchar("license", 40)
    val sourceUrl = text("source_url").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
    override val primaryKey = PrimaryKey(id)
}
