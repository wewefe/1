package com.kingfisheruav.uavbase.models.dto.mqtt

/**
 * 甲烷消息-补充发送数据的基础对象
 */
interface BaseMsgDTO{
    // 基础数据：数据版本号
    val bv:String
    // 基础数据：数据流水索引
    val bo:Int
    // psdk传递的原始版本号
    var sv:String?
//    //是否是重新发送标识，1重新发送，0/NULL正常发送
//    var rt:Int?
    //记录发送时间 ，单位毫秒（设备端获取的UTC时间，不应该有时区的区分）
    val t:Long
}
