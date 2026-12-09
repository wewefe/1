package com.kingfisheruav.uavbase.models.dto

import com.kingfisheruav.uavbase.models.enums.MissionTypeEnum
import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.wpmz.value.mission.WaylineActionInfo
import dji.sdk.wpmz.value.mission.WaylineAltitudeMode
import dji.sdk.wpmz.value.mission.WaylineFinishedAction
import dji.sdk.wpmz.value.mission.WaylineWaypointPitchMode
import dji.sdk.wpmz.value.mission.WaylineWaypointTurnMode
import dji.sdk.wpmz.value.mission.WaylineWaypointYawMode
import dji.sdk.wpmz.value.mission.WaylineWaypointYawPathMode
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.mapkit.core.models.annotations.DJIMarker
import dji.v5.ux.mapkit.core.models.annotations.DJIPolyline
import dji.v5.ux.mapkit.core.models.annotations.DJIText

/**
 * 航线编辑-航点对象：包含航点经纬度、航点地图元素对象（前后的航线、添加按钮等）
 */
data class WaypointMapDTO(
    // 航点地图标记元素
    var mapPoint:DJIMarker? = null,
    // 航点地图文字标记元素
    var mapText: DJIText? =null,
    // 航点与前一个航点的中间地图元素：靠近前一个航点的航线
    var mapPrevLine0: DJIPolyline? = null,
    // 航点与前一个航点的中间地图元素：靠近本航点的航线
    var mapPrevLine1: DJIPolyline? = null,
    // 航点-与前一个航点的中间添加按钮元素
    var mapPrevAddBtn: DJIMarker? = null,
    // 航点高度
    var mapPointHeightText:DJIText? = null,
    // 航点距离
    var mapDistanceText:DJIText? = null,
)


/**
 * 航线编辑-航线对象
 */
data class MissionInfoDTO(

    // 航线类型
    var missionType: MissionTypeEnum,
    // 航线名称
    var missionName:String,
    // 是否显示航点高度
    var showWaypointHeight:Boolean = true,
    // 是否显示航线距离
    var showWaylineDistance:Boolean = true,
    // 航线负载类型
    var missionAircraftType: ProductType = ProductType.M350_RTK,
    // 高度模式
    var missionHeightMode: WaylineAltitudeMode = WaylineAltitudeMode.RELATIVE_TO_START_POINT,
    // 航线配置-安全起飞高度:相对起飞点高度
    var safeTakeOffAlt:Int = 20,
    // 是否倾斜爬升到起始点:默认false
    var rampUpToTakeOffPoint:Boolean = false,
    // 航线速度:默认5m/s
    var missionSpeed:Float = 5f,
    // 航线相对起飞点高度
    var relativeToTakeOffPointHeight:Float = 100f,
    // 航线海拔高度(EGM96)
    var egm96Height:Float = 100f,
    // 全局偏航角模式
    var waypointHeadingMode: WaylineWaypointYawMode = WaylineWaypointYawMode.FOLLOW_WAYLINE,
    // 航点间云台俯仰角控制模式
    var gimbalPitchMode: WaylineWaypointPitchMode = WaylineWaypointPitchMode.MANUALLY,
    // 航点类型
    var waypointTurnMode: WaylineWaypointTurnMode = WaylineWaypointTurnMode.TO_POINT_AND_STOP_WITH_DISCONTINUITY_CURVATURE,
    // 完成动作
    var finishAction: WaylineFinishedAction = WaylineFinishedAction.GO_HOME,
    // 起飞速度:默认15m/s
    var takeOffSpeed:Float = 15f,
    // 航点配置内容
    var waypointConfigList: MutableList<WaypointInfoDTO> = mutableListOf(),
    // waylineID 航线编辑时，会有值
    var waylineId:String? = null,
)

/**
 * 航线编辑-航线配置-航点配置（list item）
 */
data class WaypointInfoDTO(
    // 航点速度是否跟随航线
    var speedFollow:Boolean = true,
    // 航点速度:默认5m/s
    var speed:Float = 5f,
    // 高度模式对应数值是否跟随航线设置
    var heightModeFollow:Boolean = true,
    // 相对起飞点高度:默认100m
    var relativeToTakeOffPointHeight:Float = 100f,
    // 航点海拔高度(EGM96)
    var egm96Height:Float = 100f,
    // 飞行器偏航角模式是否跟随航线
    var headingModeFollow:Boolean = true,
    // 飞行器偏航角模式
    var headingMode:WaylineWaypointYawMode? = null,
    // 飞行器偏航角度:默认0,自定义时生效
    var headingAngle:Float = 0f,
    // 飞行器旋转方向:默认最短路径-自动
    var headingPathMode:WaylineWaypointYawPathMode = WaylineWaypointYawPathMode.FOLLOW_BAD_ARC,
    // 航点类型是否跟随航线
    var turnModeFollow: Boolean = true,
    // 航点类型
    var turnMode: WaylineWaypointTurnMode? = WaylineWaypointTurnMode.TO_POINT_AND_STOP_WITH_DISCONTINUITY_CURVATURE,
    // 云台俯仰角（航点间云台俯仰角控制模式：依照每个航点设置时生效）,默认0度
    var gimbalPitchAngle:Float = 0f,
    // 航点动作
    var actions:MutableList<WaylineActionInfo> = mutableListOf(),
    // 航点坐标
    var position:DJILatLng,
    // 航点对应的地图元素编辑对象
    var waypointMapDTO:WaypointMapDTO
)