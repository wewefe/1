package com.kingfisheruav.uavbase.models.dto

import android.location.Location
import com.dji.wpmzsdk.common.data.KMZInfo
import com.dji.wpmzsdk.common.utils.kml.data.MissionImportHeightMode
import dji.sdk.wpmz.value.mission.WaylineActionType
import dji.sdk.wpmz.value.mission.WaylineLocationCoordinate2D
import java.io.File

data class WaylineDTO(
    // 航线id
    var waylineID: String,
    // 航线名称
    var waylineName: String,
    // 航线类型:point/waypoint 航点航线  mapping2d:建图航拍 mapping3d:倾斜摄影 mappingStrip:航带飞行
    var waylineType:String = "point",
    // 航线飞行距离：m
    var waylineDistance: Int = 0,
    // 航线飞行时间：s
    var waylineExecTime: Int = 0,
    // 无人机类型
    var uavType:String = "M300 RTK",
    // 负载类型
    var payloadType:String? = null,
    // 文件标识
    var objectKey: String? = null,
    // 创建时间
    var createTime: String? = null,
    var updateTime: String? = null,
    // 更新时间
    var favorited:Boolean = false,

    // 本地文件路径
    var localFile:String? = null,
    // 航线kmzInfo
    var kmzInfo:KMZInfo? = null,
    // 航点数量
    var waylinePointNum:Int = 0,
    // 航线高度模式
    var waylineHighMode:String?="",

    var routeMd5: String? = null,
    var remark: String? = null,
    var flightTime: String? = null,
    var flightMileage: String? = null,
    var kmlInfo: String? = null,

    // 航线来源：1.创建航线 2.导入航线
    var waylineSource:Int? = 1,

    // 航线导入临时文件
    var waylineParseTempFile: File? = null,

    // 导入航线高度模式(如果导入高度模式不为空，优先使用这个)
    var waylineImportHighMode: MissionImportHeightMode? = null,
)

/**
 * 从航线kmzInfo中解析航线长度、航线时间、航点数据等信息
 */
fun parseKmzInfo(waylineDTO:WaylineDTO?) {
    if (waylineDTO == null || waylineDTO.kmzInfo == null) {
        return;
    }

    // 单位米
    var waylineDistance:Double = 0.0
    // 航点数
    var waylinePointNum:Int = 0
    // 航线时间
    var waylineTime:Double = 0.0

    var prePoint: WaylineLocationCoordinate2D? = null
    var waylineSpeed:Double = 10.0
    waylineDTO.kmzInfo.let { kmz ->
        kmz?.waylineMissionConfigParseInfo?.let {
            waylineSpeed = it.config.globalTransitionalSpeed
        }
        kmz?.waylineWaylinesParseInfo.let {
            it?.waylines?.forEach { v ->
                // 默认只有一个航线，所以判断当前航线的全局航线飞行速度
                waylineSpeed = v.autoFlightSpeed
                v.waypoints.forEach { vp ->
                    if (prePoint != null) {
                        // 计算两点间的距离
                        val results = FloatArray(1)
                        Location.distanceBetween(prePoint!!.latitude, prePoint!!.longitude,
                            vp.location.latitude, vp.location.longitude, results)
                        waylineDistance += results[0]
                    }
                    prePoint = vp.location
                    // 航点损耗，默认3秒
                    waylineTime += 3
                    waylinePointNum++
                }
                v.actionGroups.forEach { vg ->
                    vg.actions.forEach { va ->
                        // 不同动作类型估算时间
                        when(va.actionType) {
                            WaylineActionType.HOVER -> {
                                waylineTime += va.aircraftHoverParam.hoverTime
                            }
                            WaylineActionType.ROTATE_YAW -> {
                                waylineTime += 3
                            }
                            else -> {
                            }
                        }
                    }
                }
            }
            // 解析航线长度
            // 解析航点数
            // 解析航线预计时间
        }
    }
    // 计算距离和时间的商
    waylineTime += waylineDistance / (if(waylineSpeed <= 0) 10.0 else waylineSpeed)

    waylineDTO.waylineDistance = waylineDistance.toInt()
    waylineDTO.waylinePointNum = waylinePointNum
    waylineDTO.waylineExecTime = waylineTime.toInt()
}
