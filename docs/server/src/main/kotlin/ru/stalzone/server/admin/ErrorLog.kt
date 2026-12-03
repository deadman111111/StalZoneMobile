package ru.stalzone.server.admin

import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.Op
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import ru.stalzone.server.db.ErrorLogTable
import ru.stalzone.server.db.dbQuery
import ru.stalzone.server.db.iso
import java.time.OffsetDateTime

/** Запись журнала ошибок (схема ErrorLogEntry). */
@Serializable
data class ErrorLogEntryDto(
    val id: Long,
    val requestId: String,
    val method: String,
    val path: String,
    val status: Int,
    val code: String,
    val message: String,
    val durationMs: Int,
    val createdAt: String,
)

/** Новая запись журнала. */
data class NewErrorLogEntry(
    val requestId: String,
    val deviceTokenId: Long?,
    val method: String,
    val path: String,
    val status: Int,
    val code: String,
    val message: String,
    val durationMs: Int,
    val createdAt: OffsetDateTime,
)

/** Фильтр журнала: период и код ошибки. */
data class ErrorLogFilter(val from: OffsetDateTime?, val to: OffsetDateTime?, val code: String?)

/** Журнал ошибок сервера (хранится 30 дней). */
interface ErrorLogRepository {
    /** Добавляет запись. */
    suspend fun add(entry: NewErrorLogEntry)

    /** Записи по фильтру, новые сверху. */
    suspend fun list(filter: ErrorLogFilter, offset: Long, limit: Int): Pair<List<ErrorLogEntryDto>, Long>

    /** Удаляет записи старше [before]; возвращает число удалённых. */
    suspend fun deleteOlderThan(before: OffsetDateTime): Int
}

/** Реализация [ErrorLogRepository] на PostgreSQL. */
class ExposedErrorLogRepository : ErrorLogRepository {
    override suspend fun add(entry: NewErrorLogEntry) {
        dbQuery {
            ErrorLogTable.insert {
                it[requestId] = entry.requestId.take(32)
                it[deviceTokenId] = entry.deviceTokenId
                it[method] = entry.method.take(8)
                it[path] = entry.path
                it[status] = entry.status.toShort()
                it[code] = entry.code
                it[message] = entry.message
                it[durationMs] = entry.durationMs
                it[createdAt] = entry.createdAt
            }
        }
    }

    override suspend fun list(filter: ErrorLogFilter, offset: Long, limit: Int): Pair<List<ErrorLogEntryDto>, Long> =
        dbQuery {
            var condition: Op<Boolean> = Op.TRUE
            filter.from?.let { condition = condition and (ErrorLogTable.createdAt greaterEq it) }
            filter.to?.let { condition = condition and (ErrorLogTable.createdAt less it) }
            filter.code?.let { condition = condition and (ErrorLogTable.code eq it) }
            val total = ErrorLogTable.selectAll().where { condition }.count()
            val items = ErrorLogTable.selectAll().where { condition }
                .orderBy(ErrorLogTable.id, SortOrder.DESC).limit(limit).offset(offset)
                .map {
                    ErrorLogEntryDto(
                        id = it[ErrorLogTable.id],
                        requestId = it[ErrorLogTable.requestId],
                        method = it[ErrorLogTable.method],
                        path = it[ErrorLogTable.path],
                        status = it[ErrorLogTable.status].toInt(),
                        code = it[ErrorLogTable.code],
                        message = it[ErrorLogTable.message],
                        durationMs = it[ErrorLogTable.durationMs],
                        createdAt = it[ErrorLogTable.createdAt].iso(),
                    )
                }
            items to total
        }

    override suspend fun deleteOlderThan(before: OffsetDateTime): Int = dbQuery {
        ErrorLogTable.deleteWhere { createdAt less before }
    }
}
