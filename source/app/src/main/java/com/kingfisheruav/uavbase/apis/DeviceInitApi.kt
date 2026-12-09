package com.kingfisheruav.uavbase.apis

import com.kingfisheruav.uavbase.models.request.DeviceInitRequest
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import retrofit2.http.Body
import retrofit2.http.POST

interface DeviceInitApi {
    /**
     * 甲烷设备首次注册信息同步云平台
     */
    @POST("/device/init")
    suspend fun deviceInit(@Body deviceInit: DeviceInitRequest): ApiCommonResponse<String?>
}