package ru.stalzone.server.exbo

import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import ru.stalzone.server.db.ExboTokensTable
import ru.stalzone.server.db.dbQuery
import java.time.OffsetDateTime

/** Сохранённый токен EXBO (ещё зашифрованный). */
data class StoredExboToken(
    val id: Long,
    val apiUrl: String,
    val encryptedToken: ByteArray,
    val isDemo: Boolean,
    val obtainedAt: OffsetDateTime,
    val expiresAt: OffsetDateTime,
)

/** Хранилище токенов приложения EXBO. */
interface ExboTokenRepository {
    /** Последний неотозванный токен или null. */
    suspend fun findActive(): StoredExboToken?

    /** Сохраняет новый токен и отзывает все прежние. */
    suspend fun save(apiUrl: String, encryptedToken: ByteArray, isDemo: Boolean, expiresAt: OffsetDateTime)
}

/** Реализация [ExboTokenRepository] на PostgreSQL. */
class ExposedExboTokenRepository : ExboTokenRepository {
    override suspend fun findActive(): StoredExboToken? = dbQuery {
        ExboTokensTable.selectAll().where { ExboTokensTable.revokedAt.isNull() }
            .orderBy(ExboTokensTable.id, SortOrder.DESC).limit(1).singleOrNull()?.let {
                StoredExboToken(
                    id = it[ExboTokensTable.id],
                    apiUrl = it[ExboTokensTable.apiUrl],
                    encryptedToken = it[ExboTokensTable.accessTokenEnc],
                    isDemo = it[ExboTokensTable.isDemo],
                    obtainedAt = it[ExboTokensTable.obtainedAt],
                    expiresAt = it[ExboTokensTable.expiresAt],
                )
            }
    }

    override suspend fun save(apiUrl: String, encryptedToken: ByteArray, isDemo: Boolean, expiresAt: OffsetDateTime) {
        dbQuery {
            val now = OffsetDateTime.now()
            ExboTokensTable.update({ ExboTokensTable.revokedAt.isNull() }) {
                it[revokedAt] = now
            }
            ExboTokensTable.insert {
                it[ExboTokensTable.apiUrl] = apiUrl
                it[accessTokenEnc] = encryptedToken
                it[ExboTokensTable.isDemo] = isDemo
                it[obtainedAt] = now
                it[ExboTokensTable.expiresAt] = expiresAt
            }
        }
    }
}
