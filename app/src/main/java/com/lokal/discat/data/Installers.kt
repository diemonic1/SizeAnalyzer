package com.lokal.discat.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

/**
 * "Уже установлено" for installer files (task, part 6): the package name inside the file, compared with the
 * installed apps. APK — the system reads it (getPackageArchiveInfo). XAPK/APKS/APKM are zip archives: their
 * manifest.json (XAPK: package_name) or info.json (APKM: pname), else the base APK inside is unpacked and read.
 * Rare or encrypted formats give null (no mark).
 */
object Installers {
    private val cache = ConcurrentHashMap<String, String>()
    private const val NONE = ""

    /** The package name of [file], or null. Cached by path, size and time. */
    fun packageOf(context: Context, file: FileEntry): String? {
        val key = "${file.path}|${file.size}|${file.modified}"
        cache[key]?.let { return it.ifEmpty { null } }
        val pkg = runCatching { read(context, file) }.getOrNull()
        cache[key] = pkg ?: NONE
        return pkg
    }

    private fun apkPackage(context: Context, path: String): String? =
        @Suppress("DEPRECATION") context.packageManager.getPackageArchiveInfo(path, 0)?.packageName

    private fun read(context: Context, file: FileEntry): String? {
        if (file.ext == "apk") return apkPackage(context, file.path)
        ZipFile(file.path).use { zip ->
            zip.getEntry("manifest.json")?.let { e ->
                val json = zip.getInputStream(e).bufferedReader().use { it.readText() }
                JSONObject(json).optString("package_name").takeIf { it.isNotBlank() }?.let { return it }
            }
            zip.getEntry("info.json")?.let { e ->
                val json = zip.getInputStream(e).bufferedReader().use { it.readText() }
                val o = JSONObject(json)
                (o.optString("pname").ifBlank { o.optString("package_name") }).takeIf { it.isNotBlank() }?.let { return it }
            }
            val entries = zip.entries().asSequence().filter { !it.isDirectory && it.name.endsWith(".apk", ignoreCase = true) }.toList()
            val base = entries.firstOrNull { it.name.substringAfterLast('/').equals("base.apk", ignoreCase = true) }
                ?: entries.firstOrNull { !it.name.substringAfterLast('/').startsWith("split_", ignoreCase = true) && !it.name.substringAfterLast('/').startsWith("config.", ignoreCase = true) }
                ?: entries.firstOrNull()
                ?: return null
            val tmp = File.createTempFile("installer-check", ".apk", context.cacheDir)
            try {
                zip.getInputStream(base).use { input -> tmp.outputStream().use { input.copyTo(it) } }
                return apkPackage(context, tmp.path)
            } finally {
                tmp.delete()
            }
        }
    }
}
