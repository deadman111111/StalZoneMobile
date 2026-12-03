package ru.stalzone.server.exbo

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import ru.stalzone.server.config.ExboConfig

/** Ошибка при обращении к EXBO или GitHub. */
class UpstreamException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/** Запросы сервера к EXBO: получение токена приложения и загрузка списка кланов. */
interface ExboClient {
    /**
     * Получает токен приложения по client_id и client_secret (OAuth 2.0, client credentials).
     * @throws UpstreamException если EXBO не выдал токен
     */
    suspend fun requestAppToken(): OAuthTokenResponse

    /**
     * Загружает одну страницу списка кланов региона.
     * @param apiUrl адрес API (рабочий или демо)
     * @param token токен приложения
     * @throws UpstreamException при ошибке API
     */
    suspend fun clansPage(apiUrl: String, token: String, region: String, offset: Int, limit: Int): ExboClanListResponse
}

/** Реализация [ExboClient] на Ktor Client. */
class KtorExboClient(
    private val config: ExboConfig,
    private val http: HttpClient = defaultHttpClient(),
) : ExboClient {

    override suspend fun requestAppToken(): OAuthTokenResponse {
        val response = call("OAuth") {
            http.submitForm(
                url = config.oauthUrl,
                formParameters = parameters {
                    append("client_id", config.clientId)
                    append("client_secret", config.clientSecret)
                    append("grant_type", "client_credentials")
                    append("scope", "")
                },
            )
        }
        return response.body()
    }

    override suspend fun clansPage(
        apiUrl: String,
        token: String,
        region: String,
        offset: Int,
        limit: Int,
    ): ExboClanListResponse {
        val response = call("кланы $region") {
            http.get("$apiUrl/$region/clans") {
                bearerAuth(token)
                parameter("offset", offset)
                parameter("limit", limit)
            }
        }
        return response.body()
    }

    private suspend fun call(what: String, block: suspend () -> HttpResponse): HttpResponse {
        val response = try {
            block()
        } catch (e: Exception) {
            throw UpstreamException("EXBO не ответил ($what): ${e.message ?: e::class.simpleName}", e)
        }
        if (!response.status.isSuccess()) throw UpstreamException("EXBO ответил ${response.status} ($what)")
        return response
    }

    companion object {
        /** HTTP-клиент с разбором JSON и таймаутами. */
        fun defaultHttpClient(): HttpClient = HttpClient(io.ktor.client.engine.cio.CIO) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            install(HttpTimeout) {
                connectTimeoutMillis = 30_000
                requestTimeoutMillis = 300_000
            }
        }
    }
}
