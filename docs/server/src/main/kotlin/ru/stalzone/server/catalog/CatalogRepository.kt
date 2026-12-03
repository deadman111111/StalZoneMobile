package ru.stalzone.server.catalog

import org.jetbrains.exposed.sql.JoinType
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.notInList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.notInSubQuery
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.batchUpsert
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import ru.stalzone.server.db.CatalogVersionsTable
import ru.stalzone.server.db.ItemsTable
import ru.stalzone.server.db.WeaponModelsTable
import ru.stalzone.server.db.dbQuery
import java.time.OffsetDateTime

/** Версия справочника из базы. */
data class CatalogVersionInfo(
    val version: String,
    val itemCount: Int,
    val sizeBytes: Long,
    val sha256: String,
    val createdAt: OffsetDateTime,
)

/** Предмет из базы вместе с отметкой, есть ли у него 3D-модель. */
data class StoredItem(val item: ParsedItem, val iconPath: String, val hasModel: Boolean)

/** Хранилище справочника предметов. */
interface CatalogRepository {
    /** Последняя загруженная версия или null. */
    suspend fun latestVersion(): CatalogVersionInfo?

    /**
     * Сохраняет новую версию: добавляет и обновляет предметы, удаляет исчезнувшие
     * (кроме тех, для которых загружена 3D-модель).
     * @param iconPaths id предмета → путь к картинке на диске
     */
    suspend fun saveVersion(
        version: String,
        sha256: String,
        sizeBytes: Long,
        items: List<ParsedItem>,
        iconPaths: Map<String, String>,
        createdAt: OffsetDateTime,
    )

    /** Все предметы справочника. */
    suspend fun allItems(): List<StoredItem>

    /** Путь к картинке предмета или null, если предмета нет. */
    suspend fun iconPath(itemId: String): String?

    /** true – предмет есть в справочнике. */
    suspend fun exists(itemId: String): Boolean
}

/** Реализация [CatalogRepository] на PostgreSQL. */
class ExposedCatalogRepository : CatalogRepository {
    override suspend fun latestVersion(): CatalogVersionInfo? = dbQuery {
        CatalogVersionsTable.selectAll().orderBy(CatalogVersionsTable.createdAt, SortOrder.DESC).limit(1)
            .singleOrNull()?.let {
                CatalogVersionInfo(
                    version = it[CatalogVersionsTable.version],
                    itemCount = it[CatalogVersionsTable.itemCount],
                    sizeBytes = it[CatalogVersionsTable.sizeBytes],
                    sha256 = it[CatalogVersionsTable.sha256],
                    createdAt = it[CatalogVersionsTable.createdAt],
                )
            }
    }

    override suspend fun saveVersion(
        version: String,
        sha256: String,
        sizeBytes: Long,
        items: List<ParsedItem>,
        iconPaths: Map<String, String>,
        createdAt: OffsetDateTime,
    ) {
        dbQuery {
            CatalogVersionsTable.insert {
                it[CatalogVersionsTable.version] = version
                it[itemCount] = items.size
                it[CatalogVersionsTable.sizeBytes] = sizeBytes
                it[CatalogVersionsTable.sha256] = sha256
                it[CatalogVersionsTable.createdAt] = createdAt
            }
            ItemsTable.batchUpsert(items, ItemsTable.id, shouldReturnGeneratedValues = false) { item ->
                this[ItemsTable.id] = item.id
                this[ItemsTable.catalogVersion] = version
                this[ItemsTable.name] = item.name
                this[ItemsTable.nameLower] = item.name.lowercase()
                this[ItemsTable.category] = item.category.take(64)
                this[ItemsTable.rank] = item.rank
                this[ItemsTable.slots] = item.slots?.toShort()
                this[ItemsTable.iconPath] = iconPaths[item.id].orEmpty()
                this[ItemsTable.stats] = item.stats
            }
            val keep = items.map { it.id }
            ItemsTable.deleteWhere {
                (ItemsTable.id notInList keep) and
                    (ItemsTable.id notInSubQuery WeaponModelsTable.select(WeaponModelsTable.itemId))
            }
            // Храним 5 последних версий, на которые не ссылаются предметы.
            val old = CatalogVersionsTable.select(CatalogVersionsTable.version)
                .orderBy(CatalogVersionsTable.createdAt, SortOrder.DESC).drop(KEEP_VERSIONS)
                .map { it[CatalogVersionsTable.version] }
            old.forEach { v ->
                val used = ItemsTable.selectAll().where { ItemsTable.catalogVersion eq v }.limit(1).any()
                if (!used) CatalogVersionsTable.deleteWhere { CatalogVersionsTable.version eq v }
            }
        }
    }

    override suspend fun allItems(): List<StoredItem> = dbQuery {
        ItemsTable.join(WeaponModelsTable, JoinType.LEFT, ItemsTable.id, WeaponModelsTable.itemId)
            .select(ItemsTable.columns + WeaponModelsTable.id)
            .orderBy(ItemsTable.id)
            .map {
                StoredItem(
                    item = ParsedItem(
                        id = it[ItemsTable.id],
                        name = it[ItemsTable.name],
                        category = it[ItemsTable.category],
                        rank = it[ItemsTable.rank],
                        slots = it[ItemsTable.slots]?.toInt(),
                        stats = it[ItemsTable.stats],
                    ),
                    iconPath = it[ItemsTable.iconPath],
                    hasModel = it.getOrNull(WeaponModelsTable.id) != null,
                )
            }
    }

    override suspend fun iconPath(itemId: String): String? = dbQuery {
        ItemsTable.select(ItemsTable.iconPath).where { ItemsTable.id eq itemId }.singleOrNull()?.get(ItemsTable.iconPath)
    }

    override suspend fun exists(itemId: String): Boolean = dbQuery {
        ItemsTable.select(ItemsTable.id).where { ItemsTable.id eq itemId }.limit(1).any()
    }

    private companion object {
        const val KEEP_VERSIONS = 5
    }
}
