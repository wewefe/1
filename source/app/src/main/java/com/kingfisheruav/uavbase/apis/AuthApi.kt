package com.kingfisheruav.uavbase.apis

import com.kingfisheruav.uavbase.models.request.UserChangePwd
import com.kingfisheruav.uavbase.models.request.UserInfoReq
import com.kingfisheruav.uavbase.models.request.UserLogin
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.models.response.UserChangePwdRes
import com.kingfisheruav.uavbase.models.response.UserInfoRes
import com.kingfisheruav.uavbase.models.response.UserLoginInfo
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * 用户认证接口
 */
interface AuthApi {

    @POST("/login")
    suspend fun login(@Body loginReq: UserLogin): ApiCommonResponse<UserLoginInfo?>

    @POST("/info")
    suspend fun info(@Body userInfoReq: UserInfoReq): ApiCommonResponse<UserInfoRes?>

    @POST("/password/edit")
    suspend fun changePwd(@Body userChangePwd: UserChangePwd): ApiCommonResponse<UserChangePwdRes?>
}