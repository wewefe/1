package com.kingfisheruav.uavbase.models.request

/**
 * app升级请求对象
 */
data class ProjectCheckReq private constructor(
    var currentVersion:String,
    var currentProjectKey:String,
    var platform:String = "linux",
    var platformVersion:String = "",
    var deviceMode:String = "",
    var tempToken:String = "",
    override var deviceId: String,
    override var requestToken: String,
    override var userToken: String,
) : BaseLoggedRequest {
    init {
        require(deviceId.isNotBlank()){ "设备未识别"}
    }
    companion object{
        fun create(currentVersion: String,currentAppKey:String,platformVersion:String, deviceMode: String, deviceId: String, requestToken: String, userToken: String):ProjectCheckReq {
            return ProjectCheckReq(currentVersion, currentAppKey, platformVersion = platformVersion, deviceMode = deviceMode, deviceId = deviceId,
                requestToken = requestToken, userToken = userToken)
        }

    }
}