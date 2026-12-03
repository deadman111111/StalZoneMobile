package ru.stalzone.server.common

import io.ktor.http.Parameters
import kotlinx.serialization.Serializable
import ru.stalzone.server.error.validationError

/** Параметры страницы списка: номер с 0 и размер от 1 до 100. */
data class PageRequest(val page: Int, val size: Int) {
    /** Сколько записей пропустить. */
    val offset: Long get() = page.toLong() * size

    companion object {
        const val DEFAULT_SIZE = 20
        const val MAX_SIZE = 100

        /**
         * Читает page и size из параметров запроса.
         * @throws ru.stalzone.server.error.ApiException VALIDATION_ERROR, если значения вне допустимых границ
         */
        fun from(params: Parameters): PageRequest {
            val page = params["page"]?.let {
                it.toIntOrNull()?.takeIf { p -> p >= 0 }
                    ?: throw validationError("page", "min", "Номер страницы – целое число от 0")
            } ?: 0
            val size = params["size"]?.let {
                it.toIntOrNull()?.takeIf { s -> s in 1..MAX_SIZE }
                    ?: throw validationError("size", "range", "Размер страницы – целое число от 1 до $MAX_SIZE")
            } ?: DEFAULT_SIZE
            return PageRequest(page, size)
        }
    }
}

/** Страница списка (схемы *Page в openapi.yaml). */
@Serializable
data class Page<T>(val items: List<T>, val page: Int, val size: Int, val total: Long)
