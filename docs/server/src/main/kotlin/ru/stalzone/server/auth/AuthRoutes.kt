package ru.stalzone.server.auth

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post

/** POST /auth/device – выдача токена устройства (без авторизации). */
fun Route.deviceAuthRoutes(authService: AuthService) {
    post("/auth/device") {
        val body = call.receive<DeviceRegistrationDto>()
        call.respond(HttpStatusCode.Created, authService.registerDevice(body))
    }
}
