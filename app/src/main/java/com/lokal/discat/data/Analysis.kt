package com.lokal.discat.data

/** What a row of "Реальное распределение" stands for (its colour and order). */
enum class DistKind { TRASH, INSTALLERS, CUSTOM, VIDEO, AUDIO, IMAGES, DOCUMENTS, DOWNLOADS, OTHER, APPS, SYSTEM }

/**
 * A row of "Реальное распределение". [label]: a standard row's English phrase (shown through t()) or the name the
 * user gave an own category ([kind] CUSTOM, shown as it is).
 */
data class DistRow(val label: String, val bytes: Long, val kind: DistKind)

/** The row of files that are in no category. */
const val OTHER_FILES = "Other files"

/** The files sorted out by category (pure logic, tested on the JVM). Every list but [newest] is sorted by size, big first. */
class Analysis(
    /** Every category's own files: one file can be in several categories. */
    val byCategory: Map<CategoryKey, List<FileEntry>>,
    /** All files by size, big first. */
    val biggest: List<FileEntry>,
    /** All files by the time they appeared on the phone, new first; without the trash. */
    val newest: List<FileEntry>,
    /** "Реальное распределение" of the files: every file counted once, in the priority order (no apps, no system). */
    val fileRows: List<DistRow>,
) {
    fun files(key: CategoryKey): List<FileEntry> = byCategory[key].orEmpty()
    fun bytes(key: CategoryKey): Long = files(key).sumOf { it.size }

    companion object {
        val EMPTY = Analysis(emptyMap(), emptyList(), emptyList(), emptyList())
    }
}

object Analyzer {
    /** The file-based standard categories (Apps and System have no files). */
    val FILE_CATEGORIES = listOf(Builtin.VIDEO, Builtin.AUDIO, Builtin.IMAGES, Builtin.INSTALLERS, Builtin.DOCUMENTS, Builtin.TRASH, Builtin.DOWNLOADS)

    private fun inFolder(path: String, folder: String) = path.startsWith(folder.trimEnd('/') + "/")

    /**
     * Every category [file] belongs to. A file in the trash is only in the trash: it is waiting to be deleted, and
     * its type category would count it twice.
     */
    fun categoriesOf(file: FileEntry, customs: List<CustomCategory>, downloadsDir: String): List<CategoryKey> {
        if (file.trashed) return listOf(CategoryKey.Std(Builtin.TRASH))
        val out = ArrayList<CategoryKey>(3)
        FileTypes.typeOf(file.ext)?.let { out += CategoryKey.Std(it) }
        if (inFolder(file.path, downloadsDir)) out += CategoryKey.Std(Builtin.DOWNLOADS)
        customs.forEach { if (it.matches(file)) out += CategoryKey.Custom(it.id) }
        return out
    }

    /**
     * Where [file] is counted in "Реальное распределение" (task 1, tile 8): trash → installers → video, audio,
     * images, documents → downloads (what is left in it) → other files. Only the standard categories: the user's own
     * ones may overlap them, so they are left out (the user's decision, 2026-11-29). → the row's index in [ROWS].
     */
    fun bucketOf(file: FileEntry, downloadsDir: String): Int {
        if (file.trashed) return 0
        return when (FileTypes.typeOf(file.ext)) {
            Builtin.INSTALLERS -> 1
            Builtin.VIDEO -> 2
            Builtin.AUDIO -> 3
            Builtin.IMAGES -> 4
            Builtin.DOCUMENTS -> 5
            else -> if (inFolder(file.path, downloadsDir)) 6 else 7
        }
    }

    /** The file rows of the distribution, sizes zero, in [bucketOf]'s order. */
    val ROWS: List<DistRow> = listOf(
        DistRow(Builtin.TRASH.title, 0, DistKind.TRASH),
        DistRow(Builtin.INSTALLERS.title, 0, DistKind.INSTALLERS),
        DistRow(Builtin.VIDEO.title, 0, DistKind.VIDEO),
        DistRow(Builtin.AUDIO.title, 0, DistKind.AUDIO),
        DistRow(Builtin.IMAGES.title, 0, DistKind.IMAGES),
        DistRow(Builtin.DOCUMENTS.title, 0, DistKind.DOCUMENTS),
        DistRow(Builtin.DOWNLOADS.title, 0, DistKind.DOWNLOADS),
        DistRow(OTHER_FILES, 0, DistKind.OTHER),
    )

    fun analyze(files: List<FileEntry>, customs: List<CustomCategory>, downloadsDir: String): Analysis {
        val lists = HashMap<CategoryKey, ArrayList<FileEntry>>()
        FILE_CATEGORIES.forEach { lists[CategoryKey.Std(it)] = ArrayList() }
        customs.forEach { lists[CategoryKey.Custom(it.id)] = ArrayList() }
        val sums = LongArray(ROWS.size)
        for (f in files) {
            for (key in categoriesOf(f, customs, downloadsDir)) lists.getOrPut(key) { ArrayList() } += f
            sums[bucketOf(f, downloadsDir)] += f.size
        }
        val bySize = compareByDescending<FileEntry> { it.size }.thenBy { it.name }
        return Analysis(
            byCategory = lists.mapValues { (_, v) -> v.sortedWith(bySize) },
            biggest = files.sortedWith(bySize),
            newest = files.filterNot { it.trashed }.sortedWith(compareByDescending<FileEntry> { it.added }.thenBy { it.name }),
            fileRows = ROWS.mapIndexed { i, r -> r.copy(bytes = sums[i]) },
        )
    }

    /**
     * The whole "Реальное распределение": the file rows, then the apps, then the system as what is left of
     * [used], so the rows add up to [used]. Empty rows are left out.
     */
    fun distribution(fileRows: List<DistRow>, appsBytes: Long, used: Long): List<DistRow> {
        val files = fileRows.sumOf { it.bytes }
        val system = (used - files - appsBytes).coerceAtLeast(0)
        return (fileRows + DistRow(Builtin.APPS.title, appsBytes, DistKind.APPS) + DistRow(Builtin.SYSTEM.title, system, DistKind.SYSTEM))
            .filter { it.bytes > 0 }
    }
}
