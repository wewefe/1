package com.kingfisheruav.uavbase.models.response

import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO

data class UserLoginInfo(
    val username:String,
    val dataId: String,
    val name:String,
    val userToken:String,
    val responseToken:String,
    val tokenDue:Int,
)
data class UserInfoRes(
    val user:String,
    val name: String,
    val dataId:String,
    val playType:Int,
    val type:Int,
    val thirdSn:String,
    val rcSn:String,
    val uavSn:String,
    var wsAddrEnc:String = "",
    var rtmpAddrEnc:String = "",
    var mqttBkEnc:String = "",
    var mqttUnEnc:String = "",
    var mqttPdEnc:String = "",
    var enName:String="",
    var liveAddrEnc:String = "",

    var filterRule: MethaneAdjustRuleDTO
    )

data class UserChangePwdRes(
    val userToken:String,
    val responseToken:String,
)
