package com.kingfisheruav.uavbase.models.request

import com.kingfisheruav.uavbase.models.dto.Ch4PayloadInitDTO
import com.kingfisheruav.uavbase.utils.Md5Utils
import com.kingfisheruav.uavbase.utils.RequestFactory

data class DeviceInitRequest private constructor(
    val data: Ch4PayloadInitDTO,
    override var deviceId: String,
    override var requestToken: String,
    override var userToken: String,
):BaseLoggedRequest{
    init {
        require(deviceId.isNotBlank()){ "设备未识别"}
    }
    companion object {
        fun createInstance(data: Ch4PayloadInitDTO): DeviceInitRequest {
            // 在这里可以控制实例化过程
            val requestObj = DeviceInitRequest(data, RequestFactory.deviceId?:"", "", RequestFactory.userLoginDO?.userToken ?: "");
            Md5Utils.generateRequestToken(requestObj);
            return requestObj
        }
    }
}