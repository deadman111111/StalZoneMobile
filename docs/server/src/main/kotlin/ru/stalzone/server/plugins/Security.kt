package ru.stalzone.server.plugins

import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.AuthenticationContext
import io.ktor.server.auth.AuthenticationFailedCause
import io.ktor.server.auth.AuthenticationProvider
import io.ktor.server.auth.principal
import io.ktor.server.request.authorization
import ru.stalzone.server.auth.ApiPrincipal
import ru.stalzone.server.auth.AuthService
import ru.stalzone.server.auth.Role
import ru.stalzone.server.error.ApiException
import ru.stalzone.server.error.ErrorCode

/** Имя схемы авторизации для маршрутов, где нужен токен. */
const val AUTH_TOKEN = "token"

/**
 * Проверяет заголовок Authorization: Bearer <токен> через [AuthService].
 * При неверном токене отвечает ошибкой UNAUTHORIZED в едином формате.
 */
class TokenAuthProvider(private val authService: AuthService) :
    AuthenticationProvider(object : Config(AUTH_TOKEN) {}) {

    override suspend fun onAuthenticate(context: AuthenticationContext) {
        val header = context.call.request.authorization()
        val token = header?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }?.substring(7)?.trim()
        val principal = token?.takeIf { it.isNotEmpty() }?.let { authService.authenticate(it) }
        if (principal != null) {
            context.principal(principal)
            return
        }
        val cause = if (token == null) AuthenticationFailedCause.NoCredentials else AuthenticationFailedCause.InvalidCredentials
        context.challenge(AUTH_TOKEN, cause) { challenge, call ->
            call.respondError(ApiException(ErrorCode.UNAUTHORIZED))
            challenge.complete()
        }
    }
}

/** Подключает проверку токенов. */
fun Application.configureSecurity(authService: AuthService) {
    install(Authentication) { register(TokenAuthProvider(authService)) }
}

/**
 * Правило доступа: действие разрешено только администратору.
 * @throws ApiException FORBIDDEN для токена устройства
 */
fun ApplicationCall.requireAdmin() {
    if (principal<ApiPrincipal>()?.role != Role.ADMIN) throw ApiException(ErrorCode.FORBIDDEN)
}
