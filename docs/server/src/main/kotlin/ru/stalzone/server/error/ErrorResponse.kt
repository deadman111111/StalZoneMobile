package ru.stalzone.server.error

import kotlinx.serialization.Serializable

/** Тело ответа с ошибкой (схема Error в openapi.yaml). */
@Serializable
data class ErrorResponse(
    val code: String,
    val message: String,
    val status: Int,
    val details: List<FieldProblem>? = null,
    val retryAfterSeconds: Long? = null,
    val requestId: String,
    val timestamp: String,
)

/** Неверное поле запроса: имя поля и что с ним не так. */
@Serializable
data class FieldProblem(val field: String, val problem: String)
