package com.kingfisheruav.uavbase.utils

import dji.sdk.keyvalue.value.common.ComponentIndexType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CloudCameraIndexTest {
    @Test
    fun `应将飞机FPV转换为云平台相机索引`() {
        assertEquals("89-0-7", CloudCameraIndex.fromComponent(ComponentIndexType.FPV))
    }

    @Test
    fun `应将云平台相机索引解析为DJI相机位置`() {
        assertEquals(ComponentIndexType.LEFT_OR_MAIN, CloudCameraIndex.toComponent("89-0-0"))
        assertEquals(ComponentIndexType.FPV, CloudCameraIndex.toComponent("89-0-7"))
    }

    @Test
    fun `无效云平台相机索引不应误解析`() {
        assertNull(CloudCameraIndex.toComponent("89-0-9"))
        assertNull(CloudCameraIndex.toComponent("abc"))
    }

    @Test
    fun `主动探测相机位置应覆盖M350常见位置`() {
        assertEquals(
            listOf(
                ComponentIndexType.FPV,
                ComponentIndexType.LEFT_OR_MAIN,
                ComponentIndexType.RIGHT,
                ComponentIndexType.UP,
                ComponentIndexType.UP_TYPE_C,
                ComponentIndexType.PORT_1,
                ComponentIndexType.PORT_2,
                ComponentIndexType.PORT_3,
                ComponentIndexType.PORT_4
            ),
            CloudCameraIndex.probeIndexes
        )
    }

    @Test
    fun `合并可用相机时只加入真实连接相机并去重排序`() {
        val merged = CloudCameraIndex.mergeAvailableCameras(
            callbackIndexes = listOf(ComponentIndexType.RIGHT, ComponentIndexType.UNKNOWN),
            connectionState = {
                when (it) {
                    ComponentIndexType.FPV,
                    ComponentIndexType.RIGHT,
                    ComponentIndexType.PORT_1 -> true
                    else -> null
                }
            }
        )

        assertEquals(
            listOf(
                ComponentIndexType.FPV,
                ComponentIndexType.RIGHT,
                ComponentIndexType.PORT_1
            ).sortedBy { it.value() },
            merged
        )
    }

    @Test
    fun `回调相机断开后应从可用列表移除`() {
        val merged = CloudCameraIndex.mergeAvailableCameras(
            callbackIndexes = listOf(ComponentIndexType.FPV, ComponentIndexType.RIGHT),
            connectionState = {
                when (it) {
                    ComponentIndexType.FPV -> false
                    ComponentIndexType.RIGHT -> true
                    else -> null
                }
            }
        )

        assertEquals(listOf(ComponentIndexType.RIGHT), merged)
    }
}
