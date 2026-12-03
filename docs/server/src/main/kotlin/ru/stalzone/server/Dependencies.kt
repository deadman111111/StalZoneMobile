package ru.stalzone.server

import io.ktor.client.HttpClient
import ru.stalzone.server.admin.ErrorLogRepository
import ru.stalzone.server.admin.ExposedErrorLogRepository
import ru.stalzone.server.auth.AuthService
import ru.stalzone.server.auth.DeviceTokenRepository
import ru.stalzone.server.auth.ExposedDeviceTokenRepository
import ru.stalzone.server.catalog.CatalogArchiveReader
import ru.stalzone.server.catalog.CatalogService
import ru.stalzone.server.catalog.ExposedCatalogRepository
import ru.stalzone.server.catalog.HttpCatalogSource
import ru.stalzone.server.clans.ClanService
import ru.stalzone.server.clans.ExposedClanRepository
import ru.stalzone.server.config.AppConfig
import ru.stalzone.server.exbo.ExboTokenService
import ru.stalzone.server.exbo.ExposedExboTokenRepository
import ru.stalzone.server.exbo.KtorExboClient
import ru.stalzone.server.exbo.TokenCipher
import ru.stalzone.server.models.ExposedModelRepository
import ru.stalzone.server.models.ModelService
import java.nio.file.Paths
import java.time.Clock

/**
 * Все сервисы сервера, собранные вместе (ручное внедрение зависимостей).
 * В тестах вместо реализаций на PostgreSQL подставляются фейковые.
 */
class Dependencies(
    val config: AppConfig,
    val clock: Clock,
    val authService: AuthService,
    val deviceTokens: DeviceTokenRepository,
    val exboTokenService: ExboTokenService,
    val clanService: ClanService,
    val catalogService: CatalogService,
    val modelService: ModelService,
    val errorLog: ErrorLogRepository,
) {
    companion object {
        /** Собирает рабочие реализации на PostgreSQL, EXBO и GitHub. */
        fun production(config: AppConfig, clock: Clock = Clock.systemUTC()): Dependencies {
            val http: HttpClient = KtorExboClient.defaultHttpClient()
            val deviceTokens = ExposedDeviceTokenRepository()
            val exboClient = KtorExboClient(config.exbo, http)
            val tokenService = ExboTokenService(
                config.exbo, ExposedExboTokenRepository(), exboClient, TokenCipher(config.exbo.tokenEncryptionKey), clock,
            )
            val catalog = CatalogService(
                repository = ExposedCatalogRepository(),
                source = HttpCatalogSource(config.catalog.archiveUrl, http),
                reader = CatalogArchiveReader(config.catalog.realm),
                iconsDir = Paths.get(config.storage.iconsDir),
                clock = clock,
            )
            return Dependencies(
                config = config,
                clock = clock,
                authService = AuthService(deviceTokens, config.adminToken, clock),
                deviceTokens = deviceTokens,
                exboTokenService = tokenService,
                clanService = ClanService(ExposedClanRepository(), exboClient, tokenService, clock),
                catalogService = catalog,
                modelService = ModelService(
                    ExposedModelRepository(), catalog, Paths.get(config.storage.modelsDir), config.storage.maxModelBytes, clock,
                ),
                errorLog = ExposedErrorLogRepository(),
            )
        }
    }
}
