package com.lokal.discat.data

import org.json.JSONArray
import org.json.JSONObject

/** The standard categories (task, part 2), in the task's order. [title] is the English phrase, shown through t(). */
enum class Builtin(val title: String) {
    VIDEO("Video"),
    AUDIO("Audio"),
    IMAGES("Images"),
    INSTALLERS("Installer files"),
    DOCUMENTS("Documents"),
    APPS("Apps"),
    SYSTEM("System"),
    TRASH("Trash"),
    DOWNLOADS("Downloads"),
}

/** A category of the list: a standard one or the user's own. */
sealed class CategoryKey {
    data class Std(val builtin: Builtin) : CategoryKey()
    data class Custom(val id: String) : CategoryKey()
}

/**
 * The user's own category (Settings → Свои категории): by extensions (without the dot, lower case) or by a folder
 * (absolute path, every file inside it at any depth).
 */
data class CustomCategory(val id: String, val name: String, val extensions: List<String> = emptyList(), val folder: String? = null) {
    val byFolder: Boolean get() = folder != null

    fun matches(file: FileEntry): Boolean =
        if (folder != null) file.path.startsWith(folder.trimEnd('/') + "/")
        else file.ext in extensions

    companion object {
        /** "jpg, .ISO  mp4" → [jpg, iso, mp4]: commas, spaces and semicolons part them, dots are dropped. */
        fun parseExtensions(text: String): List<String> =
            text.split(',', ';', ' ', '\t', '\n').map { it.trim().trimStart('.').lowercase() }.filter { it.isNotEmpty() }.distinct()

        fun toJson(list: List<CustomCategory>): String = JSONArray().apply {
            list.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    if (c.folder != null) put("folder", c.folder)
                    else put("extensions", JSONArray(c.extensions))
                })
            }
        }.toString()

        fun fromJson(text: String?): List<CustomCategory> {
            if (text.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(text)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val exts = o.optJSONArray("extensions")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
                    CustomCategory(o.getString("id"), o.getString("name"), exts, if (o.has("folder")) o.getString("folder") else null)
                }
            }.getOrDefault(emptyList())
        }
    }
}

/**
 * A file found on the phone. [trashed]: in a trash — the system's (MediaStore names them ".trashed-<time>-<name>")
 * or Samsung's (My Files and Gallery move them to Android/.Trash/<app>/…/<time>/<original path>, the original folder
 * with a ".!%#@$" folder added; Samsung S24, 2026-11-29). [added]: when the file appeared on the phone (ms), the time of
 * its last change when the system does not know.
 */
data class FileEntry(val path: String, val size: Long, val modified: Long, val added: Long = modified) {
    val fileName: String = path.substringAfterLast('/')
    private val inSamsungTrash: Boolean = path.contains(SAMSUNG_TRASH) && fileName !in SAMSUNG_TRASH_SERVICE
    val trashed: Boolean = fileName.startsWith(TRASH_PREFIX) || inSamsungTrash
    /** The name shown: without the trash prefix. */
    val name: String = if (fileName.startsWith(TRASH_PREFIX)) fileName.replace(TRASHED_NAME, "") else fileName
    val ext: String = name.substringAfterLast('.', "").lowercase()
    val folder: String get() = path.substringBeforeLast('/')

    /** The folder shown in the lists: for a file in Samsung's trash, where it was before it was deleted. */
    val shownFolder: String get() {
        if (!inSamsungTrash) return folder
        val start = path.indexOf("/storage/", path.indexOf(SAMSUNG_TRASH) + SAMSUNG_TRASH.length)
        if (start < 0) return folder
        return path.substring(start).substringBeforeLast('/').removeSuffix("/$SAMSUNG_HIDDEN")
    }

    companion object {
        const val TRASH_PREFIX = ".trashed-"
        private val TRASHED_NAME = Regex("^\\.trashed-\\d+-")
        const val SAMSUNG_TRASH = "/Android/.Trash/"
        private const val SAMSUNG_HIDDEN = ".!%#@$"
        /** Files of the trash folders themselves, not deleted files. */
        private val SAMSUNG_TRASH_SERVICE = setOf(".nomedia", "is_legacy_not_exist_file")
    }
}

/** File types by extension (the standard categories that depend on the type). */
object FileTypes {
    val VIDEO = setOf(
        "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v", "3gp", "3g2", "ts", "mts", "m2ts", "mpg", "mpeg",
        "vob", "ogv", "rm", "rmvb", "asf", "divx", "f4v",
    )
    val AUDIO = setOf(
        "mp3", "wav", "flac", "aac", "m4a", "ogg", "oga", "opus", "wma", "amr", "mid", "midi", "ape", "alac", "aiff",
        "aif", "mka", "3ga", "m4b",
    )
    val IMAGES = setOf(
        "jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif", "tif", "tiff", "svg", "raw", "dng", "cr2", "nef",
        "arw", "orf", "rw2", "ico", "avif", "jxl", "psd",
    )
    /** APK and its bundles: XAPK (APKPure), APKS (SAI, bundletool), APKM (APKMirror), APKX. */
    val INSTALLERS = setOf("apk", "xapk", "apks", "apkm", "apkx")
    val DOCUMENTS = setOf(
        "txt", "pdf", "doc", "docx", "odt", "rtf", "epub", "fb2", "mobi", "azw", "azw3", "djvu", "html", "htm", "xhtml",
        "mht", "mhtml", "md", "markdown", "xls", "xlsx", "ods", "csv", "tsv", "ppt", "pptx", "odp", "xml", "json",
        "log", "tex", "chm", "cbz", "cbr",
    )

    /** The standard category of the type, or null. */
    fun typeOf(ext: String): Builtin? = when (ext) {
        in VIDEO -> Builtin.VIDEO
        in AUDIO -> Builtin.AUDIO
        in IMAGES -> Builtin.IMAGES
        in INSTALLERS -> Builtin.INSTALLERS
        in DOCUMENTS -> Builtin.DOCUMENTS
        else -> null
    }
}
