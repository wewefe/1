package com.kingfisheruav.uavbase.apis

import com.kingfisheruav.uavbase.models.response.ZkWaylineDetail
import com.kingfisheruav.uavbase.models.response.ZkWaylineEnvelope
import com.kingfisheruav.uavbase.models.response.ZkWaylinePage
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/** Read-only cloud wayline API. No execute endpoint is exposed here. */
interface ZkWaylineApi {
    // ConfigConstant.apiPrefix is appended by RetrofitClient, e.g. /api/v1/app.
    @GET("waylines")
    suspend fun list(
        @Query("pageNo") pageNo: Int,
        @Query("pageSize") pageSize: Int,
        @Query("routeName") routeName: String? = null
    ): Response<ZkWaylineEnvelope<ZkWaylinePage>>

    @GET("waylines/{routeCode}")
    suspend fun detail(@Path("routeCode") routeCode: String): Response<ZkWaylineEnvelope<ZkWaylineDetail>>

    @Streaming
    @GET("waylines/{routeCode}/file")
    fun file(@Path("routeCode") routeCode: String): Call<ResponseBody>
}
