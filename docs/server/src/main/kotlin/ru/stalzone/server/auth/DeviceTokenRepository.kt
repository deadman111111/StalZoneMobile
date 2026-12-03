package ru.stalzone.server.auth

import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.upsert
import ru.stalzone.server.db.DeviceTokensTable
import ru.stalzone.server.db.dbQuery
import java.time.OffsetDateTime
import java.util.UUID

/** Запись о токене устройства. */
data class DeviceTokenRecord(
    val id: Long,
    val installId: UUID,
    val expiresAt: OffsetDateTime,
    val lastSeenAt: OffsetDateTime,
)

/** Хранилище токенов устройств. */
interface DeviceTokenRepository {
    /**
     * Создаёт токен для установки или заменяет старый.
     * @return номер записи
     */
    suspend fun upsert(installId: UUID, tokenHash: String, appVersion: String, expiresAt: OffsetDateTime): Long

    /** Ищет токен по его хешу SHA-256. */
    suspend fun findByHash(tokenHash: String): DeviceTokenRecord?

    /** Запоминает время последнего обращения устройства. */
    suspend fun touch(id: Long, at: OffsetDateTime)

    /**
     * Удаляет токены, срок которых истёк раньше [before].
     * @return сколько записей удалено
     */
    suspend fun deleteExpired(before: OffsetDateTime): Int
}

/** Реализация [DeviceTokenRepository] на PostgreSQL. */
class ExposedDeviceTokenRepository : DeviceTokenRepository {
    override suspend fun upsert(
        installId: UUID,
        tokenHash: String,
        appVersion: String,
        expiresAt: OffsetDateTime,
    ): Long = dbQuery {
        val now = OffsetDateTime.now()
        DeviceTokensTable.upsert(DeviceTokensTable.installId) {
            it[DeviceTokensTable.installId] = installId
            it[DeviceTokensTable.tokenHash] = tokenHash
            it[DeviceTokensTable.appVersion] = appVersion
            it[DeviceTokensTable.createdAt] = now
            it[DeviceTokensTable.expiresAt] = expiresAt
            it[DeviceTokensTable.lastSeenAt] = now
        }
        DeviceTokensTable.selectAll().where { DeviceTokensTable.installId eq installId }
            .single()[DeviceTokensTable.id]
    }

    override suspend fun findByHash(tokenHash: String): DeviceTokenRecord? = dbQuery {
        DeviceTokensTable.selectAll().where { DeviceTokensTable.tokenHash eq tokenHash }
            .singleOrNull()?.let {
                DeviceTokenRecord(
                    id = it[DeviceTokensTable.id],
                    installId = it[DeviceTokensTable.installId],
                    expiresAt = it[DeviceTokensTable.expiresAt],
                    lastSeenAt = it[DeviceTokensTable.lastSeenAt],
                )
            }
    }

    override suspend fun touch(id: Long, at: OffsetDateTime) {
        dbQuery { DeviceTokensTable.update({ DeviceTokensTable.id eq id }) { it[lastSeenAt] = at } }
    }

    override suspend fun deleteExpired(before: OffsetDateTime): Int = dbQuery {
        DeviceTokensTable.deleteWhere { expiresAt less before }
    }
}
