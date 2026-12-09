package com.kingfisheruav.uavbase.utils

import com.kingfisheruav.uavbase.db.entity.UserLoginDO
import com.kingfisheruav.uavbase.models.request.AppCheckReq
import com.kingfisheruav.uavbase.models.request.BaseRequest
import com.kingfisheruav.uavbase.models.request.Ch4HistoryDataRequest
import com.kingfisheruav.uavbase.models.request.Ch4HistoryRequest
import com.kingfisheruav.uavbase.models.request.ProjectCheckReq
import com.kingfisheruav.uavbase.models.request.WaylineListRequest
import okhttp3.MultipartBody
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone
import kotlin.reflect.full.memberProperties
import kotlin.reflect.jvm.isAccessible

/**
 * 请求对象工厂单例，所有请求对象用这个单例中的方法去创建
 *
 * 登录用户的userToken
 *
 *
 */
object RequestFactory {

//    /**
//     * 用户登录token
//     */
//    var userToken:String? = null;

    /**
     * 设备deviceId
     */
    var deviceId:String? = null;

    /**
     * 用户信息
     */
    var userLoginDO:UserLoginDO ?= null;

    /**
     * 甲烷历史记录请求对象
     */
    fun ch4HistoryRequest(pageNum: Int, pageSize: Int):Ch4HistoryRequest? {
        if (userLoginDO == null || deviceId == null) {
            return null
        }
        val requestObj =
            Ch4HistoryRequest.create(pageNum, pageSize, deviceId = deviceId!!,
                userToken = userLoginDO?.userToken!!, requestToken="");
        // 生成requestToken
        Md5Utils.generateRequestToken(requestObj)
        return requestObj
    }

    /**
     * 甲烷历史记录的详情数据请求对象
     *
     */
    fun ch4HistoryDataRequest(version:String, pageNum: Int, pageSize: Int):Ch4HistoryDataRequest? {
        if (userLoginDO == null || deviceId == null) {
            return null
        }
        val requestObj =
            Ch4HistoryDataRequest.create(version, pageNum, pageSize, deviceId = deviceId!!,
                userToken = userLoginDO?.userToken!!, requestToken="");
        // 生成requestToken
        Md5Utils.generateRequestToken(requestObj)
        return requestObj
    }

    fun appCheckReq():AppCheckReq? {
        if (deviceId == null) {
            return null
        }
        val requestObj = AppCheckReq.create(ConfigConstant.appVersion, ConfigConstant.appPackageName,
            ConfigConstant.androidVersion, ConfigConstant.androidModel, deviceId!!, "",
            userLoginDO?.userToken ?: "",
            )
        // 生成requestToken
        Md5Utils.generateRequestToken(requestObj)
        return requestObj
    }

    fun projectCheckReq(projectVersion:String, projectKey:String, payloadSerialNum:String):ProjectCheckReq? {
        if (deviceId == null) {
            return null
        }
        val requestObj = ProjectCheckReq.create(projectVersion, projectKey,
            "0.0.1", "default", payloadSerialNum!!,"",
            userLoginDO?.userToken ?: "",
        )
        // 生成requestToken
        Md5Utils.generateRequestToken(requestObj)
        return requestObj
    }


    fun waylineListReqInit(): WaylineListRequest {
        return WaylineListRequest.init(deviceId = deviceId ?: "",
            userToken = userLoginDO?.userToken ?: "", requestToken="")
    }

    fun formatDate(timestamp: Long?): String? {
        if (timestamp == null) {
            return null;
        }
        return try {
            val date = Date(timestamp)
            val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
            formatter.timeZone = TimeZone.getDefault()
            formatter.format(date)
        } catch (e: Exception) {
            null
        }
    }

    fun toFormData(dataClass: BaseRequest): MultipartBody.Builder{
        val requestBodyBuilder = MultipartBody.Builder().setType(MultipartBody.FORM)
        val dataClassMap = mutableMapOf<String, Any?>()
        dataClass::class.memberProperties.forEach{
            it.isAccessible = true
            dataClassMap[it.name] = it.getter.call(dataClass)
        }
        dataClassMap.keys.forEach{k ->
            val v = dataClassMap.getOrDefault(k, null);
            if (v != null) {
                requestBodyBuilder.addFormDataPart(k, v.toString());
            }
        }
        return requestBodyBuilder
    }
}