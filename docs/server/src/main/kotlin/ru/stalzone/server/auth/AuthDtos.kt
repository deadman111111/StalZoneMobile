package ru.stalzone.server.auth

import kotlinx.serialization.Serializable

/** Тело запроса POST /auth/device. */
@Serializable
data class DeviceRegistrationDto(
    val installId: String,
    val appVersion: String,
    val platform: String = "android",
)

/** Ответ POST /auth/device. */
@Serializable
data class DeviceTokenDto(val token: String, val expiresAt: String)
