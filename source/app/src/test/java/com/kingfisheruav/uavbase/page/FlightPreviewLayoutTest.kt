package com.kingfisheruav.uavbase.page

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlightPreviewLayoutTest {
    private val instrument = DpSize(350.dp, 126.dp)

    @Test fun singleMapAndBothCameraPreviewsClearTheCenteredInstrument() {
        for (width in listOf(390.dp, 520.dp, 640.dp, 768.dp, 1024.dp)) {
            for (second in listOf(false, true)) {
                val layout = FlightPreviewLayout(width, 396.dp, false, second, instrument)
                val count = if (second) 2 else 1
                val previewLeft = width - (layout.previewWidth + FlightControlGap) * count
                val instrumentRight = (width + instrument.width) / 2
                assertTrue(previewLeft >= instrumentRight + FlightControlGap ||
                    layout.previewBottom >= instrument.height + FlightControlGap)
                val stacked = width == 390.dp || (width == 520.dp && second)
                assertEquals(if (stacked) instrument.height + FlightControlGap else FlightControlGap, layout.previewBottom)
                assertTrue(layout.previewWidth >= FlightActionHeight)
                assertTrue(layout.panelsBottomInset >= instrument.height)
                assertTrue(layout.controlsBottomInset > layout.previewHeight + layout.previewBottom)
            }
        }
    }

    @Test fun singleMapStaysInBottomRightOnController() {
        val layout = FlightPreviewLayout(768.dp, 432.dp, false, false, instrument)
        assertEquals(FlightControlGap, layout.previewBottom)
        assertEquals(instrument.height, layout.panelsBottomInset)
    }

    @Test fun bothPanelsCanCoverTheCompassAndItsTelemetryAfterDragging() {
        val width = 768.dp
        val height = 432.dp
        val start = FlightToolWidth + FlightControlGap
        val viewportWidth = width - start - FlightPanelEndInset
        val viewportHeight = height - FlightControlGap * 2
        val panels = MethanePanel.entries.toSet()
        for (second in listOf(false, true)) {
            val previews = FlightPreviewLayout(width, height, false, second, instrument)
            val layout = previews.methanePanelLayout(viewportWidth, viewportHeight, panels, 0.dp)
            val original = MethanePanelLayout(viewportWidth, viewportHeight - previews.panelsBottomInset, panels)
            assertEquals(original.positions(emptyMap(), 92.dp), layout.positions(emptyMap(), 92.dp))
            for (panel in panels) {
                val peer = panels.single { it != panel }
                // Drag over the left readouts, compass rose, then right readouts at the bottom edge.
                for (center in listOf(width / 2 - 72.dp, width / 2, width / 2 + 72.dp)) {
                    val target = DpOffset(center - start - layout.panelWidth / 2, viewportHeight - layout.heightOf(panel))
                    val placed = mapOf(peer to DpOffset.Zero)
                    assertEquals(target, layout.nearest(panel, target, placed))
                    assertEquals(target, layout.positions(placed + (panel to target), 92.dp)[panel])
                }
            }
        }
    }

    @Test fun bottomRightPreviewAndPeerStillBlockPanelsWhenTheViewportChanges() {
        val panels = MethanePanel.entries.toSet()
        for (width in listOf(390.dp, 520.dp, 768.dp)) for (second in listOf(false, true)) {
            val height = 432.dp
            val viewportWidth = width - FlightToolWidth - FlightControlGap - FlightPanelEndInset
            val viewportHeight = height - FlightControlGap * 2
            val previews = FlightPreviewLayout(width, height, false, second, instrument)
            val layout = previews.methanePanelLayout(viewportWidth, viewportHeight, panels, 120.dp)
            val previewLeft = viewportWidth + FlightPanelEndInset -
                (previews.previewWidth + FlightControlGap) * (if (second) 2 else 1)
            val previewBottom = viewportHeight + FlightControlGap - previews.previewBottom
            val positions = layout.positions(panels.associateWith { DpOffset(width, height) }, 92.dp)
            for ((panel, at) in positions) {
                assertTrue(at.x + layout.panelWidth <= viewportWidth && at.y + layout.heightOf(panel) <= viewportHeight)
                assertTrue(at.x + layout.panelWidth <= previewLeft - FlightControlGap + 0.001.dp ||
                    at.y + layout.heightOf(panel) <= previewBottom - previews.previewHeight - FlightControlGap + 0.001.dp ||
                    at.y >= previewBottom + FlightControlGap - 0.001.dp)
                assertEquals(at, layout.nearest(panel, at, positions))
            }
        }
    }

    @Test fun wideCameraControlsClearTheInstrumentEvenWhenTheMapFitsBesideIt() {
        val layout = FlightPreviewLayout(520.dp, 320.dp, false, false, instrument)
        assertEquals(FlightControlGap, layout.previewBottom)
        assertTrue(layout.controlsBottomInset < instrument.height)
        assertEquals(instrument.height + FlightControlGap, layout.cameraControlsBottomInset(108.dp))
        assertEquals(instrument.height + FlightControlGap, layout.cameraControlsBottomInset(Dp.Infinity))
        assertEquals(layout.controlsBottomInset, layout.cameraControlsBottomInset(60.dp))
    }

    @Test fun cameraControlsRetainTheirFullHeightBesideTheInstrumentOrClearStackedPreviews() {
        val wide = FlightPreviewLayout(768.dp, 432.dp, false, true, instrument)
        assertEquals(wide.controlsBottomInset, wide.cameraControlsBottomInset(108.dp))
        val narrow = FlightPreviewLayout(390.dp, 320.dp, false, true, instrument)
        assertEquals(narrow.previewBottom + narrow.previewHeight + FlightControlGap, narrow.cameraControlsBottomInset(108.dp))
    }

    @Test fun mapModeDoesNotReserveSpaceForTheCameraModesInstrument() {
        val layout = FlightPreviewLayout(640.dp, 340.dp, true, true, instrument)
        assertEquals(FlightControlGap, layout.previewBottom)
        assertEquals(layout.controlsBottomInset, layout.panelsBottomInset)
        val panels = setOf(MethanePanel.Chart)
        val chart = layout.methanePanelLayout(500.dp, 320.dp, panels, 0.dp)
        val at = chart.positions(mapOf(MethanePanel.Chart to DpOffset(0.dp, 999.dp)), 92.dp)
        assertEquals(320.dp - layout.panelsBottomInset, at.getValue(MethanePanel.Chart).y + chart.heightOf(MethanePanel.Chart))
        assertEquals(154f / 92f, layout.previewWidth.value / layout.previewHeight.value, 0.001f)
        assertTrue((layout.previewWidth + FlightControlGap) * 2 <= 640.dp / 4)
    }
}
