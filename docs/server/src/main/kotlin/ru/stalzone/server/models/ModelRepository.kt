package ru.stalzone.server.models

import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import ru.stalzone.server.db.WeaponModelsTable
import ru.stalzone.server.db.dbQuery
import java.time.OffsetDateTime

/** Запись каталога 3D-моделей. */
data class ModelRecord(
    val id: Long,
    val itemId: String,
    val title: String,
    val filePath: String,
    val sizeBytes: Long,
    val sha256: String,
    val author: String?,
    val license: String,
    val sourceUrl: String?,
    val updatedAt: OffsetDateTime,
)

/** Данные для новой модели. */
data class NewModel(
    val itemId: String,
    val title: String,
    val filePath: String,
    val sizeBytes: Long,
    val sha256: String,
    val author: String?,
    val license: String,
    val sourceUrl: String?,
)

/** Хранилище каталога 3D-моделей (CRUD). */
interface ModelRepository {
    /** Список моделей; [itemId] – только для этого предмета. */
    suspend fun list(itemId: String?, offset: Long, limit: Int): Pair<List<ModelRecord>, Long>

    /** Модель по номеру или null. */
    suspend fun find(id: Long): ModelRecord?

    /** Модель предмета или null. */
    suspend fun findByItem(itemId: String): ModelRecord?

    /** Создаёт модель и возвращает её. */
    suspend fun create(model: NewModel, at: OffsetDateTime): ModelRecord

    /** Меняет сведения о модели; null-поля не меняются. */
    suspend fun updateInfo(id: Long, update: ModelUpdateDto, at: OffsetDateTime): ModelRecord?

    /** Записывает сведения о новом файле модели. */
    suspend fun updateFile(id: Long, filePath: String, sizeBytes: Long, sha256: String, at: OffsetDateTime): ModelRecord?

    /** Удаляет модель; true – запись была. */
    suspend fun delete(id: Long): Boolean
}

/** Реализация [ModelRepository] на PostgreSQL. */
class ExposedModelRepository : ModelRepository {
    override suspend fun list(itemId: String?, offset: Long, limit: Int): Pair<List<ModelRecord>, Long> = dbQuery {
        val query = WeaponModelsTable.selectAll()
        if (itemId != null) query.where { WeaponModelsTable.itemId eq itemId }
        val total = query.copy().count()
        query.orderBy(WeaponModelsTable.id, SortOrder.ASC).limit(limit).offset(offset).map(::toRecord) to total
    }

    override suspend fun find(id: Long): ModelRecord? = dbQuery {
        WeaponModelsTable.selectAll().where { WeaponModelsTable.id eq id }.singleOrNull()?.let(::toRecord)
    }

    override suspend fun findByItem(itemId: String): ModelRecord? = dbQuery {
        WeaponModelsTable.selectAll().where { WeaponModelsTable.itemId eq itemId }.singleOrNull()?.let(::toRecord)
    }

    override suspend fun create(model: NewModel, at: OffsetDateTime): ModelRecord = dbQuery {
        val id = WeaponModelsTable.insert {
            it[itemId] = model.itemId
            it[title] = model.title
            it[filePath] = model.filePath
            it[sizeBytes] = model.sizeBytes
            it[sha256] = model.sha256
            it[author] = model.author
            it[license] = model.license
            it[sourceUrl] = model.sourceUrl
            it[createdAt] = at
            it[updatedAt] = at
        }[WeaponModelsTable.id]
        WeaponModelsTable.selectAll().where { WeaponModelsTable.id eq id }.single().let(::toRecord)
    }

    override suspend fun updateInfo(id: Long, update: ModelUpdateDto, at: OffsetDateTime): ModelRecord? = dbQuery {
        val changed = WeaponModelsTable.update({ WeaponModelsTable.id eq id }) {
            update.title?.let { v -> it[title] = v }
            update.author?.let { v -> it[author] = v }
            update.license?.let { v -> it[license] = v }
            update.sourceUrl?.let { v -> it[sourceUrl] = v }
            it[updatedAt] = at
        }
        if (changed == 0) null else WeaponModelsTable.selectAll().where { WeaponModelsTable.id eq id }.single().let(::toRecord)
    }

    override suspend fun updateFile(
        id: Long,
        filePath: String,
        sizeBytes: Long,
        sha256: String,
        at: OffsetDateTime,
    ): ModelRecord? = dbQuery {
        val changed = WeaponModelsTable.update({ WeaponModelsTable.id eq id }) {
            it[WeaponModelsTable.filePath] = filePath
            it[WeaponModelsTable.sizeBytes] = sizeBytes
            it[WeaponModelsTable.sha256] = sha256
            it[updatedAt] = at
        }
        if (changed == 0) null else WeaponModelsTable.selectAll().where { WeaponModelsTable.id eq id }.single().let(::toRecord)
    }

    override suspend fun delete(id: Long): Boolean = dbQuery {
        WeaponModelsTable.deleteWhere { WeaponModelsTable.id eq id } > 0
    }

    private fun toRecord(row: ResultRow) = ModelRecord(
        id = row[WeaponModelsTable.id],
        itemId = row[WeaponModelsTable.itemId],
        title = row[WeaponModelsTable.title],
        filePath = row[WeaponModelsTable.filePath],
        sizeBytes = row[WeaponModelsTable.sizeBytes],
        sha256 = row[WeaponModelsTable.sha256],
        author = row[WeaponModelsTable.author],
        license = row[WeaponModelsTable.license],
        sourceUrl = row[WeaponModelsTable.sourceUrl],
        updatedAt = row[WeaponModelsTable.updatedAt],
    )
}
