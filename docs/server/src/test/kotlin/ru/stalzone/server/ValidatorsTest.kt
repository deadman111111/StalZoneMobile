package ru.stalzone.server

import ru.stalzone.server.common.PageRequest
import ru.stalzone.server.common.Validators
import ru.stalzone.server.error.ApiException
import ru.stalzone.server.error.ErrorCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Юнит-тесты общих проверок входных данных. */
class ValidatorsTest {

    @Test
    fun `region принимает известные коды в любом регистре`() {
        assertEquals("RU", Validators.region("ru"))
        assertEquals("EU", Validators.region("EU"))
        assertEquals("SEA", Validators.region("sea"))
    }

    @Test
    fun `region отклоняет неизвестный или пустой код`() {
        listOf("XX", "", null).forEach { value ->
            val error = assertFailsWith<ApiException> { Validators.region(value) }
            assertEquals(ErrorCode.VALIDATION_ERROR, error.code)
            assertEquals("region", error.details.single().field)
        }
    }

    @Test
    fun `itemId принимает 3-10 строчных латинских букв и цифр`() {
        assertEquals("abc123", Validators.itemId("abc123"))
        assertEquals("knife7", Validators.itemId("knife7"))
    }

    @Test
    fun `itemId отклоняет заглавные буквы, короткие и длинные значения`() {
        listOf("AB", "ab", "ABC123", "abcdefghijkl", "предмет1", null).forEach { value ->
            val error = assertFailsWith<ApiException> { Validators.itemId(value) }
            assertEquals(ErrorCode.VALIDATION_ERROR, error.code)
        }
    }

    @Test
    fun `PageRequest читает значения по умолчанию`() {
        val page = PageRequest.from(io.ktor.http.Parameters.Empty)
        assertEquals(0, page.page)
        assertEquals(PageRequest.DEFAULT_SIZE, page.size)
    }

    @Test
    fun `PageRequest отклоняет отрицательную страницу и нулевой размер`() {
        assertFailsWith<ApiException> {
            PageRequest.from(io.ktor.http.Parameters.build { append("page", "-1") })
        }
        assertFailsWith<ApiException> {
            PageRequest.from(io.ktor.http.Parameters.build { append("size", "0") })
        }
        assertFailsWith<ApiException> {
            PageRequest.from(io.ktor.http.Parameters.build { append("size", "101") })
        }
    }
}
