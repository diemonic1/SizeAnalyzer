package com.lokal.discat.data

/**
 * Excluded folders (Settings → Исключения, the user's request, 2026-12-08): their files are not shown on the main
 * page's tiles and pages (installer files, biggest files, duplicates, trash), only in the categories (pure logic).
 */
object Exclusions {
    fun excluded(path: String, folders: List<String>): Boolean = folders.any { path.startsWith(it.trimEnd('/') + "/") }

    fun filter(list: List<FileEntry>, folders: List<String>): List<FileEntry> =
        if (folders.isEmpty()) list else list.filterNot { excluded(it.path, folders) }

    /** The duplicates without excluded files (groups left with one file drop out). */
    fun filter(report: DupReport, folders: List<String>): DupReport =
        if (folders.isEmpty()) report
        else report.without(report.groups.flatMap { it.files }.filter { excluded(it.path, folders) }.mapTo(HashSet()) { it.path })
}

/** A row of a folder's page: a subfolder with everything inside it, or a file right in the folder. */
sealed class FolderItem {
    abstract val name: String
    abstract val size: Long

    data class Dir(val path: String, override val name: String, override val size: Long, val files: Int) : FolderItem()
    data class File(val entry: FileEntry) : FolderItem() {
        override val name: String get() = entry.name
        override val size: Long get() = entry.size
    }
}

/** A folder's contents from the scanned files (pure logic, tested on the JVM). */
object Folders {
    /**
     * The subfolders (their size and number of files at any depth) and the files right in [dir], all sorted together
     * by size, big first (the user's request, 2026-12-08: a file bigger than a folder stands above it).
     * Folders with no files inside are not known to the scan and not shown.
     */
    fun children(files: List<FileEntry>, dir: String): List<FolderItem> {
        val prefix = dir.trimEnd('/') + "/"
        val dirSize = HashMap<String, Long>()
        val dirCount = HashMap<String, Int>()
        val out = ArrayList<FolderItem>()
        for (f in files) {
            if (!f.path.startsWith(prefix)) continue
            val rest = f.path.substring(prefix.length)
            val slash = rest.indexOf('/')
            if (slash < 0) out += FolderItem.File(f)
            else {
                val name = rest.substring(0, slash)
                dirSize[name] = (dirSize[name] ?: 0L) + f.size
                dirCount[name] = (dirCount[name] ?: 0) + 1
            }
        }
        for ((name, size) in dirSize) out += FolderItem.Dir(prefix + name, name, size, dirCount.getValue(name))
        return out.sortedWith(compareByDescending<FolderItem> { it.size }.thenBy { if (it is FolderItem.Dir) 0 else 1 }.thenBy { it.name.lowercase() })
    }
}
