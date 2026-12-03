package ru.stalzone.server.auth

import ru.stalzone.server.db.iso
import ru.stalzone.server.error.validationError
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID

/**
 * Выдача и проверка токенов.
 * Токен устройства хранится в базе только в виде хеша SHA-256,
 * токен администратора сравнивается за постоянное время.
 */
class AuthService(
    private val repository: DeviceTokenRepository,
    private val adminToken: String,
    private val clock: Clock = Clock.systemUTC(),
    private val random: SecureRandom = SecureRandom(),
) {
    /**
     * Выдаёт новый токен устройству.
     * @param registration идентификатор установки и версия приложения
     * @return токен и срок его действия
     * @throws ru.stalzone.server.error.ApiException VALIDATION_ERROR при неверных данных
     */
    suspend fun registerDevice(registration: DeviceRegistrationDto): DeviceTokenDto {
        val installId = runCatching { UUID.fromString(registration.installId) }.getOrNull()
            ?: throw validationError("installId", "format", "installId должен быть UUID")
        if (registration.appVersion.isBlank() || registration.appVersion.length > 20) {
            throw validationError("appVersion", "length", "appVersion – от 1 до 20 символов")
        }
        if (registration.platform != "android") {
            throw validationError("platform", "enum", "Поддерживается только platform = android")
        }
        val token = TOKEN_PREFIX + randomToken()
        val expiresAt = now().plus(TOKEN_TTL)
        repository.upsert(installId, sha256(token), registration.appVersion, expiresAt)
        return DeviceTokenDto(token = token, expiresAt = expiresAt.iso())
    }

    /**
     * Проверяет токен из заголовка Authorization.
     * @return владелец токена или null, если токен неверный или истёк
     */
    suspend fun authenticate(token: String): ApiPrincipal? {
        if (constantTimeEquals(token, adminToken)) return ApiPrincipal(Role.ADMIN, null)
        if (!token.startsWith(TOKEN_PREFIX)) return null
        val record = repository.findByHash(sha256(token)) ?: return null
        val now = now()
        if (record.expiresAt.isBefore(now)) return null
        if (Duration.between(record.lastSeenAt, now) > TOUCH_INTERVAL) repository.touch(record.id, now)
        return ApiPrincipal(Role.DEVICE, record.id)
    }

    private fun now(): OffsetDateTime = OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC)

    private fun randomToken(): String {
        val bytes = ByteArray(24).also(random::nextBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    companion object {
        const val TOKEN_PREFIX = "dvc_"
        val TOKEN_TTL: Duration = Duration.ofDays(30)
        private val TOUCH_INTERVAL: Duration = Duration.ofMinutes(5)

        /** Хеш SHA-256 строки в шестнадцатеричном виде. */
        fun sha256(value: String): String =
            MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
                .joinToString("") { "%02x".format(it) }

        /** Сравнение строк, время которого не зависит от того, где они различаются. */
        fun constantTimeEquals(a: String, b: String): Boolean =
            MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
    }
}
