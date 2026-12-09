package dji.v5.ux.accessory.data

import dji.sdk.keyvalue.value.rtkbasestation.BaseStationDeviceType
import dji.sdk.keyvalue.value.rtkbasestation.RTKStationConnetState
import dji.sdk.keyvalue.value.rtkbasestation.RTKStationInfo

/**
 * Description :驱动UI的数据模型，基于RTKBaseStationConnectInfo新增一个连接状态属性
 *
 * @author: Byte.Cai
 *  date : 2022/3/6
 *
 * Copyright (c) 2022, DJI All Rights Reserved.
 */
class DJIRTKBaseStationConnectInfo(
    var baseStationId: Int,
    var signalLevel: Int,
    var rtkStationName: String,
    var connectStatus: RTKStationConnetState = RTKStationConnetState.IDLE,
    var baseStationDeviceType: BaseStationDeviceType = BaseStationDeviceType.BS_RTK2
) : RTKStationInfo(baseStationId, signalLevel, rtkStationName, baseStationDeviceType) {
    constructor() : this(0, 0, "")

    override fun toString(): String {
        return super.toString()
    }
}