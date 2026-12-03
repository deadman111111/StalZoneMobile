package ru.stalzone.server.common

import ru.stalzone.server.config.AppConfig
import ru.stalzone.server.error.validationError

/** Проверки входных данных, общие для нескольких эндпоинтов. */
object Validators {
    private val ITEM_ID = Regex("^[a-z0-9]{3,10}$")

    /**
     * Проверяет код региона.
     * @return код в верхнем регистре
     * @throws ru.stalzone.server.error.ApiException VALIDATION_ERROR, если региона нет в списке
     */
    fun region(value: String?): String {
        val region = value?.uppercase()
        if (region == null || region !in AppConfig.KNOWN_REGIONS) {
            throw validationError(
                "region", "enum",
                "Регион должен быть одним из: ${AppConfig.KNOWN_REGIONS.joinToString(", ")}",
            )
        }
        return region
    }

    /**
     * Проверяет идентификатор предмета из базы EXBO (3–10 строчных латинских букв и цифр).
     * @throws ru.stalzone.server.error.ApiException VALIDATION_ERROR при неверном формате
     */
    fun itemId(value: String?, field: String = "itemId"): String {
        if (value == null || !ITEM_ID.matches(value)) {
            throw validationError(field, "pattern", "Идентификатор предмета – 3–10 строчных латинских букв и цифр")
        }
        return value
    }
}
