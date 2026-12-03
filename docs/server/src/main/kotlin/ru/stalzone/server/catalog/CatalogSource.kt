package ru.stalzone.server.catalog

import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.isSuccess
import io.ktor.utils.io.jvm.javaio.copyTo
import ru.stalzone.server.exbo.UpstreamException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/** Откуда сервер берёт архив открытой базы предметов EXBO. */
fun interface CatalogSource {
    /**
     * Скачивает архив базы во временный файл.
     * @return путь к zip-файлу (вызывающий удаляет его сам)
     * @throws UpstreamException если архив не удалось получить
     */
    suspend fun downloadArchive(): Path
}

/**
 * Скачивает zip-архив репозитория EXBO-Studio/stalcraft-database с GitHub.
 * Адрес вида file:/путь/к/архиву.zip позволяет загрузить базу с диска (без интернета).
 */
class HttpCatalogSource(private val url: String, private val http: HttpClient) : CatalogSource {
    override suspend fun downloadArchive(): Path {
        val target = Files.createTempFile("stalcraft-database", ".zip")
        if (url.startsWith("file:")) {
            Files.copy(Paths.get(url.removePrefix("file:")), target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            return target
        }
        try {
            http.prepareGet(url).execute { response ->
                if (!response.status.isSuccess()) throw UpstreamException("GitHub ответил ${response.status}")
                Files.newOutputStream(target).use { out -> response.bodyAsChannel().copyTo(out) }
            }
        } catch (e: UpstreamException) {
            Files.deleteIfExists(target); throw e
        } catch (e: Exception) {
            Files.deleteIfExists(target)
            throw UpstreamException("Не удалось скачать базу предметов: ${e.message}", e)
        }
        return target
    }
}
