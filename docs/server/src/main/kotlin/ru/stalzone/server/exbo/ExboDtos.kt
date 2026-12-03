package ru.stalzone.server.exbo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ GET /auth/exbo-token (схема ExboToken в openapi.yaml). */
@Serializable
data class ExboTokenDto(
    val accessToken: String,
    val tokenType: String = "Bearer",
    val expiresAt: String,
    val apiUrl: String,
    val demo: Boolean,
)

/** Ответ https://exbo.net/oauth/token. */
@Serializable
data class OAuthTokenResponse(
    @SerialName("token_type") val tokenType: String = "Bearer",
    @SerialName("expires_in") val expiresIn: Long,
    @SerialName("access_token") val accessToken: String,
)

/** Страница списка кланов из API EXBO (GET /{region}/clans). */
@Serializable
data class ExboClanListResponse(
    val totalClans: Int = 0,
    val data: List<ExboClan> = emptyList(),
)

/** Клан в ответе API EXBO. */
@Serializable
data class ExboClan(
    val id: String,
    val name: String,
    val tag: String = "",
    val level: Int = 0,
    val alliance: String = "",
    val memberCount: Int = 0,
)
