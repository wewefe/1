package com.kingfisheruav.uavbase.models.request

import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.Md5Utils

data class UserLogin private constructor(
    val username: String,
    val password: String,
    val appVersion: String,
    override val deviceId: String,
    override var requestToken: String
) : BaseRequest {
    init {
        require(username.isNotBlank()){ "请输入用户名"}
        require(password.isNotBlank()){ "请输入密码"}
    }
    companion object {
        fun createInstance(username: String,password: String, deviceId: String): UserLogin {
            // 在这里可以控制实例化过程
            val keyMap: MutableMap<String, Any?> = mutableMapOf();
            keyMap["username"] = username
            keyMap["password"] = password
            keyMap["deviceId"] = deviceId
            keyMap["appVersion"] = ConfigConstant.appVersion
            val requestToken = Md5Utils.generateMd5Token(keyMap);
            return UserLogin(username, password, ConfigConstant.appVersion,deviceId, requestToken)
        }
    }
}

data class UserInfoReq private constructor(
    val userToken: String,
    val appVersion: String,
    override val deviceId: String,
    override var requestToken: String
) : BaseRequest {
    init {
        require(userToken.isNotBlank()){ "用户未登录"}
    }
    companion object {
        fun createInstance(userToken: String,deviceId: String): UserInfoReq {
            // 在这里可以控制实例化过程
            val keyMap: MutableMap<String, Any?> = mutableMapOf();
            keyMap["userToken"] = userToken
            keyMap["deviceId"] = deviceId
            keyMap["appVersion"] = ConfigConstant.appVersion
            val requestToken = Md5Utils.generateMd5Token(keyMap);
            return UserInfoReq(userToken, ConfigConstant.appVersion,deviceId, requestToken)
        }
    }
}

data class UserChangePwd private constructor(
    val userToken: String,
    val password:String,
    val newPassword:String,
    val confirmPwd:String,
    override val deviceId: String,
    override var requestToken: String
) : BaseRequest {
    init {
        require(userToken.isNotBlank()){ "用户未登录"}
    }
    companion object {
        fun createInstance(password:String, newPassword: String,confirmPwd:String, userToken: String,deviceId: String): UserChangePwd {
            // 在这里可以控制实例化过程
            val keyMap: MutableMap<String, Any?> = mutableMapOf();
            keyMap["password"] = password
            keyMap["newPassword"] = newPassword
            keyMap["userToken"] = userToken
            keyMap["deviceId"] = deviceId
            val requestToken = Md5Utils.generateMd5Token(keyMap);
            return UserChangePwd(userToken, password, newPassword,confirmPwd,  deviceId,requestToken)
        }
    }
}