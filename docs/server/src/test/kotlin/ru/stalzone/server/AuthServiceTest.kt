package ru.stalzone.server

import kotlinx.coroutines.runBlocking
import ru.stalzone.server.auth.ApiPrincipal
import ru.stalzone.server.auth.AuthService
import ru.stalzone.server.auth.DeviceRegistrationDto
import ru.stalzone.server.auth.Role
import ru.stalzone.server.error.ApiException
import ru.stalzone.server.error.ErrorCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Юнит-тесты сервиса токенов: валидация регистрации и проверка токенов. */
class AuthServiceTest {

    private val registration = DeviceRegistrationDto(
        installId = "11111111-2222-3333-4444-555555555555",
        appVersion = "1.0.0",
    )

    @Test
    fun `registerDevice возвращает токен с префиксом dvc и сроком 30 дней`() = runBlocking {
        val deps = TestDependencies()
        val dto = deps.authService.registerDevice(registration)

        assertTrue(dto.token.startsWith("dvc_"), "Токен должен начинаться с dvc_")
        assertTrue(dto.expiresAt.startsWith("2027-01-06"), "Срок жизни токена — 30 дней от 2026-12-07")
        assertTrue(deps.deviceTokens.byHash.isNotEmpty(), "Хеш токена сохранён в хранилище")
    }

    @Test
    fun `registerDevice отклоняет installId, который не UUID`() = runBlocking {
        val deps = TestDependencies()
        val error = assertFailsWith<ApiException> {
            deps.authService.registerDevice(registration.copy(installId = "not-a-uuid"))
        }
        assertEquals(ErrorCode.VALIDATION_ERROR, error.code)
        assertEquals("installId", error.details.single().field)
    }

    @Test
    fun `registerDevice отклоняет пустую версию приложения`() = runBlocking {
        val deps = TestDependencies()
        val error = assertFailsWith<ApiException> {
            deps.authService.registerDevice(registration.copy(appVersion = ""))
        }
        assertEquals(ErrorCode.VALIDATION_ERROR, error.code)
        assertEquals("appVersion", error.details.single().field)
    }

    @Test
    fun `registerDevice отклоняет платформу, отличную от android`() = runBlocking {
        val deps = TestDependencies()
        val error = assertFailsWith<ApiException> {
            deps.authService.registerDevice(registration.copy(platform = "ios"))
        }
        assertEquals(ErrorCode.VALIDATION_ERROR, error.code)
        assertEquals("platform", error.details.single().field)
    }

    @Test
    fun `authenticate возвращает роль DEVICE для действующего токена`() = runBlocking {
        val deps = TestDependencies()
        val token = deps.authService.registerDevice(registration).token

        val principal: ApiPrincipal? = deps.authService.authenticate(token)
        assertEquals(Role.DEVICE, principal?.role)
    }

    @Test
    fun `authenticate возвращает роль ADMIN для токена администратора`() = runBlocking {
        val deps = TestDependencies()
        val principal = deps.authService.authenticate(deps.config.adminToken)
        assertEquals(Role.ADMIN, principal?.role)
    }

    @Test
    fun `authenticate отклоняет неизвестный и истёкший токен`() = runBlocking {
        val deps = TestDependencies()
        val token = deps.authService.registerDevice(registration).token
        val record = deps.deviceTokens.byHash.getValue(AuthService.sha256(token))
        deps.deviceTokens.byHash[AuthService.sha256(token)] = record.copy(expiresAt = fixedNow().minusDays(1))

        assertNull(deps.authService.authenticate(token), "Истёкший токен не должен проходить")
        assertNull(deps.authService.authenticate("dvc_xxxxxxxxxxxxxxxx"), "Неизвестный токен не должен проходить")
        assertNull(deps.authService.authenticate(""), "Пустой токен не должен проходить")
    }

    @Test
    fun `в базе хранится хеш токена, а не сам токен`() = runBlocking {
        val deps = TestDependencies()
        val token = deps.authService.registerDevice(registration).token

        assertTrue(deps.deviceTokens.byHash.keys.none { it == token }, "Открытый токен в хранилище не хранится")
        assertEquals(AuthService.sha256(token), deps.deviceTokens.byHash.keys.single())
    }

    @Test
    fun `constantTimeEquals сравнивает строки независимо от позиции различия`() {
        val a = "dvc_aaaaaaaaaaaaaaaaaaaaaaaa"
        assertTrue(AuthService.constantTimeEquals(a, a))
        assertNotEquals(true, AuthService.constantTimeEquals(a, "dvc_baaaaaaaaaaaaaaaaaaaaaaaaa"))
    }
}
