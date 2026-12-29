package com.zenkit.browser.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShortcutOpsTest {

    private fun ids(): () -> String {
        var n = 0
        return { "s-${++n}" }
    }

    @Test
    fun addAppendsToEnd() {
        val gen = ids()
        var list = ShortcutOps.add(emptyList(), " A ", "https://a.com", gen)
        list = ShortcutOps.add(list, "", "https://b.com", gen)
        assertEquals(listOf("s-1", "s-2"), list.map { it.id })
        assertEquals("A", list[0].title)
        assertEquals("https://b.com", list[1].title)
    }

    @Test
    fun addSameUrlUpdatesTitleInPlace() {
        val gen = ids()
        var list = ShortcutOps.add(emptyList(), "A", "https://a.com", gen)
        list = ShortcutOps.add(list, "B", "https://b.com", gen)
        list = ShortcutOps.add(list, "A2", "https://a.com", gen)
        assertEquals(2, list.size)
        assertEquals(listOf("A2", "B"), list.map { it.title })
        assertEquals(listOf("s-1", "s-2"), list.map { it.id })
    }

    @Test
    fun addRespectsMaxLimit() {
        val gen = ids()
        var list = emptyList<Shortcut>()
        for (i in 1..ShortcutOps.MAX_SHORTCUTS) {
            list = ShortcutOps.add(list, "S$i", "https://s$i.com", gen)
        }
        assertEquals(ShortcutOps.MAX_SHORTCUTS, list.size)
        assertFalse(ShortcutOps.canAdd(list, "https://new.com"))
        assertTrue(ShortcutOps.canAdd(list, "https://s1.com"))
        list = ShortcutOps.add(list, "New", "https://new.com", gen)
        assertEquals(ShortcutOps.MAX_SHORTCUTS, list.size)
        // 已存在的 URL 仍允许更新标题
        list = ShortcutOps.add(list, "S1 改名", "https://s1.com", gen)
        assertEquals("S1 改名", list.first().title)
    }

    @Test
    fun updateChangesTitleAndUrl() {
        val list = listOf(Shortcut("1", "A", "https://a.com"))
        val updated = ShortcutOps.update(list, "1", " B ", " https://b.com ")
        assertEquals(Shortcut("1", "B", "https://b.com"), updated[0])
        assertEquals(list, ShortcutOps.update(list, "unknown", "x", "https://x.com"))
        assertEquals(list, ShortcutOps.update(list, "1", "B", "  "))
    }

    @Test
    fun removeAndReset() {
        val list = listOf(Shortcut("1", "A", "https://a.com"), Shortcut("2", "B", "https://b.com"))
        assertEquals(listOf("2"), ShortcutOps.remove(list, "1").map { it.id })
        assertEquals(DefaultShortcuts.items, ShortcutOps.reset())
    }

    @Test
    fun moveReordersAndIgnoresInvalidIndexes() {
        val list = listOf(
            Shortcut("1", "A", "https://a.com"),
            Shortcut("2", "B", "https://b.com"),
            Shortcut("3", "C", "https://c.com"),
        )
        assertEquals(listOf("2", "3", "1"), ShortcutOps.move(list, 0, 2).map { it.id })
        assertEquals(listOf("2", "1", "3"), ShortcutOps.move(list, 1, 0).map { it.id })
        assertEquals(list, ShortcutOps.move(list, 1, 1))
        assertEquals(list, ShortcutOps.move(list, -1, 1))
        assertEquals(list, ShortcutOps.move(list, 0, 3))
        assertEquals(list, ShortcutOps.move(list, 3, 0))
        assertEquals(emptyList(), ShortcutOps.move(emptyList(), 0, 0))
    }

    @Test
    fun addBlankUrlIsNoOpAndTitleFallsBackToUrl() {
        val list = listOf(Shortcut("1", "A", "https://a.com"))
        assertEquals(list, ShortcutOps.add(list, "X", "   ", ids()))
        val added = ShortcutOps.add(list, "  ", " https://b.com ", ids())
        assertEquals(Shortcut("s-1", "https://b.com", "https://b.com"), added.last())
    }

    @Test
    fun canAddChecksLimitAndExistingUrl() {
        val full = List(ShortcutOps.MAX_SHORTCUTS) { Shortcut("$it", "S$it", "https://s$it.com") }
        assertTrue(ShortcutOps.canAdd(emptyList(), "https://a.com"))
        assertFalse(ShortcutOps.canAdd(full, "https://new.com"))
        assertTrue(ShortcutOps.canAdd(full, "  https://s0.com  "))
    }

    @Test
    fun updateTrimsTitleAndUrlAndKeepsOtherItems() {
        val list = listOf(Shortcut("1", "A", "https://a.com"), Shortcut("2", "B", "https://b.com"))
        val updated = ShortcutOps.update(list, "2", "   ", " https://c.com ")
        assertEquals(
            listOf(Shortcut("1", "A", "https://a.com"), Shortcut("2", "https://c.com", "https://c.com")),
            updated,
        )
        assertEquals(list, ShortcutOps.remove(list, "unknown"))
        assertEquals(list, ShortcutOps.move(list, 0, -1))
    }
}
