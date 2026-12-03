package ru.stalzone.server.clans

import org.jetbrains.exposed.sql.Op
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.like
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.batchInsert
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.lowerCase
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.upsert
import ru.stalzone.server.db.ClanSyncTable
import ru.stalzone.server.db.ClansTable
import ru.stalzone.server.db.dbQuery
import ru.stalzone.server.exbo.ExboClan
import java.time.OffsetDateTime
import java.util.UUID

/** Сведения о последней загрузке кланов региона. */
data class ClanSyncInfo(val region: String, val syncedAt: OffsetDateTime, val clanCount: Int, val status: String)

/** Хранилище списка кланов для поиска. */
interface ClanRepository {
    /** Заменяет список кланов региона новым и запоминает время загрузки. */
    suspend fun replaceRegion(region: String, clans: List<ExboClan>, syncedAt: OffsetDateTime)

    /** Когда последний раз загружен список кланов региона (null – ещё ни разу). */
    suspend fun syncInfo(region: String): ClanSyncInfo?

    /**
     * Ищет кланы по части названия или тега без учёта регистра.
     * @return найденные кланы страницы и общее число найденных
     */
    suspend fun search(region: String, query: String, offset: Long, limit: Int): Pair<List<ClanShortDto>, Long>
}

/** Реализация [ClanRepository] на PostgreSQL (поиск ускоряет индекс pg_trgm). */
class ExposedClanRepository : ClanRepository {
    override suspend fun replaceRegion(region: String, clans: List<ExboClan>, syncedAt: OffsetDateTime) {
        dbQuery {
            ClanSyncTable.upsert {
                it[ClanSyncTable.region] = region
                it[ClanSyncTable.syncedAt] = syncedAt
                it[clanCount] = clans.size
                it[status] = "OK"
            }
            ClansTable.deleteWhere { ClansTable.region eq region }
            ClansTable.batchInsert(clans.distinctBy { it.id }, shouldReturnGeneratedValues = false) { clan ->
                this[ClansTable.id] = UUID.fromString(clan.id)
                this[ClansTable.region] = region
                this[ClansTable.name] = clan.name
                this[ClansTable.nameLower] = clan.name.lowercase()
                this[ClansTable.tag] = clan.tag.take(16)
                this[ClansTable.level] = clan.level.toShort()
                this[ClansTable.memberCount] = clan.memberCount
                this[ClansTable.alliance] = clan.alliance.take(32)
            }
        }
    }

    override suspend fun syncInfo(region: String): ClanSyncInfo? = dbQuery {
        ClanSyncTable.selectAll().where { ClanSyncTable.region eq region }.singleOrNull()?.let {
            ClanSyncInfo(region, it[ClanSyncTable.syncedAt], it[ClanSyncTable.clanCount], it[ClanSyncTable.status])
        }
    }

    override suspend fun search(
        region: String,
        query: String,
        offset: Long,
        limit: Int,
    ): Pair<List<ClanShortDto>, Long> = dbQuery {
        val pattern = "%" + escapeLike(query.lowercase()) + "%"
        val condition: Op<Boolean> = (ClansTable.region eq region) and
            ((ClansTable.nameLower like pattern) or (ClansTable.tag.lowerCase() like pattern))
        val total = ClansTable.selectAll().where { condition }.count()
        val items = ClansTable.selectAll().where { condition }
            .orderBy(ClansTable.level to SortOrder.DESC, ClansTable.nameLower to SortOrder.ASC)
            .limit(limit).offset(offset)
            .map {
                ClanShortDto(
                    id = it[ClansTable.id].toString(),
                    name = it[ClansTable.name],
                    tag = it[ClansTable.tag],
                    level = it[ClansTable.level].toInt(),
                    memberCount = it[ClansTable.memberCount],
                    alliance = it[ClansTable.alliance],
                )
            }
        items to total
    }

    private fun escapeLike(value: String): String =
        value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}
