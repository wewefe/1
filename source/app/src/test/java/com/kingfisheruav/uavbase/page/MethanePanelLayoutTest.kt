package com.kingfisheruav.uavbase.page

import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MethanePanelLayoutTest {
    private val chart = MethanePanel.Chart
    private val readings = MethanePanel.Readings

    @Test fun chartStartsBesidePlotButtonAndReadingsAtBottom() {
        val layout = MethanePanelLayout(600.dp, 400.dp, setOf(chart, readings))
        val anchor = (FlightActionHeight + FlightControlGap) * 2
        val positions = layout.positions(emptyMap(), anchor)
        assertEquals(DpOffset(0.dp, anchor), positions[chart])
        assertEquals(DpOffset(0.dp, 400.dp - layout.heightOf(readings)), positions[readings])
    }

    @Test fun eitherPanelStopsAtItsNeighboursEdge() {
        val layout = MethanePanelLayout(600.dp, 400.dp, setOf(chart, readings))
        val peer = DpOffset(260.dp, 80.dp)
        for ((moving, fixed) in listOf(chart to readings, readings to chart)) {
            val placed = mapOf(fixed to peer)
            assertEquals(DpOffset(54.dp, 80.dp), layout.nearest(moving, DpOffset(70.dp, 80.dp), placed))
            val bottom = peer.y + layout.heightOf(fixed)
            assertEquals(DpOffset(peer.x, bottom + FlightControlGap),
                layout.nearest(moving, DpOffset(peer.x, bottom), placed))
        }
    }

    @Test fun aSinglePanelCanUseTheWholeViewport() {
        for (panel in MethanePanel.entries) {
            val layout = MethanePanelLayout(600.dp, 350.dp, setOf(panel))
            val positions = layout.positions(mapOf(panel to DpOffset(999.dp, 999.dp)), 0.dp)
            assertEquals(DpOffset(400.dp, 350.dp - layout.heightOf(panel)), positions[panel])
        }
    }

    @Test fun compactViewportSeparatesPanelsEvenWhenThePreviousPositionBlocksEveryEdge() {
        val layout = MethanePanelLayout(160.dp, 170.dp, setOf(chart, readings))
        val middle = DpOffset(100.dp, 50.dp)
        val positions = layout.positions(mapOf(chart to middle, readings to middle), 0.dp)
        assertEquals(DpOffset.Zero, positions[chart])
        assertEquals(DpOffset(0.dp, 170.dp - layout.heightOf(readings)), positions[readings])
    }

    @Test fun expandedReadingsAndChartRemainReachableAfterDragOrResize() {
        val panels = setOf(chart, readings)
        val baseline = MethanePanelLayout(600.dp, 400.dp, panels)
        val wide = baseline.positions(mapOf(readings to DpOffset(400.dp, 274.dp)), 92.dp)
        val extra = MethaneWindowSections(rate = true, scan = true, sensitivity = true).extraHeight
        val expanded = MethanePanelLayout(600.dp, 400.dp, panels, extra)
        val adjusted = expanded.positions(wide, 92.dp)
        assertEquals(400.dp, adjusted.getValue(readings).x)
        assertEquals(400.dp, adjusted.getValue(readings).y + expanded.heightOf(readings))
        assertEquals(baseline.heightOf(readings) + extra, expanded.heightOf(readings))
        for (width in listOf(160.dp, 405.dp, 406.dp, 600.dp)) {
            val height = 170.dp
            val layout = MethanePanelLayout(width, height, panels, extra)
            val positions = layout.positions(wide, 92.dp)
            for ((panel, at) in positions) {
                assertTrue(at.x >= 0.dp && at.x + layout.panelWidth <= width)
                assertTrue(at.y >= 0.dp && at.y + layout.heightOf(panel) <= height)
                assertEquals(at, layout.nearest(panel, at, positions))
                val moved = layout.nearest(panel, DpOffset(0.dp, 60.dp), positions) ?: at
                for ((peer, pos) in positions - panel) {
                    assertTrue(moved.x + layout.panelWidth <= pos.x || pos.x + layout.panelWidth <= moved.x ||
                        moved.y + layout.heightOf(panel) <= pos.y || pos.y + layout.heightOf(peer) <= moved.y)
                }
            }
        }
    }
}
