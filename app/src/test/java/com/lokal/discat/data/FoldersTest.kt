package com.lokal.discat.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FoldersTest {
    private val r = "/storage/emulated/0/Games"
    private fun f(rel: String, size: Long) = FileEntry("$r/$rel", size, 0)

    @Test fun foldersAndFilesSortedTogether() {
        val files = listOf(
            f("big.iso", 500), f("small.txt", 5),
            f("A/1.bin", 100), f("A/sub/2.bin", 100),
            f("B/3.bin", 300),
            FileEntry("/storage/emulated/0/Gamesother/x", 999, 0),
        )
        val items = Folders.children(files, "$r/")
        assertEquals(listOf("big.iso", "B", "A", "small.txt"), items.map { it.name })
        val a = items[2] as FolderItem.Dir
        assertEquals(200L, a.size)
        assertEquals(2, a.files)
        assertEquals("$r/A", a.path)
        assertEquals(listOf("1.bin", "sub"), Folders.children(files, a.path).map { it.name }.sorted())
    }

    @Test fun exclusions() {
        val ex = listOf("/storage/emulated/0/Games/A/")
        val list = listOf(f("A/1.bin", 1), f("AB/2.bin", 1), f("3.bin", 1))
        assertEquals(listOf("2.bin", "3.bin"), Exclusions.filter(list, ex).map { it.name })
        val g = DupGroup(listOf(f("A/1.bin", 5_000), f("AB/1.bin", 5_000)), 100, exact = true)
        assertEquals(0, Exclusions.filter(DupReport(listOf(g)), ex).groups.size)
    }

    @Test fun historyKeepsCategories() {
        val s = Snapshot(60_000, 10, 4, listOf(CatSize.std(Builtin.VIDEO, 7), CatSize("c:x", "Игры", 3)))
        val back = HistoryLog.fromJson(HistoryLog.toJson(listOf(s)))
        assertEquals(listOf(s), back)
        assertEquals(Builtin.VIDEO, back[0].categories[0].builtin)
        assertEquals(null, back[0].categories[1].builtin)
        // Records written before categories were kept still read.
        assertEquals(emptyList<CatSize>(), HistoryLog.fromJson("""[{"t":1,"total":2,"free":1}]""")[0].categories)
    }
}
