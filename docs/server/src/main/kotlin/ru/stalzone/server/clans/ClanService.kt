package ru.stalzone.server.clans

import org.slf4j.LoggerFactory
import ru.stalzone.server.common.Page
import ru.stalzone.server.common.PageRequest
import ru.stalzone.server.db.iso
import ru.stalzone.server.error.ApiException
import ru.stalzone.server.error.ErrorCode
import ru.stalzone.server.error.validationError
import ru.stalzone.server.exbo.ExboClan
import ru.stalzone.server.exbo.ExboClient
import ru.stalzone.server.exbo.ExboTokenService
import java.time.Clock
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Поиск кланов по названию. В API EXBO его нет, поэтому сервер
 * раз в час загружает список всех кланов региона и ищет в нём сам.
 */
class ClanService(
    private val repository: ClanRepository,
    private val exboClient: ExboClient,
    private val tokenService: ExboTokenService,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val log = LoggerFactory.getLogger(ClanService::class.java)

    /**
     * Ищет кланы региона.
     * @param query часть названия или тега, 2–32 символа
     * @throws ApiException VALIDATION_ERROR при неверном запросе; UPSTREAM_UNAVAILABLE, если список ещё не загружен
     */
    suspend fun search(region: String, query: String?, page: PageRequest): ClanPageResponse {
        val text = query?.trim().orEmpty()
        if (text.length !in 2..32) {
            throw validationError("query", "length", "Введите от 2 до 32 символов названия клана")
        }
        val sync = repository.syncInfo(region)
            ?: throw ApiException(
                ErrorCode.UPSTREAM_UNAVAILABLE,
                "Список кланов ещё загружается, попробуйте через минуту",
                retryAfterSeconds = 60,
            )
        val (items, total) = repository.search(region, text, page.offset, page.size)
        val age = Duration.between(sync.syncedAt, now()).seconds
        return ClanPageResponse(
            data = Page(items, page.page, page.size, total),
            meta = MetaDto(
                fetchedAt = sync.syncedAt.iso(),
                fromCache = true,
                maxAgeSeconds = (SYNC_INTERVAL.seconds - age).coerceAtLeast(0),
            ),
        )
    }

    /**
     * Загружает у EXBO полный список кланов региона и сохраняет его.
     * @return сколько кланов загружено
     */
    suspend fun syncRegion(region: String): Int {
        val token = tokenService.currentToken()
        val clans = mutableListOf<ExboClan>()
        var offset = 0
        while (true) {
            val page = exboClient.clansPage(token.apiUrl, token.accessToken, region, offset, PAGE_LIMIT)
            clans += page.data
            offset += page.data.size
            if (page.data.isEmpty() || offset >= page.totalClans || offset >= MAX_CLANS) break
        }
        repository.replaceRegion(region, clans, now())
        log.info("Кланы {}: загружено {}", region, clans.size)
        return clans.size
    }

    private fun now(): OffsetDateTime = OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC)

    companion object {
        /** Как часто обновляется список кланов. */
        val SYNC_INTERVAL: Duration = Duration.ofHours(1)
        private const val PAGE_LIMIT = 100
        private const val MAX_CLANS = 100_000
    }
}
