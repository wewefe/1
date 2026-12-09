package com.kingfisheruav.uavbase.page

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveStreamPopupPositionTest {
    private val panelArea = IntRect(60, 32, 526, 254)
    private val window = IntSize(592, 320)

    @Test fun expandedContentMovesUpToFitBesideToolbar() {
        val position = LiveStreamPopupPosition(46)
        assertEquals(IntOffset(60, 78), position.calculatePosition(panelArea, window, LayoutDirection.Ltr, IntSize(320, 64)))
        assertEquals(IntOffset(60, 44), position.calculatePosition(panelArea, window, LayoutDirection.Ltr, IntSize(320, 210)))
    }

    @Test fun scrollingToolbarKeepsPopupInsideAvailableArea() {
        val position = LiveStreamPopupPosition(-20)
        assertEquals(IntOffset(60, 32), position.calculatePosition(panelArea, window, LayoutDirection.Ltr, IntSize(320, 100)))
        assertEquals(IntOffset(206, 32), position.calculatePosition(panelArea, window, LayoutDirection.Rtl, IntSize(320, 100)))
    }
}
