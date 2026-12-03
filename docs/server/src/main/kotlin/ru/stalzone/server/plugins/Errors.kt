package ru.stalzone.server.plugins

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.hooks.ResponseSent
import io.ktor.server.application.install
import io.ktor.server.auth.principal
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.ContentTransformationException
import io.ktor.server.plugins.callid.callId
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.util.AttributeKey
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import org.slf4j.LoggerFactory
import ru.stalzone.server.admin.ErrorLogRepository
import ru.stalzone.server.admin.NewErrorLogEntry
import ru.stalzone.server.auth.ApiPrincipal
import ru.stalzone.server.error.ApiException
import ru.stalzone.server.error.ErrorCode
import ru.stalzone.server.error.ErrorResponse
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** Что за ошибка была отправлена клиенту – для журнала ошибок. */
private data class SentError(val code: ErrorCode, val message: String)

private val SentErrorKey = AttributeKey<SentError>("SentError")
private val StartedAtKey = AttributeKey<Instant>("StartedAt")
private val log = LoggerFactory.getLogger("ru.stalzone.server.Errors")

/**
 * Отправляет ошибку в едином формате (схема Error).
 * @param error ошибка с кодом и понятным текстом
 */
suspend fun ApplicationCall.respondError(error: ApiException) {
    error.retryAfterSeconds?.let { if (response.headers["Retry-After"] == null) response.header("Retry-After", it.toString()) }
    attributes.put(SentErrorKey, SentError(error.code, error.message.orEmpty()))
    respond(
        error.code.status,
        ErrorResponse(
            code = error.code.name,
            message = error.message ?: error.code.defaultMessage,
            status = error.code.status.value,
            details = error.details.takeIf { it.isNotEmpty() },
            retryAfterSeconds = error.retryAfterSeconds,
            requestId = callId ?: "-",
            timestamp = Instant.now().toString(),
        ),
    )
}

/** Превращает любые исключения и «пустые» ответы 404/429 в ошибки единого формата. */
fun Application.configureErrors() {
    install(StatusPages) {
        exception<ApiException> { call, e -> call.respondError(e) }
        exception<BadRequestException> { call, e ->
            val tooLarge = generateSequence<Throwable>(e) { it.cause }.any { it.isSizeLimit() }
            call.respondError(
                if (tooLarge) ApiException(ErrorCode.PAYLOAD_TOO_LARGE)
                else ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса не удалось прочитать: проверьте формат JSON"),
            )
        }
        exception<ContentTransformationException> { call, _ ->
            call.respondError(ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса должно быть в формате JSON"))
        }
        exception<SerializationException> { call, _ ->
            call.respondError(ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса не соответствует формату"))
        }
        exception<java.io.IOException> { call, e ->
            if (e.isSizeLimit()) {
                call.respondError(ApiException(ErrorCode.PAYLOAD_TOO_LARGE))
            } else {
                log.error("Ошибка ввода-вывода {} {}", call.request.httpMethod.value, call.request.path(), e)
                call.respondError(ApiException(ErrorCode.INTERNAL_ERROR))
            }
        }
        exception<Throwable> { call, e ->
            log.error("Необработанная ошибка {} {}", call.request.httpMethod.value, call.request.path(), e)
            call.respondError(ApiException(ErrorCode.INTERNAL_ERROR))
        }
        status(HttpStatusCode.NotFound) { call, _ ->
            if (!call.attributes.contains(SentErrorKey)) call.respondError(ApiException(ErrorCode.ROUTE_NOT_FOUND))
        }
        status(HttpStatusCode.TooManyRequests) { call, _ ->
            if (!call.attributes.contains(SentErrorKey)) {
                val retry = call.response.headers["Retry-After"]?.toLongOrNull() ?: 60
                call.respondError(
                    ApiException(ErrorCode.RATE_LIMITED, "Слишком много запросов, повторите через $retry с", retryAfterSeconds = retry),
                )
            }
        }
    }
}

/** Ktor сообщает о превышении размера тела запроса исключением с текстом «Limit of N bytes exceeded». */
private fun Throwable.isSizeLimit(): Boolean = message?.startsWith("Limit of") == true

/**
 * Записывает каждую ошибку (ответы 4xx и 5xx) в журнал error_log: дата, запрос, код, длительность.
 */
fun errorJournalPlugin(repository: ErrorLogRepository, clock: Clock) =
    createApplicationPlugin("ErrorJournal") {
        onCall { call -> call.attributes.put(StartedAtKey, clock.instant()) }
        on(ResponseSent) { call ->
            val error = call.attributes.getOrNull(SentErrorKey) ?: return@on
            val started = call.attributes.getOrNull(StartedAtKey) ?: clock.instant()
            val entry = NewErrorLogEntry(
                requestId = call.callId ?: "-",
                deviceTokenId = call.principal<ApiPrincipal>()?.deviceTokenId,
                method = call.request.httpMethod.value,
                path = call.request.path(),
                status = error.code.status.value,
                code = error.code.name,
                message = error.message,
                durationMs = (clock.millis() - started.toEpochMilli()).toInt(),
                createdAt = OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC),
            )
            call.application.launch {
                runCatching { repository.add(entry) }.onFailure { log.warn("Не удалось записать ошибку в журнал", it) }
            }
        }
    }
