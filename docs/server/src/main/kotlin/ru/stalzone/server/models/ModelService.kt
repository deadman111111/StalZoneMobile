package ru.stalzone.server.models

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.stalzone.server.catalog.CatalogService
import ru.stalzone.server.common.Page
import ru.stalzone.server.common.PageRequest
import ru.stalzone.server.common.Validators
import ru.stalzone.server.db.iso
import ru.stalzone.server.error.ApiException
import ru.stalzone.server.error.ErrorCode
import ru.stalzone.server.error.validationError
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

/**
 * Каталог 3D-моделей оружия: чтение для всех устройств, создание, изменение и удаление – для администратора.
 * Файлы GLB лежат на диске в [modelsDir], в базе – только путь к ним.
 */
class ModelService(
    private val repository: ModelRepository,
    private val catalog: CatalogService,
    private val modelsDir: Path,
    private val maxBytes: Long,
    private val clock: Clock = Clock.systemUTC(),
) {
    /** Список моделей с пагинацией. */
    suspend fun list(itemId: String?, page: PageRequest): Page<ModelDto> {
        itemId?.let { Validators.itemId(it) }
        val (records, total) = repository.list(itemId, page.offset, page.size)
        return Page(records.map(::toDto), page.page, page.size, total)
    }

    /**
     * Модель по номеру.
     * @throws ApiException MODEL_NOT_FOUND
     */
    suspend fun get(id: Long): ModelDto = toDto(find(id))

    /** Файл модели и контрольная сумма для ETag. */
    suspend fun file(id: Long): Pair<Path, String> {
        val record = find(id)
        val path = modelsDir.resolve(record.filePath)
        if (!Files.exists(path)) throw ApiException(ErrorCode.MODEL_NOT_FOUND, "Файл модели не найден на сервере")
        return path to record.sha256
    }

    /**
     * Добавляет модель.
     * @param fields сведения из формы
     * @param upload временный файл, загруженный администратором
     * @throws ApiException VALIDATION_ERROR, ITEM_NOT_FOUND, MODEL_ALREADY_EXISTS, PAYLOAD_TOO_LARGE
     */
    suspend fun create(fields: ModelUploadFields, upload: Path?): ModelDto {
        val itemId = Validators.itemId(fields.itemId)
        val title = requireText(fields.title, "title", 80)
        val license = requireText(fields.license, "license", 40)
        val author = optionalText(fields.author, "author", 80)
        val sourceUrl = fields.sourceUrl?.takeIf { it.isNotBlank() }?.also(::checkUrl)
        val file = upload ?: throw validationError("file", "required", "Прикрепите файл модели GLB")
        if (!catalog.exists(itemId)) throw ApiException(ErrorCode.ITEM_NOT_FOUND)
        if (repository.findByItem(itemId) != null) {
            throw ApiException(ErrorCode.MODEL_ALREADY_EXISTS, "Для предмета $itemId модель уже загружена")
        }
        val stored = storeFile(file)
        val record = repository.create(
            NewModel(itemId, title, stored.name, stored.size, stored.sha256, author, license, sourceUrl),
            now(),
        )
        catalog.invalidate()
        return toDto(record)
    }

    /**
     * Меняет сведения о модели.
     * @throws ApiException VALIDATION_ERROR, MODEL_NOT_FOUND
     */
    suspend fun update(id: Long, update: ModelUpdateDto): ModelDto {
        if (update == ModelUpdateDto()) throw validationError("body", "minProperties", "Укажите хотя бы одно поле")
        update.title?.let { requireText(it, "title", 80) }
        update.license?.let { requireText(it, "license", 40) }
        update.author?.let { optionalText(it, "author", 80) }
        update.sourceUrl?.let(::checkUrl)
        return toDto(repository.updateInfo(id, update, now()) ?: throw ApiException(ErrorCode.MODEL_NOT_FOUND))
    }

    /**
     * Заменяет файл модели.
     * @throws ApiException VALIDATION_ERROR, MODEL_NOT_FOUND, PAYLOAD_TOO_LARGE
     */
    suspend fun replaceFile(id: Long, upload: Path): ModelDto {
        val old = find(id)
        val stored = storeFile(upload)
        val record = repository.updateFile(id, stored.name, stored.size, stored.sha256, now())
            ?: throw ApiException(ErrorCode.MODEL_NOT_FOUND)
        deleteFile(old.filePath)
        return toDto(record)
    }

    /**
     * Удаляет модель и её файл.
     * @throws ApiException MODEL_NOT_FOUND
     */
    suspend fun delete(id: Long) {
        val record = find(id)
        if (!repository.delete(id)) throw ApiException(ErrorCode.MODEL_NOT_FOUND)
        deleteFile(record.filePath)
        catalog.invalidate()
    }

    private suspend fun find(id: Long): ModelRecord =
        repository.find(id) ?: throw ApiException(ErrorCode.MODEL_NOT_FOUND)

    private class StoredFile(val name: String, val size: Long, val sha256: String)

    /** Проверяет файл (размер, формат GLB) и переносит его в папку моделей. */
    private suspend fun storeFile(upload: Path): StoredFile = withContext(Dispatchers.IO) {
        val size = Files.size(upload)
        if (size > maxBytes) throw ApiException(ErrorCode.PAYLOAD_TOO_LARGE)
        val header = Files.newInputStream(upload).use { it.readNBytes(4) }
        if (!header.contentEquals(GLB_MAGIC)) {
            throw validationError("file", "format", "Файл должен быть в формате GLB (glTF Binary)")
        }
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(upload).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        Files.createDirectories(modelsDir)
        val name = "${UUID.randomUUID()}.glb"
        Files.move(upload, modelsDir.resolve(name), StandardCopyOption.REPLACE_EXISTING)
        StoredFile(name, size, digest.digest().joinToString("") { "%02x".format(it) })
    }

    private suspend fun deleteFile(name: String) = withContext(Dispatchers.IO) {
        Files.deleteIfExists(modelsDir.resolve(name))
    }

    private fun requireText(value: String?, field: String, max: Int): String {
        val text = value?.trim().orEmpty()
        if (text.isEmpty() || text.length > max) throw validationError(field, "length", "Поле $field – от 1 до $max символов")
        return text
    }

    private fun optionalText(value: String?, field: String, max: Int): String? {
        val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (text.length > max) throw validationError(field, "length", "Поле $field – не больше $max символов")
        return text
    }

    private fun checkUrl(url: String) {
        val uri = runCatching { URI(url) }.getOrNull()
        if (uri == null || uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank()) {
            throw validationError("sourceUrl", "format", "sourceUrl должен быть ссылкой http или https")
        }
    }

    private fun now(): OffsetDateTime = OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC)

    private fun toDto(r: ModelRecord) = ModelDto(
        id = r.id,
        itemId = r.itemId,
        title = r.title,
        fileUrl = "/api/v1/models/${r.id}/file",
        sizeBytes = r.sizeBytes,
        sha256 = r.sha256,
        author = r.author,
        license = r.license,
        sourceUrl = r.sourceUrl,
        updatedAt = r.updatedAt.iso(),
    )

    private companion object {
        /** Первые 4 байта файла GLB: «glTF». */
        val GLB_MAGIC = byteArrayOf(0x67, 0x6C, 0x54, 0x46)
    }
}
