package com.kingfisheruav.uavbase.utils

import dji.sdk.keyvalue.value.common.ComponentIndexType

object CloudCameraIndex {
    private const val CAMERA_INDEX_PREFIX = "89-0-"

    val probeIndexes: List<ComponentIndexType> = listOf(
        ComponentIndexType.FPV,
        ComponentIndexType.LEFT_OR_MAIN,
        ComponentIndexType.RIGHT,
        ComponentIndexType.UP,
        ComponentIndexType.UP_TYPE_C,
        ComponentIndexType.PORT_1,
        ComponentIndexType.PORT_2,
        ComponentIndexType.PORT_3,
        ComponentIndexType.PORT_4
    )

    fun fromComponent(index: ComponentIndexType): String? {
        return positionIndex(index)?.let { "$CAMERA_INDEX_PREFIX$it" }
    }

    fun toComponent(cloudIndex: String): ComponentIndexType? {
        if (!cloudIndex.startsWith(CAMERA_INDEX_PREFIX)) {
            return null
        }
        return when (cloudIndex.removePrefix(CAMERA_INDEX_PREFIX).toIntOrNull()) {
            0 -> ComponentIndexType.LEFT_OR_MAIN
            1 -> ComponentIndexType.RIGHT
            2 -> ComponentIndexType.UP
            3 -> ComponentIndexType.UP_TYPE_C
            7 -> ComponentIndexType.FPV
            else -> null
        }
    }

    fun mergeAvailableCameras(
        callbackIndexes: List<ComponentIndexType>,
        connectionState: (ComponentIndexType) -> Boolean?
    ): List<ComponentIndexType> {
        val callbackAvailable = callbackIndexes
            .filter { it != ComponentIndexType.UNKNOWN }
            .filter { connectionState(it) != false }
        val snapshotAvailable = probeIndexes.filter { connectionState(it) == true }
        return (callbackAvailable + snapshotAvailable)
            .distinct()
            .sortedBy { it.value() }
    }

    private fun positionIndex(index: ComponentIndexType): Int? {
        return when (index) {
            ComponentIndexType.LEFT_OR_MAIN,
            ComponentIndexType.PORT_1 -> 0
            ComponentIndexType.RIGHT,
            ComponentIndexType.PORT_2 -> 1
            ComponentIndexType.UP,
            ComponentIndexType.PORT_3 -> 2
            ComponentIndexType.UP_TYPE_C,
            ComponentIndexType.PORT_4 -> 3
            ComponentIndexType.FPV -> 7
            else -> null
        }
    }
}
