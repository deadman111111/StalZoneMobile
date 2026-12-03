package ru.stalzone.server.error

import io.ktor.http.HttpStatusCode

/**
 * Коды ошибок сервера. Совпадают со схемой ErrorCode в openapi.yaml
 * и с таблицей кодов в docs/08-backend.docx.
 */
enum class ErrorCode(val status: HttpStatusCode, val defaultMessage: String) {
    VALIDATION_ERROR(HttpStatusCode.BadRequest, "Неверные данные в запросе"),
    UNAUTHORIZED(HttpStatusCode.Unauthorized, "Нужен действующий токен. Получите новый через /auth/device"),
    FORBIDDEN(HttpStatusCode.Forbidden, "Это действие доступно только администратору"),
    ITEM_NOT_FOUND(HttpStatusCode.NotFound, "Предмет не найден в справочнике"),
    MODEL_NOT_FOUND(HttpStatusCode.NotFound, "3D-модель не найдена"),
    ROUTE_NOT_FOUND(HttpStatusCode.NotFound, "Такого адреса нет"),
    MODEL_ALREADY_EXISTS(HttpStatusCode.Conflict, "Для этого предмета модель уже загружена"),
    PAYLOAD_TOO_LARGE(HttpStatusCode.PayloadTooLarge, "Файл модели должен быть не больше 20 МБ"),
    RATE_LIMITED(HttpStatusCode.TooManyRequests, "Слишком много запросов"),
    INTERNAL_ERROR(HttpStatusCode.InternalServerError, "Сервис временно недоступен"),
    UPSTREAM_UNAVAILABLE(HttpStatusCode.ServiceUnavailable, "Сервис временно недоступен"),
}

/**
 * Ошибка, которую сервер возвращает клиенту в едином формате [ru.stalzone.server.error.ErrorResponse].
 * @property code код ошибки
 * @property details какие поля запроса неверны (для VALIDATION_ERROR)
 * @property retryAfterSeconds через сколько секунд можно повторить запрос
 */
class ApiException(
    val code: ErrorCode,
    message: String = code.defaultMessage,
    val details: List<FieldProblem> = emptyList(),
    val retryAfterSeconds: Long? = null,
) : RuntimeException(message)

/** Быстрое создание ошибки проверки входных данных. */
fun validationError(field: String, problem: String, message: String): ApiException =
    ApiException(ErrorCode.VALIDATION_ERROR, message, listOf(FieldProblem(field, problem)))
