package ru.stalzone.server.admin

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import ru.stalzone.server.common.Page
import ru.stalzone.server.common.PageRequest
import ru.stalzone.server.error.ErrorCode
import ru.stalzone.server.error.validationError
import ru.stalzone.server.plugins.requireAdmin
import java.time.OffsetDateTime

/** GET /admin/errors – журнал ошибок (только администратор). */
fun Route.adminRoutes(errorLog: ErrorLogRepository) {
    get("/admin/errors") {
        call.requireAdmin()
        val params = call.request.queryParameters
        val page = PageRequest.from(params)
        val filter = ErrorLogFilter(
            from = params["from"]?.let { parseTime("from", it) },
            to = params["to"]?.let { parseTime("to", it) },
            code = params["code"]?.also { code ->
                if (ErrorCode.entries.none { it.name == code }) throw validationError("code", "enum", "Неизвестный код ошибки $code")
            },
        )
        val (items, total) = errorLog.list(filter, page.offset, page.size)
        call.respond(Page(items, page.page, page.size, total))
    }
}

private fun parseTime(field: String, value: String): OffsetDateTime =
    runCatching { OffsetDateTime.parse(value) }.getOrNull()
        ?: throw validationError(field, "format", "$field – дата и время в формате ISO 8601, например 2026-11-11T10:00:00Z")
