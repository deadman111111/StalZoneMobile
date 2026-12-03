package ru.stalzone.server.catalog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import ru.stalzone.server.db.iso
import ru.stalzone.server.error.ApiException
import ru.stalzone.server.error.ErrorCode
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicReference

/** Готовый к отдаче справочник: версия и JSON. */
class CatalogPayload(val version: String, val json: ByteArray)

/**
 * Справочник предметов: раз в сутки собирается из открытой базы EXBO,
 * отдаётся приложению одним файлом и картинками.
 */
class CatalogService(
    private val repository: CatalogRepository,
    private val source: CatalogSource,
    private val reader: CatalogArchiveReader,
    private val iconsDir: Path,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val log = LoggerFactory.getLogger(CatalogService::class.java)
    private val json = Json { encodeDefaults = true; explicitNulls = false }
    private val cached = AtomicReference<CatalogPayload?>(null)

    /**
     * Текущая версия справочника.
     * @throws ApiException UPSTREAM_UNAVAILABLE, если справочник ещё ни разу не загружен
     */
    suspend fun version(): CatalogVersionDto {
        val v = repository.latestVersion() ?: throw notLoaded()
        return CatalogVersionDto(v.version, v.itemCount, v.sizeBytes, v.createdAt.iso())
    }

    /** Справочник целиком в виде готового JSON (собирается один раз на версию). */
    suspend fun payload(): CatalogPayload {
        val version = repository.latestVersion()?.version ?: throw notLoaded()
        cached.get()?.takeIf { it.version == version }?.let { return it }
        val dto = CatalogDto(
            version = version,
            items = repository.allItems().map { stored ->
                CatalogItemDto(
                    id = stored.item.id,
                    name = stored.item.name,
                    category = stored.item.category,
                    rank = stored.item.rank,
                    iconUrl = "/api/v1/catalog/icons/${stored.item.id}.png",
                    slots = stored.item.slots,
                    hasModel = stored.hasModel,
                    stats = stored.item.stats,
                )
            },
        )
        return CatalogPayload(version, json.encodeToString(CatalogDto.serializer(), dto).toByteArray())
            .also(cached::set)
    }

    /** Сбрасывает собранный JSON (например, после добавления 3D-модели). */
    fun invalidate() = cached.set(null)

    /**
     * Путь к картинке предмета.
     * @throws ApiException ITEM_NOT_FOUND, если предмета или картинки нет
     */
    suspend fun iconFile(itemId: String): Path {
        val name = repository.iconPath(itemId)?.takeIf { it.isNotBlank() }
            ?: throw ApiException(ErrorCode.ITEM_NOT_FOUND)
        return iconsDir.resolve(name).takeIf { Files.exists(it) } ?: throw ApiException(ErrorCode.ITEM_NOT_FOUND)
    }

    /** true – предмет есть в справочнике. */
    suspend fun exists(itemId: String): Boolean = repository.exists(itemId)

    /**
     * Скачивает базу EXBO и, если она изменилась, сохраняет новую версию.
     * @return новая версия или null, если база не изменилась
     */
    suspend fun sync(): String? = withContext(Dispatchers.IO) {
        val archive = source.downloadArchive()
        val tempIcons = Files.createTempDirectory("icons")
        try {
            val snapshot = reader.read(archive, tempIcons)
            if (snapshot.items.isEmpty()) error("В архиве не найдено ни одного предмета")
            if (repository.latestVersion()?.sha256 == snapshot.sha256) {
                log.info("Справочник не изменился")
                return@withContext null
            }
            Files.createDirectories(iconsDir)
            val iconNames = snapshot.icons.mapValues { (id, file) ->
                "$id.png".also { Files.move(file, iconsDir.resolve(it), StandardCopyOption.REPLACE_EXISTING) }
            }
            val now = OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC)
            val version = now.format(DateTimeFormatter.ISO_LOCAL_DATE) + "-" + snapshot.sha256.take(8)
            repository.saveVersion(version, snapshot.sha256, snapshot.sizeBytes, snapshot.items, iconNames, now)
            invalidate()
            log.info("Справочник обновлён: версия {}, предметов {}", version, snapshot.items.size)
            version
        } finally {
            Files.deleteIfExists(archive)
            tempIcons.toFile().deleteRecursively()
        }
    }

    private fun notLoaded() = ApiException(
        ErrorCode.UPSTREAM_UNAVAILABLE,
        "Справочник предметов ещё загружается, попробуйте позже",
        retryAfterSeconds = 60,
    )
}
