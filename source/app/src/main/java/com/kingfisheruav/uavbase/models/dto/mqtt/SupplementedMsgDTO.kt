package com.kingfisheruav.uavbase.models.dto.mqtt

/**
 * 甲烷消息-补充消息对象
 * 包含：甲烷版本号、原始版本号、数据索引、发送时间等、  每帧的云台NED姿态数据，飞机位置、测距数据
 */
data class SupplementedMsgDTO(
    // 基础数据：数据版本号
    override val bv:String,
    // 基础数据：数据流水索引
    override val bo:Int,
    // 每帧数据数组，数组索引对应甲烷记录的数组索引
    val d:List<SupplementedFrameMsgDTO>,
    // psdk传递的原始版本号
    override var sv:String?=null,
    // 记录发送时间 ，单位毫秒（设备端获取的UTC时间，不应该有时区的区分）
    override var t:Long
): BaseMsgDTO {
    init {

    }
    companion object{

    }
}

/**
 * 甲烷消息-补充消息-每帧的数据对象
 * 每帧的云台NED姿态数据，飞机位置、测距数据
 */
data class SupplementedFrameMsgDTO(
    // NED姿态，俯仰角度，负=向下
    val p:Double,
    // NED姿态，偏航角度，北=0
    val y:Double,
    // NED姿态，翻滚角度，负=向左， 正=向右
    val r:Double,
    // 测距数据，单位：米， 小数点1位
    val d:Double,
    // 纬度，精确小数点后6位
    val lat:Double,
    // 经度，精确小数点后6位
    val lon:Double,
    // 相对高度，单位：米， 小数点1位
    val alt:Double,
    // 当前时间段内的时间间隔（毫秒），1秒内的毫秒间隔
    val mi:Int
)
