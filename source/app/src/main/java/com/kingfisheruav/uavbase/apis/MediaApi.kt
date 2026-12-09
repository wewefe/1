package com.kingfisheruav.uavbase.apis

import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.POST

interface MediaApi {
    @POST("/media/sync")
    suspend fun mediaSync(@Body formData: MultipartBody): ApiCommonResponse<String?>
}