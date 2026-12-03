package ru.stalzone.server.catalog

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondFile
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import ru.stalzone.server.common.Validators

/** GET /catalog/version и GET /catalog – справочник предметов (нужен токен). */
fun Route.catalogRoutes(catalogService: CatalogService) {
    get("/catalog/version") { call.respond(catalogService.version()) }
    get("/catalog") {
        val payload = catalogService.payload()
        val etag = "\"${payload.version}\""
        call.response.header(HttpHeaders.ETag, etag)
        call.response.header(HttpHeaders.CacheControl, "no-cache")
        val ifNoneMatch = call.request.headers[HttpHeaders.IfNoneMatch]
        if (ifNoneMatch != null && ifNoneMatch.split(',').any { it.trim().removePrefix("W/") == etag }) {
            call.respond(HttpStatusCode.NotModified)
        } else {
            call.respondBytes(payload.json, ContentType.Application.Json)
        }
    }
}

/** GET /catalog/icons/{itemId}.png – картинка предмета (без токена). */
fun Route.catalogIconRoutes(catalogService: CatalogService) {
    get("/catalog/icons/{file}") {
        val file = call.parameters["file"].orEmpty()
        val itemId = Validators.itemId(file.removeSuffix(".png").takeIf { file.endsWith(".png") })
        call.response.header(HttpHeaders.CacheControl, "public, max-age=86400")
        call.respondFile(catalogService.iconFile(itemId).toFile())
    }
}
