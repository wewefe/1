package com.kingfisheruav.uavbase.page

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlightPreviewLayoutTest {
    private val instrument = DpSize(300.dp, 126.dp)

    @Test fun singleMapAndBothCameraPreviewsClearTheBottomLeftInstrument() {
        for (width in listOf(390.dp, 520.dp, 640.dp, 768.dp, 1024.dp)) {
            for (second in listOf(false, true)) {
                val layout = FlightPreviewLayout(width, 396.dp, false, second, instrument)
                val count = if (second) 2 else 1
                val previewLeft = width - (layout.previewWidth + FlightControlGap) * count
                assertTrue(previewLeft >= instrument.width + FlightControlGap ||
                    layout.previewBottom >= instrument.height + FlightControlGap)
                if (width >= 520.dp) assertEquals(FlightControlGap, layout.previewBottom)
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

    @Test fun mapModeDoesNotReserveSpaceForTheCameraModesInstrument() {
        val layout = FlightPreviewLayout(640.dp, 340.dp, true, true, instrument)
        assertEquals(FlightControlGap, layout.previewBottom)
        assertEquals(layout.controlsBottomInset, layout.panelsBottomInset)
        assertEquals(154f / 92f, layout.previewWidth.value / layout.previewHeight.value, 0.001f)
        assertTrue((layout.previewWidth + FlightControlGap) * 2 <= 640.dp / 4)
    }
}
