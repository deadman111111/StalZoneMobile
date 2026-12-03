package ru.stalzone.server.plugins

import io.ktor.http.ContentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.autohead.AutoHeadResponse
import io.ktor.server.plugins.callid.CallId
import io.ktor.server.plugins.callid.callIdMdc
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.compression.Compression
import io.ktor.server.plugins.compression.gzip
import io.ktor.server.plugins.compression.matchContentType
import io.ktor.server.plugins.compression.minimumSize
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.forwardedheaders.XForwardedHeaders
import io.ktor.server.plugins.partialcontent.PartialContent
import kotlinx.serialization.json.Json
import java.security.SecureRandom

private val random = SecureRandom()
private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"

/** Общий формат JSON сервера. */
val ServerJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}

/**
 * Подключает JSON, идентификатор запроса (X-Request-Id), журнал запросов,
 * сжатие gzip, докачку файлов и адрес клиента за туннелем Cloudflare.
 */
fun Application.configureHttp() {
    install(XForwardedHeaders)
    install(CallId) {
        retrieveFromHeader("X-Request-Id")
        generate { "req_" + (1..10).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("") }
        verify { it.length in 4..32 }
        replyToHeader("X-Request-Id")
    }
    install(CallLogging) { callIdMdc("requestId") }
    install(ContentNegotiation) { json(ServerJson) }
    install(Compression) {
        gzip {
            minimumSize(1024)
            matchContentType(ContentType.Application.Json)
        }
    }
    install(PartialContent)
    install(AutoHeadResponse)
}
