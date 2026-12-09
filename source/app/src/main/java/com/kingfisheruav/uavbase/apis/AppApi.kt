package com.kingfisheruav.uavbase.apis

import com.kingfisheruav.uavbase.models.request.AppCheckReq
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.models.response.AppCheckResp
import retrofit2.http.Body
import retrofit2.http.POST

interface AppApi {
    // server_config_get supplies /api/v1/app; the app-update API adds its own /app level.
    @POST("/app/check")
    suspend fun appCheck(@Body appCheck: AppCheckReq): ApiCommonResponse<AppCheckResp?>
}
