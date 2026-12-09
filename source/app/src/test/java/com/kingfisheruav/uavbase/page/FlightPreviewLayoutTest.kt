package com.kingfisheruav.uavbase.page

import androidx.compose.ui.unit.DpSize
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
        assertEquals(154f / 92f, layout.previewWidth.value / layout.previewHeight.value, 0.001f)
        assertTrue((layout.previewWidth + FlightControlGap) * 2 <= 640.dp / 4)
    }
}
