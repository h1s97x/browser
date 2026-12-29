package com.zenkit.browser.ui.screen

import kotlin.test.Test
import kotlin.test.assertEquals

class DragTargetIndexTest {

    // 单格 100x80，列间距 10、行间距 20 → 水平步长 110，垂直步长 100
    private fun target(from: Int, count: Int, dx: Float, dy: Float): Int =
        dragTargetIndex(
            fromIndex = from,
            itemCount = count,
            offsetX = dx,
            offsetY = dy,
            tileWidth = 100f,
            tileHeight = 80f,
            columnSpacing = 10f,
            rowSpacing = 20f,
        )

    @Test
    fun horizontalDragMovesWithinRow() {
        assertEquals(1, target(0, 8, 109f, 0f))
        assertEquals(0, target(0, 8, 54f, 0f))
        assertEquals(3, target(0, 8, 400f, 0f))
    }

    @Test
    fun verticalDragMovesAcrossRows() {
        assertEquals(4, target(0, 8, 0f, 100f))
        assertEquals(0, target(5, 8, -1000f, -1000f))
        assertEquals(7, target(7, 8, 1000f, 1000f))
    }

    @Test
    fun clampsToItemCountAndHandlesSmallLists() {
        assertEquals(2, target(2, 3, 0f, 200f))
        assertEquals(0, target(0, 1, 500f, 500f))
        assertEquals(0, target(0, 0, 0f, 0f))
    }

    @Test
    fun zeroTileSizeKeepsOriginalIndex() {
        assertEquals(3, dragTargetIndex(3, 8, 500f, 500f, 0f, 0f, 10f, 20f))
    }
}
