package com.kingfisheruav.uavbase.models.dto

import dji.sdk.keyvalue.value.camera.CameraType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.gimbal.GimbalMode
import dji.v5.manager.aircraft.payload.PayloadIndexType
import dji.v5.manager.aircraft.payload.data.PayloadBasicInfo

data class PayloadDTO(
    // 负载位置
    val payloadIndexType: PayloadIndexType,
    var payloadIndexName:String,
    // 负载是否连接
    var isConnected: Boolean = false,
    // 负载名称
    var productName:String = "",
    // 负载是否是相机
    var isCamera:Boolean = false,
    // 负载是否连接云台
    var isGimbalConnected:Boolean = false,
   // 相机类型（相机监听得来）
    var cameraType:CameraType?= null,
    // 负载基础信息(从payload监听得来)
    var payloadBasicInfo: PayloadBasicInfo? = null,
    // 飞机接口位置索引
    var componentIndexType: ComponentIndexType?=null,
    // 云台模式
    var gimbalMode: GimbalMode? = null,
    // 云台校准状态
    var gimbalCalibrationStatus:Boolean?=null,
    // 负载版本号(真实)
    var payloadVersion:String? = null,
    // 负载是否准备完毕
    var isReady:Boolean = false,
    // 云台编号（用于获得甲烷云台编号，作唯一识别编码）
    var gimbalSerialNumber: String? = null,
    // 是否获得遥控器云台控制权（用于甲烷负载云台连接后，是否定义为主云台）
    var ch4PayloadGimbalIsMain:Boolean = false,
){


//    // 版本号
//    fun getPayloadIndex():Int {
//        return when(this.componentIndexType) {
//            ComponentIndexType.LEFT_OR_MAIN -> 0
//            ComponentIndexType.RIGHT -> 1
//            ComponentIndexType.UP -> 2
//            ComponentIndexType.UP_TYPE_C -> 3
//            else -> 9
//        }
//    }
}