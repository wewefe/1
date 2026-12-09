package com.kingfisheruav.uavbase.page

internal enum class CameraTool { PHOTO, VIDEO }
internal enum class ShutterCommand { PHOTO_MODE, VIDEO_MODE, TAKE_PHOTO, START_RECORDING, STOP_RECORDING }

/** Selecting a toolbar icon and pressing the shutter it reveals are separate gestures. */
internal data class CameraShutterState(
    val selected: CameraTool? = null,
    val pending: ShutterCommand? = null
) {
    fun press(
        tool: CameraTool, shutterWasVisible: Boolean, modeReady: Boolean,
        recording: Boolean, enabled: Boolean
    ): CameraShutterState {
        if (pending != null || !enabled) return this
        if (tool == CameraTool.VIDEO && recording) {
            return if (shutterWasVisible) copy(pending = ShutterCommand.STOP_RECORDING) else this
        }
        if (!modeReady) {
            val modeCommand = if (tool == CameraTool.PHOTO) ShutterCommand.PHOTO_MODE else ShutterCommand.VIDEO_MODE
            return CameraShutterState(tool, modeCommand)
        }
        if (selected != tool || !shutterWasVisible) return CameraShutterState(tool)
        val capture = if (tool == CameraTool.PHOTO) ShutterCommand.TAKE_PHOTO else ShutterCommand.START_RECORDING
        return copy(pending = capture)
    }

    fun complete(success: Boolean): CameraShutterState = when (pending) {
        ShutterCommand.PHOTO_MODE, ShutterCommand.VIDEO_MODE ->
            if (success) copy(pending = null) else CameraShutterState()
        else -> if (success) CameraShutterState() else copy(pending = null)
    }
}
