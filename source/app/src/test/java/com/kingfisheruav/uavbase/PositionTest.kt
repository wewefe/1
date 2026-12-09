package com.kingfisheruav.uavbase

import com.kingfisheruav.uavbase.components.gimbal.PositionManager
import com.kingfisheruav.uavbase.utils.AppLog
import org.junit.Test

class PositionTest {
    @Test
    fun testPositionManager() {
        val lat = 41.286446
        val lon = 123.204378
        val alt = 100.0

        // ===== 2. 云台姿态序列（来自你给的数据）=====
//        val gimbalStates = listOf(
//            Triple(-160.8, -1.0, -85.5),
//            Triple(-160.8, -0.5, -85.4),
//            Triple(-160.8,  0.0, -85.3),
//            Triple(-160.8,  0.5, -85.4),
//            Triple(-160.8,  1.3, -85.6),
//            Triple(-160.8,  2.0, -85.9),
//            Triple(-160.9,  2.7, -86.3),
//            Triple(-160.9,  3.3, -86.9),
//            Triple(-160.9,  3.8, -87.5),
//            Triple(-160.9,  4.2, -88.3),
//            Triple(-160.9,  4.5, -89.1),
//            Triple(-160.9,  4.6, -89.9),
//            Triple(-160.9,  4.6, -90.8),
//            Triple(-160.9,  4.5, -91.6),
//            Triple(-160.9,  4.2, -92.3),
//            Triple(-160.9,  3.8, -93.0),
//            Triple(-160.9,  3.3, -93.6),
//            Triple(-160.8,  2.7, -94.1),
//            Triple(-160.9,  2.1, -94.5),
//            Triple(-160.9,  1.4, -94.8)
//        )

        val gimbalStates = listOf(
            Triple(-160.8, 0.0, -80.0),
            Triple(-160.8, -10.0, -45.0),
            Triple(-160.8,  10.0, -45.0),
            Triple(-160.8,  0.0, -95.0),
        )

        gimbalStates.forEachIndexed { index, (yaw, roll, pitch) ->
            val result =         PositionManager.toRealPositionForNED(lat, lon, alt, yaw, pitch, roll)
            println("$index,$yaw,$roll,$pitch,${result.latitude},${result.longitude}")
        }
    }
}