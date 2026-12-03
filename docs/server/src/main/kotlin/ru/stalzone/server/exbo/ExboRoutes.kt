package ru.stalzone.server.exbo

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** GET /auth/exbo-token – выдача токена API EXBO устройству. */
fun Route.exboTokenRoutes(tokenService: ExboTokenService) {
    get("/auth/exbo-token") { call.respond(tokenService.tokenForApp()) }
}
