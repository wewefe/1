package com.kingfisheruav.uavbase.models.dto.mqtt

/**
 * 甲烷消息-补充消息对象
 * 补充发送甲烷告警关联的照片名称
 */
data class AlarmImageMsgDTO(
    override val bv: String,
    override val bo: Int,
    // 媒体名称
    val m:String,
    // 媒体类型: photo 照片  video 视频
    val mt:String,
    // psdk传递的原始版本号
    override var sv:String?=null,
    // 记录发送时间 ，单位毫秒（设备端获取的UTC时间，不应该有时区的区分）
    override var t:Long
): BaseMsgDTO{
    companion object{
    }
}
