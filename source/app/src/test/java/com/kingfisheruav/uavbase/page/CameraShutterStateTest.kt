package com.kingfisheruav.uavbase.page

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CameraShutterStateTest {
    private val idle = CameraShutterState()

    @Test fun selectingEitherToolInItsCurrentModeOnlyRevealsTheShutter() {
        for (tool in CameraTool.values()) {
            val selected = idle.press(tool, shutterWasVisible = false, modeReady = true, recording = false, enabled = true)
            assertEquals(tool, selected.selected)
            assertNull(selected.pending)
            assertEquals(selected, selected.press(tool, false, true, false, true))
            val capture = selected.press(tool, true, true, false, true)
            assertEquals(if (tool == CameraTool.PHOTO) ShutterCommand.TAKE_PHOTO else ShutterCommand.START_RECORDING, capture.pending)
            assertEquals(capture, capture.press(tool, true, true, false, true))
            assertEquals(idle, capture.complete(true))
        }
    }

    @Test fun modeChangeNeverCapturesAndTheOtherToolReplacesTheSelection() {
        val photo = idle.press(CameraTool.PHOTO, false, true, false, true)
        val switching = photo.press(CameraTool.VIDEO, false, false, false, true)
        assertEquals(ShutterCommand.VIDEO_MODE, switching.pending)
        assertEquals(switching, switching.press(CameraTool.VIDEO, true, false, false, true))
        assertEquals(idle, switching.complete(false))
        val ready = switching.complete(true)
        assertEquals(CameraShutterState(CameraTool.VIDEO), ready)
        assertNull(ready.press(CameraTool.VIDEO, true, true, false, false).pending)
        val start = ready.press(CameraTool.VIDEO, true, true, false, true)
        assertEquals(ShutterCommand.START_RECORDING, start.pending)
        assertEquals(ready, start.complete(false))
    }

    @Test fun recordingFromAnySourceCanBeStoppedUsingTheVisibleStopButton() {
        assertEquals(idle, idle.press(CameraTool.VIDEO, false, true, true, true))
        val stop = idle.press(CameraTool.VIDEO, true, true, true, true)
        assertEquals(ShutterCommand.STOP_RECORDING, stop.pending)
        assertEquals(stop, stop.press(CameraTool.VIDEO, true, true, true, true))
        assertEquals(idle, stop.complete(true))
    }

    @Test fun supportedPhotoDuringRecordingStillRequiresTwoTaps() {
        assertEquals(idle, idle.press(CameraTool.PHOTO, false, false, true, false))
        val armed = idle.press(CameraTool.PHOTO, false, true, true, true)
        assertEquals(CameraShutterState(CameraTool.PHOTO), armed)
        assertEquals(ShutterCommand.TAKE_PHOTO, armed.press(CameraTool.PHOTO, true, true, true, true).pending)
    }
}
