package ru.stalzone.server.exbo

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.slf4j.LoggerFactory
import ru.stalzone.server.config.ExboConfig
import ru.stalzone.server.db.iso
import ru.stalzone.server.error.ApiException
import ru.stalzone.server.error.ErrorCode
import java.time.Clock
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** Действующий токен EXBO в открытом виде. */
data class ExboToken(val accessToken: String, val apiUrl: String, val isDemo: Boolean, val expiresAt: OffsetDateTime)

/**
 * Получает, хранит и обновляет токен приложения EXBO.
 * Секрет приложения не покидает сервер; приложению выдаётся только токен.
 */
class ExboTokenService(
    private val config: ExboConfig,
    private val repository: ExboTokenRepository,
    private val client: ExboClient,
    private val cipher: TokenCipher,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val log = LoggerFactory.getLogger(ExboTokenService::class.java)
    private val mutex = Mutex()

    /**
     * Возвращает действующий токен; при необходимости получает новый.
     * @throws ApiException UPSTREAM_UNAVAILABLE, если токена нет и получить его не удалось
     */
    suspend fun currentToken(): ExboToken = mutex.withLock {
        val stored = repository.findActive()?.let { decode(it) }
        if (stored != null && isUsable(stored)) return@withLock stored
        try {
            obtainNew()
        } catch (e: UpstreamException) {
            log.warn("Не удалось получить токен EXBO: {}", e.message)
            // Старый токен ещё действует – отдаём его, обновим в следующий раз.
            if (stored != null && stored.expiresAt.isAfter(now())) return@withLock stored
            throw ApiException(ErrorCode.UPSTREAM_UNAVAILABLE, retryAfterSeconds = 60)
        }
    }

    /** Ответ для GET /auth/exbo-token. */
    suspend fun tokenForApp(): ExboTokenDto = currentToken().let {
        ExboTokenDto(accessToken = it.accessToken, expiresAt = it.expiresAt.iso(), apiUrl = it.apiUrl, demo = it.isDemo)
    }

    /** true – у сервера есть действующий токен (для /health). */
    suspend fun hasValidToken(): Boolean =
        repository.findActive()?.let { decode(it) }?.let { it.expiresAt.isAfter(now()) } ?: false

    private fun isUsable(token: ExboToken): Boolean {
        // Ключи поменялись (демо → рабочий доступ) – нужен новый токен.
        if (token.isDemo != config.isDemo) return false
        if (token.isDemo) return token.expiresAt.isAfter(now())
        return Duration.between(now(), token.expiresAt) > config.refreshBefore
    }

    private suspend fun obtainNew(): ExboToken {
        val token = if (config.isDemo) {
            if (config.demoToken.isBlank()) throw UpstreamException("Не заданы ни ключи EXBO, ни EXBO_DEMO_TOKEN")
            ExboToken(config.demoToken, config.demoApiUrl, isDemo = true, expiresAt = now().plusDays(DEMO_TTL_DAYS))
        } else {
            val response = client.requestAppToken()
            ExboToken(
                accessToken = response.accessToken,
                apiUrl = config.apiUrl,
                isDemo = false,
                expiresAt = now().plusSeconds(response.expiresIn),
            )
        }
        repository.save(token.apiUrl, cipher.encrypt(token.accessToken), token.isDemo, token.expiresAt)
        log.info("Получен новый токен EXBO (демо: {}), действует до {}", token.isDemo, token.expiresAt)
        return token
    }

    private fun decode(stored: StoredExboToken): ExboToken? = runCatching {
        ExboToken(cipher.decrypt(stored.encryptedToken), stored.apiUrl, stored.isDemo, stored.expiresAt)
    }.onFailure { log.warn("Не удалось расшифровать токен EXBO – сменился TOKEN_ENCRYPTION_KEY?") }.getOrNull()

    private fun now(): OffsetDateTime = OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC)

    private companion object {
        const val DEMO_TTL_DAYS = 30L
    }
}
