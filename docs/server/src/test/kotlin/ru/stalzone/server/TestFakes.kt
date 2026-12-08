package ru.stalzone.server

import kotlinx.coroutines.runBlocking
import ru.stalzone.server.admin.ErrorLogEntryDto
import ru.stalzone.server.admin.ErrorLogFilter
import ru.stalzone.server.admin.ErrorLogRepository
import ru.stalzone.server.admin.NewErrorLogEntry
import ru.stalzone.server.auth.AuthService
import ru.stalzone.server.auth.DeviceTokenRecord
import ru.stalzone.server.auth.DeviceTokenRepository
import ru.stalzone.server.catalog.CatalogArchiveReader
import ru.stalzone.server.catalog.CatalogRepository
import ru.stalzone.server.catalog.CatalogService
import ru.stalzone.server.catalog.CatalogSource
import ru.stalzone.server.catalog.CatalogVersionInfo
import ru.stalzone.server.catalog.ParsedItem
import ru.stalzone.server.catalog.StoredItem
import ru.stalzone.server.clans.ClanRepository
import ru.stalzone.server.clans.ClanShortDto
import ru.stalzone.server.clans.ClanService
import ru.stalzone.server.clans.ClanSyncInfo
import ru.stalzone.server.config.AppConfig
import ru.stalzone.server.config.CatalogConfig
import ru.stalzone.server.config.DbConfig
import ru.stalzone.server.config.ExboConfig
import ru.stalzone.server.config.LimitsConfig
import ru.stalzone.server.config.StorageConfig
import ru.stalzone.server.exbo.ExboClient
import ru.stalzone.server.exbo.ExboClan
import ru.stalzone.server.exbo.ExboClanListResponse
import ru.stalzone.server.exbo.ExboTokenRepository
import ru.stalzone.server.exbo.ExboTokenService
import ru.stalzone.server.exbo.OAuthTokenResponse
import ru.stalzone.server.exbo.StoredExboToken
import ru.stalzone.server.exbo.TokenCipher
import ru.stalzone.server.models.ModelRecord
import ru.stalzone.server.models.ModelRepository
import ru.stalzone.server.models.ModelService
import ru.stalzone.server.models.ModelUpdateDto
import ru.stalzone.server.models.NewModel
import java.nio.file.Files
import java.nio.file.Path
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlin.io.path.createTempDirectory

/** Неизменяемое «сейчас» для детерминированных тестов: 2026-12-07T12:00:00Z. */
val FIXED_CLOCK: Clock = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC)

fun fixedNow(): OffsetDateTime = OffsetDateTime.now(FIXED_CLOCK)

/** Тестовая конфигурация: демо-режим EXBO, щедрые лимиты, секреты-заглушки. */
fun testConfig(demoToken: String = "demo-exbo-token") = AppConfig(
    port = 8080,
    appVersion = "1.0.0",
    db = DbConfig("jdbc:postgresql://localhost:5432/test", "test", "test-password"),
    adminToken = "admin-token-for-unit-tests-0001",
    exbo = ExboConfig(
        clientId = "",
        clientSecret = "",
        apiUrl = "https://eapi.stalzone.com",
        oauthUrl = "https://exbo.net/oauth/token",
        demoApiUrl = "https://dapi.stalzone.com",
        demoToken = demoToken,
        tokenEncryptionKey = "test-encryption-key",
        refreshBefore = Duration.ofDays(30),
    ),
    catalog = CatalogConfig("https://example.invalid/catalog.zip", "ru"),
    storage = StorageConfig("./data/models", "./data/icons", 20L * 1024 * 1024),
    limits = LimitsConfig(perDevicePerMinute = 100_000, perIpPerMinute = 100_000, exboTokenPerHour = 100_000),
    regions = AppConfig.KNOWN_REGIONS,
    backgroundJobsEnabled = false,
)

/** Токены устройств в памяти. */
class FakeDeviceTokenRepository : DeviceTokenRepository {
    val byHash = mutableMapOf<String, DeviceTokenRecord>()
    var nextId = 1L

    override suspend fun upsert(installId: UUID, tokenHash: String, appVersion: String, expiresAt: OffsetDateTime): Long {
        val id = nextId++
        byHash[tokenHash] = DeviceTokenRecord(id, installId, expiresAt, fixedNow())
        return id
    }

    override suspend fun findByHash(tokenHash: String): DeviceTokenRecord? = byHash[tokenHash]

    override suspend fun touch(id: Long, at: OffsetDateTime) = Unit

    override suspend fun deleteExpired(before: OffsetDateTime): Int =
        byHash.entries.removeIf { it.value.expiresAt.isBefore(before) }.let { 0 }
}

/** Токен EXBO в памяти. */
class FakeExboTokenRepository : ExboTokenRepository {
    var stored: StoredExboToken? = null

    override suspend fun findActive(): StoredExboToken? = stored

    override suspend fun save(apiUrl: String, encryptedToken: ByteArray, isDemo: Boolean, expiresAt: OffsetDateTime) {
        stored = StoredExboToken(1L, apiUrl, encryptedToken, isDemo, fixedNow(), expiresAt)
    }
}

/** Список кланов в памяти. */
class FakeClanRepository : ClanRepository {
    var sync: ClanSyncInfo? = null
    var clans: List<ExboClan> = emptyList()

    override suspend fun replaceRegion(region: String, clans: List<ExboClan>, syncedAt: OffsetDateTime) {
        this.clans = clans
        this.sync = ClanSyncInfo(region, syncedAt, clans.size, "OK")
    }

    override suspend fun syncInfo(region: String): ClanSyncInfo? = sync

    override suspend fun search(region: String, query: String, offset: Long, limit: Int): Pair<List<ClanShortDto>, Long> {
        val text = query.lowercase()
        val all = clans.filter {
            it.name.lowercase().contains(text) || it.tag.lowercase().contains(text)
        }
        return all.drop(offset.toInt()).take(limit).map {
            ClanShortDto(it.id, it.name, it.tag, it.level, it.memberCount, it.alliance)
        } to all.size.toLong()
    }
}

/** Справочник предметов в памяти. */
class FakeCatalogRepository : CatalogRepository {
    var version: CatalogVersionInfo? = null
    var items: List<StoredItem> = emptyList()

    override suspend fun latestVersion(): CatalogVersionInfo? = version

    override suspend fun saveVersion(
        version: String,
        sha256: String,
        sizeBytes: Long,
        items: List<ParsedItem>,
        iconPaths: Map<String, String>,
        createdAt: OffsetDateTime,
    ) = Unit

    override suspend fun allItems(): List<StoredItem> = items

    override suspend fun iconPath(itemId: String): String? =
        items.firstOrNull { it.item.id == itemId }?.iconPath

    override suspend fun exists(itemId: String): Boolean = items.any { it.item.id == itemId }
}

/** Заглушка источника справочника (в тестах архив не скачивается). */
class FakeCatalogSource : CatalogSource {
    override suspend fun downloadArchive(): Path =
        throw UnsupportedOperationException("В тестах справочник не скачивается")
}

/** Клиент EXBO в памяти. */
class FakeExboClient : ExboClient {
    var clans: List<ExboClan> = emptyList()

    override suspend fun requestAppToken(): OAuthTokenResponse =
        OAuthTokenResponse(expiresIn = 3600, accessToken = "fake-exbo-token")

    override suspend fun clansPage(apiUrl: String, token: String, region: String, offset: Int, limit: Int): ExboClanListResponse =
        ExboClanListResponse(totalClans = clans.size, data = clans.drop(offset).take(limit))
}

/** Модели оружия в памяти. */
class FakeModelRepository : ModelRepository {
    private val records = mutableMapOf<Long, ModelRecord>()
    private var nextId = 1L

    override suspend fun list(itemId: String?, offset: Long, limit: Int): Pair<List<ModelRecord>, Long> {
        val all = records.values.filter { itemId == null || it.itemId == itemId }.sortedBy { it.id }
        return all.drop(offset.toInt()).take(limit) to all.size.toLong()
    }

    override suspend fun find(id: Long): ModelRecord? = records[id]

    override suspend fun findByItem(itemId: String): ModelRecord? = records.values.firstOrNull { it.itemId == itemId }

    override suspend fun create(model: NewModel, at: OffsetDateTime): ModelRecord {
        val record = ModelRecord(
            nextId, model.itemId, model.title, model.filePath, model.sizeBytes,
            model.sha256, model.author, model.license, model.sourceUrl, at,
        )
        records[record.id] = record
        nextId++
        return record
    }

    override suspend fun updateInfo(id: Long, update: ModelUpdateDto, at: OffsetDateTime): ModelRecord? =
        records[id]?.let { old ->
            val copy = old.copy(
                title = update.title ?: old.title,
                author = update.author ?: old.author,
                license = update.license ?: old.license,
                sourceUrl = update.sourceUrl ?: old.sourceUrl,
                updatedAt = at,
            )
            records[id] = copy
            copy
        }

    override suspend fun updateFile(id: Long, filePath: String, sizeBytes: Long, sha256: String, at: OffsetDateTime): ModelRecord? =
        records[id]?.let { old ->
            val copy = old.copy(filePath = filePath, sizeBytes = sizeBytes, sha256 = sha256, updatedAt = at)
            records[id] = copy
            copy
        }

    override suspend fun delete(id: Long): Boolean = records.remove(id) != null
}

/** Журнал ошибок в памяти. */
class FakeErrorLogRepository : ErrorLogRepository {
    val entries = mutableListOf<NewErrorLogEntry>()

    override suspend fun add(entry: NewErrorLogEntry) {
        entries += entry
    }

    override suspend fun list(filter: ErrorLogFilter, offset: Long, limit: Int): Pair<List<ErrorLogEntryDto>, Long> =
        emptyList<ErrorLogEntryDto>() to 0L

    override suspend fun deleteOlderThan(before: OffsetDateTime): Int = 0
}

/** Собирает все зависимости сервера на фейковых хранилищах (без PostgreSQL и сети). */
class TestDependencies(
    val config: AppConfig = testConfig(),
    val deviceTokens: FakeDeviceTokenRepository = FakeDeviceTokenRepository(),
    val exboTokens: FakeExboTokenRepository = FakeExboTokenRepository(),
    val clans: FakeClanRepository = FakeClanRepository(),
    val catalog: FakeCatalogRepository = FakeCatalogRepository(),
    val exboClient: FakeExboClient = FakeExboClient(),
    val models: FakeModelRepository = FakeModelRepository(),
    val errorLog: FakeErrorLogRepository = FakeErrorLogRepository(),
) {
    val authService = AuthService(deviceTokens, config.adminToken, FIXED_CLOCK)

    val exboTokenService = ExboTokenService(
        config.exbo, exboTokens, exboClient, TokenCipher(config.exbo.tokenEncryptionKey), FIXED_CLOCK,
    )

    val clanService = ClanService(clans, exboClient, exboTokenService, FIXED_CLOCK)

    val catalogService: CatalogService = CatalogService(
        repository = catalog,
        source = FakeCatalogSource(),
        reader = CatalogArchiveReader(config.catalog.realm),
        iconsDir = createTempDirectory("icons-test"),
        clock = FIXED_CLOCK,
    )

    val modelService = ModelService(
        models, catalogService, createTempDirectory("models-test"), config.storage.maxModelBytes, FIXED_CLOCK,
    )

    fun build(): Dependencies = Dependencies(
        config = config,
        clock = FIXED_CLOCK,
        authService = authService,
        deviceTokens = deviceTokens,
        exboTokenService = exboTokenService,
        clanService = clanService,
        catalogService = catalogService,
        modelService = modelService,
        errorLog = errorLog,
    )
}
