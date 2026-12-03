package ru.stalzone.server.catalog

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** Справочник, прочитанный из архива. */
data class CatalogSnapshot(
    /** SHA-256 списка и всех файлов предметов – по нему видно, изменилась ли база. */
    val sha256: String,
    val items: List<ParsedItem>,
    /** Картинка каждого предмета: id → путь к временному png-файлу. */
    val icons: Map<String, Path>,
    val sizeBytes: Long,
)

/** Запись listing.json: где лежит файл предмета и его картинка. */
@Serializable
private data class ListingEntry(val data: String, val icon: String? = null)

/**
 * Читает zip-архив базы EXBO: файл listing.json, файлы предметов и картинки нужного realm (ru или global).
 */
class CatalogArchiveReader(private val realm: String) {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Разбирает архив.
     * @param archive путь к zip-файлу
     * @param iconsTempDir папка, куда временно складываются картинки
     * @throws IllegalStateException если в архиве нет listing.json
     */
    fun read(archive: Path, iconsTempDir: Path): CatalogSnapshot {
        var listing: ByteArray? = null
        val itemFiles = HashMap<String, String>()
        val iconFiles = HashMap<String, Path>()
        ZipInputStream(Files.newInputStream(archive)).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                if (entry.isDirectory) return@forEach
                // В архиве GitHub всё лежит в папке <репозиторий>-<ветка>/, отрезаем её.
                val path = entry.name.substringAfter('/')
                if (!path.startsWith("$realm/")) return@forEach
                val relative = path.removePrefix(realm)
                when {
                    relative == "/listing.json" -> listing = zip.readBytes()
                    relative.startsWith("/items/") && relative.endsWith(".json") ->
                        itemFiles[relative] = zip.readBytes().decodeToString()
                    relative.startsWith("/icons/") && relative.endsWith(".png") -> {
                        val file = iconsTempDir.resolve(relative.substringAfterLast('/'))
                        Files.newOutputStream(file).use { zip.copyTo(it) }
                        iconFiles[relative] = file
                    }
                }
            }
        }
        val listingBytes = checkNotNull(listing) { "В архиве нет $realm/listing.json" }
        val entries = json.decodeFromString<List<ListingEntry>>(listingBytes.decodeToString())
        val items = mutableListOf<ParsedItem>()
        val icons = mutableMapOf<String, Path>()
        var size = 0L
        // Версия меняется, если изменился список предметов или файл любого предмета.
        val digest = MessageDigest.getInstance("SHA-256").apply { update(listingBytes) }
        for (entry in entries) {
            val text = itemFiles[entry.data] ?: continue
            digest.update(text.toByteArray())
            val item = ItemParser.parse(text) ?: continue
            items += item
            size += text.length
            entry.icon?.let { iconFiles[it] }?.let { icons[item.id] = it }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        return CatalogSnapshot(hash, items.distinctBy { it.id }, icons, size)
    }
}
