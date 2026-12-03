package ru.stalzone.server

import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.install
import io.ktor.server.auth.authenticate
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.plugins.swagger.swaggerUI
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.http.ContentType
import ru.stalzone.server.admin.adminRoutes
import ru.stalzone.server.auth.deviceAuthRoutes
import ru.stalzone.server.catalog.catalogIconRoutes
import ru.stalzone.server.catalog.catalogRoutes
import ru.stalzone.server.clans.clanRoutes
import ru.stalzone.server.config.AppConfig
import ru.stalzone.server.db.DatabaseFactory
import ru.stalzone.server.exbo.exboTokenRoutes
import ru.stalzone.server.health.HealthDto
import ru.stalzone.server.models.modelRoutes
import ru.stalzone.server.plugins.AUTH_TOKEN
import ru.stalzone.server.plugins.DEVICE_LIMIT
import ru.stalzone.server.plugins.EXBO_TOKEN_LIMIT
import ru.stalzone.server.plugins.configureErrors
import ru.stalzone.server.plugins.configureHttp
import ru.stalzone.server.plugins.configureRateLimits
import ru.stalzone.server.plugins.configureSecurity
import ru.stalzone.server.plugins.errorJournalPlugin
import java.time.Instant

/** Точка входа: читает настройки, подключает базу и запускает сервер. */
fun main() {
    val config = AppConfig.fromEnv()
    val dataSource = DatabaseFactory.init(config.db)
    val deps = Dependencies.production(config)
    embeddedServer(Netty, port = config.port, host = "0.0.0.0") {
        module(deps)
        if (config.backgroundJobsEnabled) BackgroundJobs(deps, this).start()
        monitor.subscribe(ApplicationStopped) { dataSource.close() }
    }.start(wait = true)
}

/**
 * Настраивает сервер: плагины, правила доступа и маршруты /api/v1.
 * @param deps сервисы (рабочие или тестовые)
 */
fun Application.module(deps: Dependencies) {
    configureHttp()
    configureErrors()
    configureSecurity(deps.authService)
    configureRateLimits(deps.config.limits)
    install(errorJournalPlugin(deps.errorLog, deps.clock))

    routing {
        swaggerUI(path = "docs", swaggerFile = "openapi/documentation.yaml")
        get("/") { call.respondText("StalZone Companion API. Документация: /docs", ContentType.Text.Plain) }

        route("/api/v1") {
            get("/health") {
                val catalogVersion = runCatching { deps.catalogService.version().version }.getOrNull()
                val upstream = if (runCatching { deps.exboTokenService.hasValidToken() }.getOrDefault(false)) "UP" else "DOWN"
                call.respond(
                    HealthDto(
                        status = if (catalogVersion != null && upstream == "UP") "UP" else "DEGRADED",
                        version = deps.config.appVersion,
                        upstream = upstream,
                        catalogVersion = catalogVersion,
                        time = Instant.now(deps.clock).toString(),
                    ),
                )
            }
            deviceAuthRoutes(deps.authService)
            catalogIconRoutes(deps.catalogService)

            authenticate(AUTH_TOKEN) {
                rateLimit(DEVICE_LIMIT) {
                    rateLimit(EXBO_TOKEN_LIMIT) { exboTokenRoutes(deps.exboTokenService) }
                    clanRoutes(deps.clanService)
                    catalogRoutes(deps.catalogService)
                    modelRoutes(deps.modelService, deps.config.storage.maxModelBytes)
                    adminRoutes(deps.errorLog)
                }
            }
        }
    }
}
