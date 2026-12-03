package ru.stalzone.server

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import ru.stalzone.server.clans.ClanService
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/**
 * Фоновые задачи сервера:
 * токен EXBO – раз в сутки, справочник предметов – раз в сутки,
 * список кланов – раз в час, очистка журнала и старых токенов – раз в сутки.
 */
class BackgroundJobs(private val deps: Dependencies, private val scope: CoroutineScope) {
    private val log = LoggerFactory.getLogger(BackgroundJobs::class.java)

    /** Запускает все задачи. Ошибка одной задачи не останавливает остальные. */
    fun start() {
        every("токен EXBO", 1.days, initialDelay = 1.seconds) { deps.exboTokenService.currentToken() }
        every("справочник предметов", 1.days, initialDelay = 5.seconds) { deps.catalogService.sync() }
        every("кланы", ClanService.SYNC_INTERVAL.toKotlin(), initialDelay = 15.seconds) {
            deps.config.regions.forEach { region ->
                runCatching { deps.clanService.syncRegion(region) }
                    .onFailure { log.warn("Кланы {}: не удалось загрузить – {}", region, it.message) }
            }
        }
        every("очистка", 1.days, initialDelay = 1.hours) {
            val now = OffsetDateTime.now(deps.clock).withOffsetSameInstant(ZoneOffset.UTC)
            val errors = deps.errorLog.deleteOlderThan(now.minusDays(30))
            val tokens = deps.deviceTokens.deleteExpired(now.minusDays(30))
            log.info("Очистка: удалено записей журнала {}, токенов {}", errors, tokens)
        }
    }

    private fun every(name: String, period: Duration, initialDelay: Duration, block: suspend () -> Unit) {
        scope.launch {
            delay(initialDelay)
            while (true) {
                runCatching { block() }.onFailure { log.warn("Задача «{}» завершилась ошибкой: {}", name, it.message) }
                delay(period)
            }
        }
    }

    private fun java.time.Duration.toKotlin(): Duration = seconds.seconds
}
