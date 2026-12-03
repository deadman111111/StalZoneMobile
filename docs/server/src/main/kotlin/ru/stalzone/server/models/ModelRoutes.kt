package ru.stalzone.server.models

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.request.receiveChannel
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondFile
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import ru.stalzone.server.common.PageRequest
import ru.stalzone.server.error.ApiException
import ru.stalzone.server.error.ErrorCode
import ru.stalzone.server.error.validationError
import ru.stalzone.server.plugins.requireAdmin
import java.nio.file.Files
import java.nio.file.Path

/** Каталог 3D-моделей: чтение – устройствам, изменение – только администратору. */
fun Route.modelRoutes(modelService: ModelService, maxBytes: Long) {
    route("/models") {
        get {
            val page = PageRequest.from(call.request.queryParameters)
            call.respond(modelService.list(call.request.queryParameters["itemId"], page))
        }
        post {
            call.requireAdmin()
            val (fields, file) = call.receiveModelUpload(maxBytes)
            try {
                val model = modelService.create(fields, file)
                call.response.header(HttpHeaders.Location, "/api/v1/models/${model.id}")
                call.respond(HttpStatusCode.Created, model)
            } finally {
                file?.let { Files.deleteIfExists(it) }
            }
        }
        route("/{modelId}") {
            get { call.respond(modelService.get(call.modelId())) }
            put {
                call.requireAdmin()
                val id = call.modelId()
                call.respond(modelService.update(id, call.receive<ModelUpdateDto>()))
            }
            delete {
                call.requireAdmin()
                modelService.delete(call.modelId())
                call.respond(HttpStatusCode.NoContent)
            }
            get("/file") {
                val (path, sha256) = modelService.file(call.modelId())
                val etag = "\"$sha256\""
                call.response.header(HttpHeaders.ETag, etag)
                if (call.request.headers[HttpHeaders.IfNoneMatch] == etag) {
                    call.respond(HttpStatusCode.NotModified)
                } else {
                    call.response.header(HttpHeaders.ContentType, GLB.toString())
                    call.respondFile(path.toFile())
                }
            }
            put("/file") {
                call.requireAdmin()
                val id = call.modelId()
                call.checkContentLength(maxBytes)
                val file = copyLimited(call.receiveChannel(), maxBytes)
                try {
                    call.respond(modelService.replaceFile(id, file))
                } finally {
                    Files.deleteIfExists(file)
                }
            }
        }
    }
}

private val GLB = ContentType("model", "gltf-binary")

private fun ApplicationCall.modelId(): Long =
    parameters["modelId"]?.toLongOrNull()?.takeIf { it > 0 }
        ?: throw validationError("modelId", "min", "Номер модели – целое число больше 0")

/** Читает форму multipart: текстовые поля и файл (во временный файл, не больше [maxBytes]). */
private suspend fun ApplicationCall.receiveModelUpload(maxBytes: Long): Pair<ModelUploadFields, Path?> {
    checkContentLength(maxBytes + 1024 * 1024)
    val fields = mutableMapOf<String, String>()
    var file: Path? = null
    try {
        receiveMultipart(formFieldLimit = maxBytes + 1024 * 1024).forEachPart { part ->
            try {
                when (part) {
                    is PartData.FormItem -> part.name?.let { fields[it] = part.value }
                    is PartData.FileItem -> if (part.name == "file" && file == null) {
                        file = copyLimited(part.provider(), maxBytes)
                    }
                    else -> Unit
                }
            } finally {
                part.dispose()
            }
        }
    } catch (e: ApiException) {
        file?.let { Files.deleteIfExists(it) }
        throw e
    } catch (e: Exception) {
        file?.let { Files.deleteIfExists(it) }
        if (e.message?.contains("limit", ignoreCase = true) == true) throw ApiException(ErrorCode.PAYLOAD_TOO_LARGE)
        throw ApiException(ErrorCode.VALIDATION_ERROR, "Ожидается форма multipart/form-data с файлом file")
    }
    val upload = ModelUploadFields(
        itemId = fields["itemId"],
        title = fields["title"],
        author = fields["author"],
        license = fields["license"],
        sourceUrl = fields["sourceUrl"],
    )
    return upload to file
}

/** Сразу отклоняет запрос, если по заголовку Content-Length тело больше [limit]. */
private fun ApplicationCall.checkContentLength(limit: Long) {
    val length = request.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: return
    if (length > limit) throw ApiException(ErrorCode.PAYLOAD_TOO_LARGE)
}

/** Копирует тело запроса во временный файл; если файл больше [maxBytes] – ошибка PAYLOAD_TOO_LARGE. */
private suspend fun copyLimited(channel: ByteReadChannel, maxBytes: Long): Path {
    val target = Files.createTempFile("model", ".glb")
    var total = 0L
    val buffer = ByteArray(64 * 1024)
    Files.newOutputStream(target).use { out ->
        while (true) {
            val read = channel.readAvailable(buffer)
            if (read < 0) break
            if (read == 0) { if (channel.isClosedForRead) break else continue }
            total += read
            if (total > maxBytes) {
                out.close()
                Files.deleteIfExists(target)
                throw ApiException(ErrorCode.PAYLOAD_TOO_LARGE)
            }
            out.write(buffer, 0, read)
        }
    }
    return target
}
