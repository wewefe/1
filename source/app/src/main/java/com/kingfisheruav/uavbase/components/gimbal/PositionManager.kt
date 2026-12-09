package com.kingfisheruav.uavbase.components.gimbal

import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.GeoUtils
import dji.v5.ux.mapkit.core.models.DJILatLng
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * 位置管理类（处理位置转换为实际位置）
 */
object PositionManager {

    /**
     * 转换为实际位置(使用三角函数计算，基于基础ned坐标角度)
     * @param uavLat uav的纬度
     * @param uavLng uav的经度
     * @param uavAlt uav的高度
     * @param yaw gimbalNED方向角  ned
     * @param pitch gimbal的俯仰角,- 向下， +向上 ned
     * @param rollAsOffset gimbal翻滚角，-指向左， + 指向右 ned
     * @param targetDistance 负载测量的目标距离（如果有则使用）
     **/
    fun toRealPositionForNED(uavLat:Double, uavLng:Double, uavAlt:Double, yaw:Double, pitch:Double,
                       rollAsOffset:Double, targetDistance:Double? = null): DJILatLng {
        // 默认返回数据（原始经纬度）
        val result = DJILatLng(uavLat, uavLng, uavAlt)
        if (targetDistance == null && uavAlt <= 0) {
            return result
        }
        // 俯仰角度,不超过-45度，如果超过，则定义为当前经纬度
        if (pitch >= -45.0 ) {
            return result
        }

        val pitchRad = Math.toRadians(-pitch)   // -向下
        val rollRad = Math.toRadians(rollAsOffset)
        val yawRad = Math.toRadians(yaw)

        // 负载垂直高度
        val verticalDistance  = targetDistance?.let { it * sin(pitchRad) } ?: uavAlt

        // 2️⃣ 主方向水平偏移
        val horizontalPitch = verticalDistance / tan(pitchRad)

        // 3️⃣ 横向偏移（roll影响）
        val horizontalRoll = verticalDistance * tan(rollRad)

        // 4️⃣ 按 yaw 旋转到 NED
        val north = horizontalPitch * cos(yawRad) - horizontalRoll * sin(yawRad)
        val east = horizontalPitch * sin(yawRad) + horizontalRoll * cos(yawRad)

        result.latitude = GeoUtils.offsetLat(uavLat, north)
        result.longitude = GeoUtils.offsetLng(uavLng, uavLat, east)
        result.altitude = uavAlt - verticalDistance
        return result

//        val alpha = Math.toRadians(-pitch)
//        val delta = Math.toRadians(rollAsOffset)
//        val psi = Math.toRadians(yaw)
//        // 通过俯仰计算，原点到地面的水平距离
//        val verticalDistanceDown = targetDistance?.let { it * sin(alpha) } ?: uavAlt
//
//
//        // Step 1: 主视线到地面的水平距离
////        val L = verticalDistanceDown / tan(alpha)
//        // 水平距离考虑 roll
//        val L = verticalDistanceDown / (cos(delta) * tan(alpha))
//        // Step 2: 横向偏移距离（在地面切平面上）
//        val d = L * tan(delta)  // 注意：tan(delta) 可正可负
//
//        // Step 3: 分解为主方向 + 右侧方向
//        val cosPsi = cos(psi)
//        val sinPsi = sin(psi)

//        val north = L * cosPsi + d * sinPsi
//        val east  = L * sinPsi - d * cosPsi
//        result.latitude = GeoUtils.offsetLat(uavLat, north)
//        result.longitude = GeoUtils.offsetLng(uavLng, uavLat, east)
//        result.altitude = uavAlt - verticalDistanceDown
//        return result

//        // 3. 通过 roll 修正水平分量
//        val dx = L * cos(delta) // 沿 pitch 主方向的水平分量
//        val dy = L * sin(delta) // 左右偏移分量
//
//        // 4. 转换为北向(East/North)坐标
//        val north = dx * cos(psi) + dy * sin(psi)
//        val east = dx * sin(psi) - dy * cos(psi)
//
//        // 5. 转换为经纬度
//        result.latitude = GeoUtils.offsetLat(uavLat, north)
//        result.longitude = GeoUtils.offsetLng(uavLng, uavLat, east)
//        result.altitude = uavAlt - verticalDistanceDown
//        return result
    }
}

