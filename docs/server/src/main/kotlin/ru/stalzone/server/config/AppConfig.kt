package ru.stalzone.server.config

import java.time.Duration

/**
 * Настройки сервера. Все значения берутся из переменных окружения (файл .env),
 * поэтому секреты не попадают в репозиторий.
 */
data class AppConfig(
    val port: Int,
    val appVersion: String,
    val db: DbConfig,
    val adminToken: String,
    val exbo: ExboConfig,
    val catalog: CatalogConfig,
    val storage: StorageConfig,
    val limits: LimitsConfig,
    val regions: List<String>,
    val backgroundJobsEnabled: Boolean,
) {
    companion object {
        /** Регионы игровых серверов, которые знает API EXBO. */
        val KNOWN_REGIONS = listOf("RU", "EU", "NA", "SEA")

        /**
         * Читает настройки из переменных окружения.
         * @param env источник переменных (по умолчанию – окружение процесса; в тестах подставляется словарь)
         * @return готовые настройки
         * @throws IllegalStateException если не задана обязательная переменная
         */
        fun fromEnv(env: Map<String, String> = System.getenv()): AppConfig {
            fun get(name: String, default: String? = null): String =
                env[name]?.takeIf { it.isNotBlank() } ?: default
                ?: error("Не задана переменная окружения $name")

            return AppConfig(
                port = get("PORT", "8080").toInt(),
                appVersion = get("APP_VERSION", "1.0.0"),
                db = DbConfig(
                    url = get("DB_URL", "jdbc:postgresql://localhost:5432/stalzone"),
                    user = get("DB_USER", "stalzone"),
                    password = get("DB_PASSWORD"),
                ),
                adminToken = get("ADMIN_TOKEN").also {
                    require(it.length >= 24) { "ADMIN_TOKEN должен быть не короче 24 символов" }
                },
                exbo = ExboConfig(
                    clientId = env["EXBO_CLIENT_ID"].orEmpty(),
                    clientSecret = env["EXBO_CLIENT_SECRET"].orEmpty(),
                    apiUrl = get("EXBO_API_URL", "https://eapi.stalzone.com").trimEnd('/'),
                    oauthUrl = get("EXBO_OAUTH_URL", "https://exbo.net/oauth/token"),
                    demoApiUrl = get("EXBO_DEMO_API_URL", "https://dapi.stalzone.com").trimEnd('/'),
                    demoToken = env["EXBO_DEMO_TOKEN"].orEmpty(),
                    tokenEncryptionKey = get("TOKEN_ENCRYPTION_KEY"),
                    refreshBefore = Duration.ofDays(30),
                ),
                catalog = CatalogConfig(
                    archiveUrl = get(
                        "CATALOG_ARCHIVE_URL",
                        "https://codeload.github.com/EXBO-Studio/stalcraft-database/zip/refs/heads/main",
                    ),
                    realm = get("CATALOG_REALM", "ru"),
                ),
                storage = StorageConfig(
                    modelsDir = get("MODELS_DIR", "./data/models"),
                    iconsDir = get("ICONS_DIR", "./data/icons"),
                    maxModelBytes = get("MAX_MODEL_MB", "20").toLong() * 1024 * 1024,
                ),
                limits = LimitsConfig(
                    perDevicePerMinute = get("RATE_LIMIT_DEVICE", "60").toInt(),
                    perIpPerMinute = get("RATE_LIMIT_IP", "300").toInt(),
                    exboTokenPerHour = get("RATE_LIMIT_EXBO_TOKEN", "10").toInt(),
                ),
                regions = get("REGIONS", KNOWN_REGIONS.joinToString(","))
                    .split(',').map { it.trim().uppercase() }.filter { it in KNOWN_REGIONS },
                backgroundJobsEnabled = get("BACKGROUND_JOBS", "true").toBoolean(),
            )
        }
    }
}

/** Подключение к PostgreSQL. */
data class DbConfig(val url: String, val user: String, val password: String)

/**
 * Доступ к официальному API EXBO.
 * Если [clientId] пустой (заявка ещё не одобрена), сервер выдаёт публичный демо-токен.
 */
data class ExboConfig(
    val clientId: String,
    val clientSecret: String,
    val apiUrl: String,
    val oauthUrl: String,
    val demoApiUrl: String,
    val demoToken: String,
    val tokenEncryptionKey: String,
    val refreshBefore: Duration,
) {
    /** true – ключей приложения нет, работаем с демо-версией API. */
    val isDemo: Boolean get() = clientId.isBlank() || clientSecret.isBlank()
}

/** Откуда загружается справочник предметов. */
data class CatalogConfig(val archiveUrl: String, val realm: String)

/** Где на диске лежат файлы 3D-моделей и картинки предметов. */
data class StorageConfig(val modelsDir: String, val iconsDir: String, val maxModelBytes: Long)

/** Лимиты частоты запросов. */
data class LimitsConfig(val perDevicePerMinute: Int, val perIpPerMinute: Int, val exboTokenPerHour: Int)
