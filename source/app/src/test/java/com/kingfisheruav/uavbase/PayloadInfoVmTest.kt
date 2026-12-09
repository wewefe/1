package com.kingfisheruav.uavbase

import com.dji.wpmzsdk.common.utils.kml.model.ProductType
import com.kingfisheruav.uavbase.components.gimbal.PositionManager
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import kotlinx.coroutines.test.runTest
import org.junit.Test


class PayloadInfoVmTest {
    @Test
    fun `test real position computev3`() = runTest {
        val sourceJson =
            "{\"base\":\"10488,9,102.7959260,37.7655305,100,107.6,0,0.000,1695.0,0,32,0,0,0,0,0\",\"ch4\":[2652,2652,2475,1944,1414,1060,707,353,3061,3061,3061,2856,2244,1836,1428,816,408],\"cd\":[9,9,9,9,9,9,9,9,9,9,10,10,9,10,10,9,10]}"
        val payloadDataCh4 = Ch4PayloadJsonDTO.parseFromJson(sourceJson)
        payloadDataCh4?.attitudeList = mutableListOf(0.0, 0.0, 0.0, 0.0,0.0, 10.0)
        payloadDataCh4?.dc = 1000
        computeV4(payloadDataCh4!!)
        payloadDataCh4?.dc = null
        payloadDataCh4?.baseList[4] = "100.0"
        computeV4(payloadDataCh4!!)
        println()

        payloadDataCh4?.attitudeList = mutableListOf(0.0, 0.0, 0.0, 0.0,-60.0, 0.0)
        payloadDataCh4?.dc = 1000
        computeV4(payloadDataCh4!!)
        payloadDataCh4?.dc = null
        payloadDataCh4?.baseList[4] = "100.0"
        computeV4(payloadDataCh4!!)
        println()

        payloadDataCh4?.attitudeList = mutableListOf(0.0, 0.0, 0.0, 0.0,-75.0, -10.0)
        payloadDataCh4?.dc = 1000
        computeV4(payloadDataCh4!!)
        payloadDataCh4?.dc = null
        payloadDataCh4?.baseList[4] = "100.0"
        computeV4(payloadDataCh4!!)
        println()

        payloadDataCh4?.attitudeList = mutableListOf(0.0, 0.0, 0.0, 360.0,-45.0, 10.0)
        payloadDataCh4?.dc = 1000
        computeV4(payloadDataCh4!!)
        payloadDataCh4?.dc = null
        payloadDataCh4?.baseList[4] = "100.0"
        computeV4(payloadDataCh4!!)
        println()
//        payloadDataCh4?.attitudeList = mutableListOf(0.0, 0.0, 0.0, 180.0,-45.0, 0.0)
//        payloadDataCh4?.dc = 1000
//        computeV4(payloadDataCh4!!)
//        payloadDataCh4?.dc = null
//        computeV4(payloadDataCh4!!)
//        println()
//
//        payloadDataCh4?.attitudeList = mutableListOf(0.0, 0.0, 0.0, 270.0,-45.0, 45.0)
//        payloadDataCh4?.dc = 1000
//        computeV4(payloadDataCh4!!)
//        payloadDataCh4?.dc = null
//        computeV4(payloadDataCh4!!)
//        println()
//        payloadDataCh4?.attitudeList = mutableListOf(0.0, 0.0, 0.0, 270.0,-0.0, 0.0)
//        payloadDataCh4?.dc = 1000
//        computeV4(payloadDataCh4!!)
//        payloadDataCh4?.dc = null
//        computeV4(payloadDataCh4!!)
//        println()
    }

    fun computeV4(payloadDataCh4:Ch4PayloadJsonDTO) {
        // 获得记录的距离、 云台偏航角(北东坐标系)、俯仰角
        // 距离,单位分米
        val distance = payloadDataCh4.dc

        // 飞机偏航
        val uavYaw = payloadDataCh4.attitudeList.getOrNull(0)!!
        // 飞机俯仰
        val uavPitch = payloadDataCh4.attitudeList.getOrNull(1)!!
        // 飞机翻滚
        val uavRoll = payloadDataCh4.attitudeList.getOrNull(2)!!

        // 俯仰角
        val gimbalPitch = payloadDataCh4.attitudeList.getOrNull(4)!!
        // 偏航角
        val gimbalYaw = payloadDataCh4.attitudeList.getOrNull(3)!!
        // 翻滚角度
        val gimbalRoll = payloadDataCh4.attitudeList.getOrNull(5)!!

        // 飞机位置
        val lat = payloadDataCh4.baseList.getOrNull(3)?.toDoubleOrNull()!!
        val lon = payloadDataCh4.baseList.getOrNull(2)?.toDoubleOrNull()!!
        val uavAlt = payloadDataCh4.baseList.getOrNull(4)?.toDoubleOrNull()!!
        println("sourceData uavPosition $lon,$lat  alt ${uavAlt} attitude ${payloadDataCh4.attitudeList} distance $distance")

        val result = PositionManager.toRealPositionForNED(lat, lon, uavAlt,
            gimbalYaw, gimbalPitch, gimbalRoll,
            distance?.let{ it.toDouble()/10.0})
        println("result ${result.longitude},${result.latitude},${result.altitude}}")
    }

        fun multiplyMatrix3x3V3(a: Array<DoubleArray>, b: Array<DoubleArray>): Array<DoubleArray> {
        val result = Array(3) { DoubleArray(3) }
        for (i in 0..2) {
            for (j in 0..2) {
                result[i][j] = a[i][0] * b[0][j] + a[i][1] * b[1][j] + a[i][2] * b[2][j]
            }
        }
        return result
    }
//
//    fun multiplyMatrixVector3V3(R: Array<DoubleArray>, v: DoubleArray): DoubleArray {
//        return doubleArrayOf(
//            R[0][0] * v[0] + R[0][1] * v[1] + R[0][2] * v[2],
//            R[1][0] * v[0] + R[1][1] * v[1] + R[1][2] * v[2],
//            R[2][0] * v[0] + R[2][1] * v[1] + R[2][2] * v[2]
//        )
//    }
//
//    // ----------------------------
//// 标准 body(FRD) -> world(NED) 旋转矩阵 (ZYX)
//// ----------------------------
//
//    fun bodyToNEDRotationV3(roll: Double, pitch: Double, yaw: Double): Array<DoubleArray> {
//        val cr = cos(roll); val sr = sin(roll)
//        val cp = cos(pitch); val sp = sin(pitch)
//        val cy = cos(yaw); val sy = sin(yaw)
//
//        return arrayOf(
//            doubleArrayOf(cy * cp, cy * sp * sr - sy * cr, cy * sp * cr + sy * sr),
//            doubleArrayOf(sy * cp, sy * sp * sr + cy * cr, sy * sp * cr - cy * sr),
//            doubleArrayOf(-sp,     cp * sr,                  cp * cr)
//        )
//    }
//
//    // ----------------------------
//// NED -> ENU 转换矩阵
//// [E]   [0 1 0] [N]
//// [N] = [1 0 0] [E]
//// [U]   [0 0 -1] [D]
//// ----------------------------
//
//    val NED_TO_ENU = arrayOf(
//        doubleArrayOf(0.0, 1.0, 0.0),
//        doubleArrayOf(1.0, 0.0, 0.0),
//        doubleArrayOf(0.0, 0.0, -1.0)
//    )
//
//    // ----------------------------
//// 将 NED 语义的欧拉角转换为 body(FRD) -> world(ENU) 的旋转矩阵
//// ----------------------------
//
//    fun eulerNedToEnuRotationMatrixV3(rollDeg: Double, pitchDeg: Double, yawDeg: Double): Array<DoubleArray> {
//        val roll = Math.toRadians(rollDeg)
//        val pitch = Math.toRadians(pitchDeg)
//        val yaw = Math.toRadians(yawDeg)
//
//        // ned -> frd的矩阵
//        val R_ned_to_frd = bodyToNEDRotationV3(roll, pitch, yaw)
//        // 转置 → R_frd_to_ned: 将 FRD 向量转到 NED
//        val R_frd_to_ned = arrayOf(
//            doubleArrayOf(R_ned_to_frd[0][0], R_ned_to_frd[1][0], R_ned_to_frd[2][0]),
//            doubleArrayOf(R_ned_to_frd[0][1], R_ned_to_frd[1][1], R_ned_to_frd[2][1]),
//            doubleArrayOf(R_ned_to_frd[0][2], R_ned_to_frd[1][2], R_ned_to_frd[2][2])
//        )
//        return multiplyMatrix3x3V3(NED_TO_ENU, R_frd_to_ned)
//    }
//
//    // 构建从子坐标系（云台）到父坐标系（UAV 机体）的旋转矩阵
//// 假设欧拉角顺序为 ZYX（yaw-pitch-roll），且角度为右手系
//    fun relativeRotationZYXV3(rollDeg: Double, pitchDeg: Double, yawDeg: Double): Array<DoubleArray> {
//        val roll = Math.toRadians(rollDeg)
//        val pitch = Math.toRadians(pitchDeg)
//        val yaw = Math.toRadians(yawDeg)
//
//        val cr = cos(roll); val sr = sin(roll)
//        val cp = cos(pitch); val sp = sin(pitch)
//        val cy = cos(yaw); val sy = sin(yaw)
//
//        // R = R_z(yaw) * R_y(pitch) * R_x(roll)
//        // 这是将 "子系向量" 旋转到 "父系" 的矩阵（主动旋转）
//        return arrayOf(
//            doubleArrayOf(cy * cp, cy * sp * sr - sy * cr, cy * sp * cr + sy * sr),
//            doubleArrayOf(sy * cp, sy * sp * sr + cy * cr, sy * sp * cr - cy * sr),
//            doubleArrayOf(-sp,     cp * sr,                  cp * cr)
//        )
//    }
//    fun computeV3(payloadDataCh4:Ch4PayloadJsonDTO) {
//        // 获得记录的距离、 云台偏航角(北东坐标系)、俯仰角
//        // 距离,单位分米
//        val distance = payloadDataCh4.dc
//
//        // 飞机偏航
//        val uavYaw = payloadDataCh4.attitudeList.getOrNull(0)!!
//        // 飞机俯仰
//        val uavPitch = payloadDataCh4.attitudeList.getOrNull(1)!!
//        // 飞机翻滚
//        val uavRoll = payloadDataCh4.attitudeList.getOrNull(2)!!
//
//        // 俯仰角
//        val gimbalPitch = payloadDataCh4.attitudeList.getOrNull(4)!!
//        // 偏航角
//        val gimbalYaw = payloadDataCh4.attitudeList.getOrNull(3)!!
//        // 翻滚角度
//        val gimbalRoll = payloadDataCh4.attitudeList.getOrNull(5)!!
//
//        // 飞机位置
//        val lat = payloadDataCh4.baseList.getOrNull(3)?.toDoubleOrNull()!!
//        val lon = payloadDataCh4.baseList.getOrNull(2)?.toDoubleOrNull()!!
//        val uavAlt = payloadDataCh4.baseList.getOrNull(4)?.toDoubleOrNull()!!
//        println("sourceData uavPosition $lon,$lat  alt ${uavAlt} attitude ${payloadDataCh4.attitudeList} distance $distance")
//
//
//        // 1. 构建 drone -> world (ENU) 旋转矩阵（UAV 姿态来自 NED，需转换）
//        val R_drone = eulerNedToEnuRotationMatrixV3(gimbalRoll, uavPitch, uavYaw)
//
//        // 2. 构建 gimbal -> drone 旋转矩阵（云台姿态相对于机体，直接使用）
//        // 注意：这里假设云台欧拉角也是 ZYX 顺序，且相对于 FRD
//        val R_gimbal = relativeRotationZYXV3(0.0, gimbalPitch, gimbalYaw)
//        // ⚠️ 重要：虽然函数名含 "NedToEnu"，但对相对旋转，只要前后一致即可。
//        // 更严谨做法是用标准 body->parent 矩阵，但此处因云台无绝对世界系，直接用相同函数是安全的。
//
//        // 3. 总旋转：gimbal -> world (ENU)
//        val R_total = multiplyMatrix3x3V3(R_drone, R_gimbal)
//
//        // 4. 负载前向（在云台坐标系中：X 朝前）
//        val localDir = doubleArrayOf(1.0, 0.0, 0.0)
//
//        // 5. 转到世界坐标系 (ENU: [East, North, Up])
//        val worldDir = multiplyMatrixVector3V3(R_total, localDir)
//
//        // 6. 光线与地面交点（地面 Up = 0，无人机在 Up = uavAlt）
//        val upComponent = worldDir[2] // ENU 的 Z = Up
//        if (Math.abs(upComponent) < 1e-9) return // 平行于地面
//
//        val t = -uavAlt / upComponent
//        if (t <= 0) return // 指向天空
//
//        // 7. 计算水平位移（ENU）
//        val dEast = t * worldDir[0]
//        val dNorth = t * worldDir[1]
//
//        // 8. 地理偏移
//        payloadDataCh4.realLat =GeoUtils.offsetLat(lat, dNorth)
//        payloadDataCh4.realLon = GeoUtils.offsetLng(lon, lat, dEast)
//
//        // 两个的距离
//        val pointDistance = GeoUtils.distanceMeter(GeoLngLatDTO(lon, lat),
//            GeoLngLatDTO(payloadDataCh4.realLon!!, payloadDataCh4.realLat!!))
//
//        val latDis = BigDecimal(Math.abs(payloadDataCh4.realLat!! - lat)).setScale(6, RoundingMode.HALF_UP).toString()
//        val lonDis = BigDecimal(Math.abs(payloadDataCh4.realLon!! - lon)).setScale(6, RoundingMode.HALF_UP).toString()
//        println("realPosition ${payloadDataCh4.realLon},${payloadDataCh4.realLat} pointDistance $pointDistance " +
//                " ${latDis} ${lonDis}")
//
//
//        // 通过距离计算
//        val t2 = distance!!/10
//        payloadDataCh4.realLat =GeoUtils.offsetLat(lat, t2)
//        payloadDataCh4.realLon = GeoUtils.offsetLng(lon, lat, t2)
//        val targetHeight = uavAlt + t2 * worldDir[2]
//        // 两个的距离
//        val pointDistance2 = GeoUtils.distanceMeter(GeoLngLatDTO(lon, lat),
//            GeoLngLatDTO(payloadDataCh4.realLon!!, payloadDataCh4.realLat!!))
//
//        val latDis2 = BigDecimal(Math.abs(payloadDataCh4.realLat!! - lat)).setScale(6, RoundingMode.HALF_UP).toString()
//        val lonDis2 = BigDecimal(Math.abs(payloadDataCh4.realLon!! - lon)).setScale(6, RoundingMode.HALF_UP).toString()
//        println("realPosition with distance  ${payloadDataCh4.realLon},${payloadDataCh4.realLat},$targetHeight pointDistance $pointDistance2 " +
//                " ${latDis2} ${lonDis2}")
//    }
//
//        // 将角度转弧度
//    fun deg2rad(deg: Double) = deg * PI / 180.0
//    @Test
//    fun `test real position computev2`() = runTest {
//        val sourceJson = "{\"base\":\"10488,9,102.7959260,37.7655305,100,107.6,0,0.000,1695.0,0,32,0,0,0,0,0\",\"ch4\":[2652,2652,2475,1944,1414,1060,707,353,3061,3061,3061,2856,2244,1836,1428,816,408],\"cd\":[9,9,9,9,9,9,9,9,9,9,10,10,9,10,10,9,10]}"
//        val payloadDataCh4 = Ch4PayloadJsonDTO.parseFromJson(sourceJson)
//        payloadDataCh4?.attitudeList = mutableListOf(0.0,0.0,0.0,0.0,-45.0,0.0)
//        payloadDataCh4?.dc = 1000
//        computeV2(payloadDataCh4!!)
//
//        println("\n")
//        payloadDataCh4?.attitudeList = mutableListOf(0.0,0.0,0.0,0.0,-45.0,45.0)
//        computeV2(payloadDataCh4!!)
//        println("\n")
//        payloadDataCh4?.attitudeList = mutableListOf(0.0,45.0,0.0,0.0,-90.0,45.0)
//        computeV2(payloadDataCh4!!)
//        println("\n")
//        payloadDataCh4?.attitudeList = mutableListOf(0.0,0.0,0.0,45.0,-10.0,0.0)
//        computeV2(payloadDataCh4!!)
//        println("\n")
//        payloadDataCh4?.attitudeList = mutableListOf(0.0,0.0,0.0,0.0,0.0,0.0)
//        computeV2(payloadDataCh4!!)
//        println("\n")
////        payloadDataCh4?.attitudeList = mutableListOf(0.0,-45.0,0.0,0.0,0.0,0.0)
////        computeV2(payloadDataCh4!!)
//    }
//
//    fun computeV2(payloadDataCh4:Ch4PayloadJsonDTO) {
//        // 获得记录的距离、 云台偏航角(北东坐标系)、俯仰角
//        // 距离,单位分米
//        val distance = payloadDataCh4.dc
//
//        // 飞机偏航
//        val uavYaw = payloadDataCh4.attitudeList.getOrNull(0)
//        // 飞机俯仰
//        val uavPitch = payloadDataCh4.attitudeList.getOrNull(1)
//        // 飞机翻滚
//        val uavRoll = payloadDataCh4.attitudeList.getOrNull(2)
//
//        // 俯仰角
//        val gimbalPitch = payloadDataCh4.attitudeList.getOrNull(4)
//        // 偏航角
//        val gimbalYaw = payloadDataCh4.attitudeList.getOrNull(3)
//        // 翻滚角度
//        val gimbalRoll = payloadDataCh4.attitudeList.getOrNull(5)
//
//        // 飞机位置
//        val lat = payloadDataCh4.baseList.getOrNull(3)?.toDoubleOrNull()!!
//        val lon = payloadDataCh4.baseList.getOrNull(2)?.toDoubleOrNull()!!
//        val uavALt = payloadDataCh4.baseList.getOrNull(4)?.toDoubleOrNull()!!
//        println("sourceData uavPosition $lon,$lat  alt ${uavALt} attitude ${payloadDataCh4.attitudeList} distance $distance")
//
//// 1. 无人机姿态（世界 → 机体）
//
//    }
//
//    @Test
//    fun `test real position compute`() = runTest {
//        val sourceJson = "{\"base\":\"10488,9,102.7959260,37.7655305,100,107.6,0,0.000,1695.0,0,32,0,0,0,0,0\",\"ch4\":[2652,2652,2475,1944,1414,1060,707,353,3061,3061,3061,2856,2244,1836,1428,816,408],\"cd\":[9,9,9,9,9,9,9,9,9,9,10,10,9,10,10,9,10]}"
//        val payloadDataCh4 = Ch4PayloadJsonDTO.parseFromJson(sourceJson)
//        payloadDataCh4?.attitudeList = mutableListOf(0.0,0.0,0.0,0.0,-45.0,0.0)
//        payloadDataCh4?.dc = 1000
//
//        compute(payloadDataCh4!!)
////        println("\n")
////        payloadDataCh4?.attitudeList = mutableListOf(0.0,0.0,0.0,0.0,-89.0,89.0)
////        compute(payloadDataCh4!!)
////        println("\n")
////        payloadDataCh4?.attitudeList = mutableListOf(0.0,0.0,0.0,0.0,-45.0,-30.0)
////        compute(payloadDataCh4!!)
////        println("\n")
////        payloadDataCh4?.attitudeList = mutableListOf(0.0,0.0,0.0,45.0,0.0,0.0)
////        compute(payloadDataCh4!!)
////        println("\n")
////        payloadDataCh4?.attitudeList = mutableListOf(0.0,45.0,0.0,0.0,0.0,0.0)
////        compute(payloadDataCh4!!)
////        println("\n")
////        payloadDataCh4?.attitudeList = mutableListOf(0.0,-45.0,0.0,0.0,0.0,0.0)
////        compute(payloadDataCh4!!)
//
//    }
//
//    fun compute(payloadDataCh4:Ch4PayloadJsonDTO) {
//        // 获得记录的距离、 云台偏航角(北东坐标系)、俯仰角
//        // 距离,单位分米
//        val distance = payloadDataCh4.dc
//
//        // 飞机偏航
//        val uavYaw = payloadDataCh4.attitudeList.getOrNull(0)
//        // 飞机俯仰
//        val uavPitch = payloadDataCh4.attitudeList.getOrNull(1)
//        // 飞机翻滚
//        val uavRoll = payloadDataCh4.attitudeList.getOrNull(2)
//
//        // 俯仰角
//        val gimbalPitch = payloadDataCh4.attitudeList.getOrNull(4)
//        // 偏航角
//        val gimbalYaw = payloadDataCh4.attitudeList.getOrNull(3)
//        // 翻滚角度
//        val gimbalRoll = payloadDataCh4.attitudeList.getOrNull(5)
//
//        // 飞机位置
//        val lat = payloadDataCh4.baseList.getOrNull(3)?.toDoubleOrNull()!!
//        val lon = payloadDataCh4.baseList.getOrNull(2)?.toDoubleOrNull()!!
//        val uavALt = payloadDataCh4.baseList.getOrNull(4)?.toDoubleOrNull()!!
//        println("sourceData uavPosition $lon,$lat  alt ${uavALt} attitude ${payloadDataCh4.attitudeList} distance $distance")
//
//
//        // 1️⃣ 无人机世界姿态旋转矩阵 (世界 → 机体)
//        val R_drone = eulerToRotationMatrixZYX(
//            roll = deg2rad(uavRoll!!),
//            pitch = deg2rad(uavPitch!!),
//            yaw = deg2rad(uavYaw!!)
//        )
//
//        // 2️⃣ 云台相对机体姿态旋转矩阵 (机体 → 云台)
//        val R_gimbal = eulerToRotationMatrixZYX(
//            roll = deg2rad(gimbalRoll!!),
//            pitch = deg2rad(gimbalPitch!!),
//            yaw = deg2rad(gimbalYaw!!)
//        )
//
//
//        // 3️⃣ 总旋转矩阵：世界 → 云台
//        val R_total = multiplyMatrix(R_drone, R_gimbal)
//
//        // 4️⃣ 云台坐标系下指向地面方向
//        val localDir = doubleArrayOf(1.0, 0.0, 0.0) // Z 轴向下
//
//        // 5️⃣ 转换到世界坐标系
//        val worldDir = multiplyMatrixVector(R_total, localDir)
//
//
////        worldDir[2] = -worldDir[2]
//        //射线起点
//        if (Math.abs(worldDir[2]) < 1e-9) {
//            return
//        }
//        val t = uavALt / worldDir[2]
//        if (t < 0) {
//            return
//        }
//        payloadDataCh4.realLat =GeoUtils.offsetLat(lat, t * worldDir[0])
//        payloadDataCh4.realLon = GeoUtils.offsetLng(lon, lat, t * worldDir[1])
//
//
//        // 两个的距离
//        val pointDistance = GeoUtils.distanceMeter(GeoLngLatDTO(lon, lat),
//            GeoLngLatDTO(payloadDataCh4.realLon!!, payloadDataCh4.realLat!!))
//
//        val latDis = BigDecimal(Math.abs(payloadDataCh4.realLat!! - lat)).setScale(6, RoundingMode.HALF_UP).toString()
//        val lonDis = BigDecimal(Math.abs(payloadDataCh4.realLon!! - lon)).setScale(6, RoundingMode.HALF_UP).toString()
//        println("realPosition ${payloadDataCh4.realLon},${payloadDataCh4.realLat} pointDistance $pointDistance " +
//                " ${latDis} ${lonDis}")
//
//
//        // 通过距离计算
//        val t2 = distance!!/10
//        payloadDataCh4.realLat =GeoUtils.offsetLat(lat, t2 * worldDir[0])
//        payloadDataCh4.realLon = GeoUtils.offsetLng(lon, lat, t2* worldDir[1])
//        val targetHeight = uavALt + t2 * worldDir[2]
//        // 两个的距离
//        val pointDistance2 = GeoUtils.distanceMeter(GeoLngLatDTO(lon, lat),
//            GeoLngLatDTO(payloadDataCh4.realLon!!, payloadDataCh4.realLat!!))
//
//        val latDis2 = BigDecimal(Math.abs(payloadDataCh4.realLat!! - lat)).setScale(6, RoundingMode.HALF_UP).toString()
//        val lonDis2 = BigDecimal(Math.abs(payloadDataCh4.realLon!! - lon)).setScale(6, RoundingMode.HALF_UP).toString()
//        println("realPosition with distance  ${payloadDataCh4.realLon},${payloadDataCh4.realLat},$targetHeight pointDistance $pointDistance2 " +
//                " ${latDis2} ${lonDis2}")
//    }
//
//    /**
//     * 旋转矩阵(yaw pitch roll  zyx)
//     */
//    fun eulerToRotationMatrixZYX(roll: Double, pitch: Double, yaw: Double): Array<DoubleArray>  {
//        val cr = cos(roll)
//        val sr = sin(roll)
//        val cp = cos(pitch)
//        val sp = sin(pitch)
//        val cy = cos(yaw)
//        val sy = sin(yaw)
//
//        // 旋转矩阵 R = Rz(yaw) * Ry(pitch) * Rx(roll)
//        // 对向量 v_world = R * v_local
////        return arrayOf(
////            doubleArrayOf(cy * cp, cy * sp * sr - sy * cr, cy * sp * cr + sy * sr),
////            doubleArrayOf(sy * cp, sy * sp * sr + cy * cr, sy * sp * cr - cy * sr),
////            doubleArrayOf(-sp, cp * sr, cp * cr)
////        )
//        // R = Rz(yaw) * Ry(roll) * Rx(pitch)
////        return arrayOf(
////            doubleArrayOf(cy*cr, cy*sr*sp - sy*cp, cy*sr*cp + sy*sp),
////            doubleArrayOf(sy*cr, sy*sr*sp + cy*cp, sy*sr*cp - cy*sp),
////            doubleArrayOf(-sr, cr*sp, cr*cp)
////        )
////        return arrayOf(
////            doubleArrayOf(cy*cr - sy*sp*sr, -cy*sr - sy*sp*cr, -sy*cp),
////            doubleArrayOf(sy*cr + cy*sp*sr, -sy*sr + cy*sp*cr, cy*cp),
////            doubleArrayOf(cp*sr, cp*cr, -sp)
////        )
////        return arrayOf(
////            doubleArrayOf(cy*cp, cy*sp*sr - sy*cr, cy*sp*cr + sy*sr),
////            doubleArrayOf(sy*cp, sy*sp*sr + cy*cr, sy*sp*cr - cy*sr),
////            doubleArrayOf(-sp, cp*sr, cp*cr)
////        )
//
////        val cr = cos(roll)
////        val sr = sin(roll)
////        val cp = cos(pitch)
////        val sp = sin(pitch)
////        val cy = cos(yaw)
////        val sy = sin(yaw)
//
//        return arrayOf(
//            doubleArrayOf(cy*cp + sy*sr*sp,  sy*cr*sp - cy*sr,  sy*cp),
//            doubleArrayOf(sr*sp,             cr*cp,            -sp  ),
//            doubleArrayOf(-sy*cp + cy*sr*sp, cy*cr*sp + sy*sr,  cy*cp)
//        )
////        // R = Rz(yaw) × Rx(roll) × Ry(pitch)
////        return arrayOf(
////            // 第一行
////            doubleArrayOf(
////                cy * cp + sy * sp * sr,
////                sy * sp * cr - cy * sr,
////                sy * cp
////            ),
////            // 第二行
////            doubleArrayOf(
////                sr * sp,
////                cr * cp,
////                -sp
////            ),
////            // 第三行
////            doubleArrayOf(
////                -sy * cp + cy * sp * sr,
////                cy * sp * cr + sy * sr,
////                cy * cp
////            )
////        )
//    }
//
//    // 矩阵 × 矩阵
//    fun multiplyMatrix(a: Array<DoubleArray>, b: Array<DoubleArray>): Array<DoubleArray> {
//        val result = Array(3) { DoubleArray(3) }
//        for (i in 0..2) for (j in 0..2) for (k in 0..2) {
//            result[i][j] += a[i][k] * b[k][j]
//        }
//        return result
//    }
//
//    // 矩阵 × 向量
//    fun multiplyMatrixVector(m: Array<DoubleArray>, v: DoubleArray): DoubleArray {
//        return doubleArrayOf(
//            m[0][0] * v[0] + m[0][1] * v[1] + m[0][2] * v[2],
//            m[1][0] * v[0] + m[1][1] * v[1] + m[1][2] * v[2],
//            m[2][0] * v[0] + m[2][1] * v[1] + m[2][2] * v[2]
//        )
//    }


}