package com.kingfisheruav.uavbase.services

import android.content.Context
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.db.entity.UserLoginDO
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import com.kingfisheruav.uavbase.models.request.UserChangePwd
import com.kingfisheruav.uavbase.models.request.UserInfoReq
import com.kingfisheruav.uavbase.models.request.UserLogin
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.models.response.UserChangePwdRes
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.RetrofitClient
import dagger.hilt.android.qualifiers.ApplicationContext
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date
import javax.inject.Inject


class AuthService @Inject constructor(private val uavDatabase: UavDatabase, @ApplicationContext private val context:Context) {
    suspend fun saveDeviceBinding(
        organizationId: String,
        organizationName: String?,
        dataId: String,
        gatewaySn: String,
        deviceBindCode: String,
        deviceOrganizationName: String? = null
    ): ApiCommonResponse<UserLoginDO> {
        if (organizationId.isBlank()) {
            return ApiCommonResponse(false, null, context.getString(R.string.mainPageNeedOrganizationId))
        }
        if (dataId.isBlank()) {
            return ApiCommonResponse(false, null, context.getString(R.string.mainPageQueryFailed))
        }
        val userLoginDO = UserLoginDO(
            loginId = null,
            username = organizationId,
            dataId = dataId,
            name = organizationName ?: organizationId,
            playType = null,
            type = null,
            thirdSn = deviceBindCode,
            rcSn = gatewaySn,
            uavSn = deviceOrganizationName,
            userToken = deviceBindCode,
            createTime = Date(),
            enName = organizationName ?: organizationId
        )
        withContext(Dispatchers.IO) {
            uavDatabase.userLoginDao().cleanLogin()
            uavDatabase.userLoginDao().saveLoginUser(userLoginDO)
        }
        return ApiCommonResponse(true, userLoginDO)
    }

    suspend fun checkDeviceBindingState(): ApiCommonResponse<UserLoginDO> {
        val userLoginDO = withContext(Dispatchers.IO) {
            uavDatabase.userLoginDao().currentLoginUser()
        }
        return if (userLoginDO?.dataId.isNullOrBlank()) {
            ApiCommonResponse(false, null, context.getString(R.string.mainPageNotBind))
        } else {
            ApiCommonResponse(true, userLoginDO)
        }
    }

    suspend fun handleLogin(userLogin: UserLogin): ApiCommonResponse<UserLoginDO>{
        AppLog.i("handleLogin", "$userLogin")

        var response =  withContext(Dispatchers.IO) {
            try {
                val response = RetrofitClient.getAuthApi().login(userLogin)
                response
            } catch (e: Exception) {
                AppLog.e("AuthService", "handlelogin request login error", e)
                // 处理异常情况
                ApiCommonResponse(false, null, errorMsg = context.getString(R.string.mainPageLoginError))
            }
        }
        AppLog.i("login", "login resposne $response")
        if (!response.isSuccess) {
            var convertErrorMsg = response.errorMsg
            if (convertErrorMsg.contains("Connection time out")) {
                convertErrorMsg = "请求超时"
            }
            return ApiCommonResponse(false, null, convertErrorMsg);
        }
        // 查询用户信息
        var userInfoRes =  withContext(Dispatchers.IO) {
            try {
                response.data?.let {
                    RetrofitClient.getAuthApi().info(
                    UserInfoReq.createInstance(
                        it.userToken, userLogin.deviceId))
                }
            } catch (e: Exception) {
                // 处理异常情况
                ApiCommonResponse(false, null, errorMsg = context.getString(R.string.mainPageLoginError))
            }
        }
        if (userInfoRes?.data == null || !userInfoRes.isSuccess) {
            return ApiCommonResponse(false, null, context.getString(R.string.mainPageLoginPwdError));
        }
        // 保存登录信息到数据库
        val userInfo = userInfoRes.data;
        val userLoginDO = UserLoginDO(null, userInfo?.user, userInfo?.dataId, userInfo?.name, userInfo?.playType, userInfo?.type, userInfo?.thirdSn, userInfo?.rcSn, userInfo?.uavSn, response.data?.userToken, Date(), enName=userInfo?.enName)
        userLoginDO.rtmpAddrEnc = userInfo?.rtmpAddrEnc
        userLoginDO.liveAddrEnc = userInfo?.liveAddrEnc
        userLoginDO.mqttBkEnc = userInfo?.mqttBkEnc
        userLoginDO.mqttUnEnc = userInfo?.mqttUnEnc
        userLoginDO.mqttPdEnc = userInfo?.mqttPdEnc
        uavDatabase.userLoginDao().cleanLogin();
        uavDatabase.userLoginDao().saveLoginUser(userLoginDO);
        refreshFilterRule(userInfo?.filterRule)
        AppLog.i("test", "uav $uavDatabase $userLoginDO")
        // 返回登录信息
        return ApiCommonResponse(isSuccess = true, data = userLoginDO);
    }

    suspend fun checkLoginState(deviceId:String) : ApiCommonResponse<UserLoginDO> {
        val userLoginDO = uavDatabase.userLoginDao().currentLoginUser();
        if (userLoginDO?.userToken == null) {
            // 用户未登录
            return ApiCommonResponse(false, null, context.getString(R.string.mainPageNotLogin))
        }
        // 请求后端数据
        // 查询用户信息
        var userInfoRes =  withContext(Dispatchers.IO) {
            try {
                    RetrofitClient.getAuthApi().info(
                        UserInfoReq.createInstance(
                            userLoginDO.userToken, deviceId))

            } catch (e: Exception) {
                // 处理异常情况
                AppLog.e("AuthService", "checkLoginState error", e)

                ApiCommonResponse(false, null, errorMsg = context.getString(R.string.mainPageQueryFailed))
            }
        }
        if (!userInfoRes.isSuccess) {
            return ApiCommonResponse(false, null, context.getString(R.string.mainPageNotLogin))
        }
        val userInfo = userInfoRes.data;
        val userLoginDOSave = UserLoginDO(userLoginDO.loginId, userInfo?.user, userInfo?.dataId,
            userInfo?.name, userInfo?.playType, userInfo?.type, userInfo?.thirdSn, userInfo?.rcSn,
            userInfo?.uavSn, userLoginDO.userToken, Date(), enName = userInfo?.enName)
        userLoginDO.rtmpAddrEnc = userInfo?.rtmpAddrEnc
        userLoginDO.mqttBkEnc = userInfo?.mqttBkEnc
        userLoginDO.mqttUnEnc = userInfo?.mqttUnEnc
        userLoginDO.mqttPdEnc = userInfo?.mqttPdEnc
        userLoginDO.liveAddrEnc = userInfo?.liveAddrEnc
        userLoginDO
        refreshFilterRule(userInfo?.filterRule)
        uavDatabase.userLoginDao().updateLoginUser(userLoginDOSave);
        return ApiCommonResponse(true, userLoginDO);
    }

    private fun refreshFilterRule(filterData:MethaneAdjustRuleDTO?) {
//        if (filterData?.filterCd != null) {
//            SharedPreferencesManager.setStringData(ConstantUtil.SHR_FILTER_RULE_CD_VALUE_KEY, filterData.filterCd.toString())
//        } else {
//            SharedPreferencesManager.removeKey(ConstantUtil.SHR_FILTER_RULE_CD_VALUE_KEY)
//        }
//        if (filterData?.limitHz != null) {
//            SharedPreferencesManager.setStringData(ConstantUtil.SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY, filterData.limitHz.toString())
//        } else {
//            SharedPreferencesManager.removeKey(ConstantUtil.SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY)
//        }

        if (filterData?.validRangeLeft != null) {
            SharedPreferencesManager.setStringData(ConstantUtil.SHR_FILTER_RULE_CH4_VALUE_KEY, filterData.validRangeLeft.toString())
        } else {
            SharedPreferencesManager.removeKey(ConstantUtil.SHR_FILTER_RULE_CH4_VALUE_KEY)
        }
    }

    /**
     * 用户退出
     */
    suspend fun userLogout() {
        uavDatabase.userLoginDao().cleanLogin();
    }

    /**
     * 修改密码
     */
    suspend fun changePwd(changePwd:UserChangePwd) :ApiCommonResponse<UserChangePwdRes?>{
        //验证密码规则
        if (changePwd.password.isBlank()) {
            return ApiCommonResponse(false, null,context.getString(R.string.mainPageNeedSourcePwd));
        }
        if (changePwd.newPassword.isBlank()) {
            return ApiCommonResponse(false, null,context.getString(R.string.mainPageNeedNewPwd));
        }
        if (changePwd.confirmPwd.isBlank()) {
            return ApiCommonResponse(false, null,context.getString(R.string.mainPageNeedConfirmPwd));
        }
        if (changePwd.confirmPwd != changePwd.newPassword) {
            return ApiCommonResponse(false, null,context.getString(R.string.mainPageNeedConfirmPwdCompare));
        }
        // 调用修改接口
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.getAuthApi().changePwd(changePwd)
            } catch (e: Exception) {
                // 处理异常情况
                ApiCommonResponse(false, null, errorMsg =context.getString(R.string.mainPageQueryFailed))
            }
        }
    }
}
