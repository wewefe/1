package com.kingfisheruav.uavbase.apis

import com.kingfisheruav.uavbase.models.request.WaylineListRequest
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.models.response.WaylineListResponse
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Streaming

interface WaylineApi {

    @POST("/userWayline/list")
    suspend fun waylineList(@Body waylineListRequest: WaylineListRequest): ApiCommonResponse<WaylineListResponse?>

    @POST("/userWayline/delete")
    suspend fun waylineDelete(@Body waylineRequest: WaylineListRequest): ApiCommonResponse<String?>

    @Streaming
    @POST("/userWayline/waylineFile")
    fun waylineFile(@Body waylineRequest: WaylineListRequest): Call<ResponseBody>
}