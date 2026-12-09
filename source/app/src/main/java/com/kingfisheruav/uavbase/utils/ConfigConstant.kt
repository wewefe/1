package com.kingfisheruav.uavbase.utils

import android.content.Context
import android.util.Base64
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.db.entity.UserLoginDO
import dji.v5.ux.util.SharedPreferencesManager
import java.nio.charset.Charset
import java.util.Locale

/**
 * 一些基础配置的单例类对象（用户登录时设置参数，用户退出时清除参数）
 */
object ConfigConstant {

    /**
     * 服务端api前缀
     */
    const val API_PREFIX = "/appApi/v2"

    /** 当前 HTTP API 前缀；云端 server_config_get 成功后可动态更新。 */
    var apiPrefix: String = API_PREFIX
    /** 仅由 MQTT server_config_get 返回的云平台 API 基地址。 */
    var cloudApiBaseUrl: String = ""
    var tenantCode: String = ""
    var workspaceId: String = ""

    /** 资源型 HTTP 请求使用的完整基地址：apiBaseUrl + apiPrefix。 */
    val httpBaseUrl: String
        get() = serviceBaseUrl.trimEnd('/') + apiPrefix

    /**
     * 后端服务地址（application.onCreate中定义）
     */
    lateinit var serviceBaseUrl:String

    /**
     * mqtt地址
     */
    var mqttBaseUrl:String = ""

    /**
     * mqtt账号
     */
    var mqttLoginAccount:String = ""

    /**
     * mqtt密码
     */
    var mqttLoginPassword:String = ""

    /**
     * RTMP推送地址(application.onCreate中定义)
     *cancellation 作废20251110
     */
    var rtmpBaseUrl:String = ""

    /**
     * 服务器rtmp推流地址（完整）
     * 使用服务器返回的完整直播地址
     */
    var liveUrl:String = ""

    /**
     * app名称
     */
    var appName:String = ""

    /**
     * app包名
     */
    var appPackageName:String = ""

    /**
     * app版本号
     */
    var appVersion:String = ""

    /**
     * 系统版本号
     */
    var androidVersion:String = ""

    /**
     * 设备型号
     */
    var androidModel:String = ""

    /**
     * 设备制造商信息
     */
    var androidManufacturer:String = ""

    /**
     * 数据传输-用户登录后的数据对象
     */
    var userInfo:UserLoginDO?=null

    /**
     * 当前系统语言
     */
    var systemLanguage: Locale? = null

    fun initServerConfig(context: Context) {
        // At process start only restore the selected server's MQTT configuration.
        // The cloud HTTP base URL and prefix must come from server_config_get after binding.
        val serverType = SharedPreferencesManager.getStringData(ConstantUtil.SPM_BASIC_SERVER_TYPE_KEY)
            ?: SERVER_TYPE_MAIN
        val savedServerAddr = SharedPreferencesManager.getStringData(ConstantUtil.SPM_BASIC_SERVER_URI_KEY)
        applyServerConfig(context, serverType, savedServerAddr, false)
        cloudApiBaseUrl = ""
        tenantCode = ""
        workspaceId = ""
    }

    fun applyServerConfig(
        context: Context,
        serverType: String,
        serverAddr: String? = null,
        saveToLocal: Boolean = true
    ) {
        apiPrefix = API_PREFIX
        val normalizedServerType = if (serverType == SERVER_TYPE_HK) SERVER_TYPE_HK else SERVER_TYPE_MAIN
        // Retain the bootstrap/server-selection address for existing device flows.
        // App-update verification uses cloudApiBaseUrl exclusively.
        serviceBaseUrl = when (normalizedServerType) {
            SERVER_TYPE_HK -> serverAddr ?: ConstantUtil.SERVER_ADDR_HK
            else -> serverAddr ?: context.getString(R.string.service_base_url)
        }
        mqttBaseUrl = when (normalizedServerType) {
            SERVER_TYPE_HK -> context.getString(R.string.mqtt_hk_base_url)
            else -> context.getString(R.string.mqtt_main_base_url)
        }
        mqttLoginAccount = when (normalizedServerType) {
            SERVER_TYPE_HK -> context.getString(R.string.mqtt_hk_username)
            else -> context.getString(R.string.mqtt_main_username)
        }
        mqttLoginPassword = when (normalizedServerType) {
            SERVER_TYPE_HK -> context.getString(R.string.mqtt_hk_password)
            else -> context.getString(R.string.mqtt_main_password)
        }
        if (saveToLocal) {
            SharedPreferencesManager.setStringData(ConstantUtil.SPM_BASIC_SERVER_TYPE_KEY, normalizedServerType)
            SharedPreferencesManager.setStringData(ConstantUtil.SPM_BASIC_SERVER_URI_KEY, serviceBaseUrl)
        }
    }

    fun applyCloudHttpConfig(apiBaseUrl: String, apiPrefix: String, tenantCode: String?, workspaceId: String?) {
        cloudApiBaseUrl = apiBaseUrl.trimEnd('/')
        serviceBaseUrl = cloudApiBaseUrl
        this.apiPrefix = apiPrefix.takeIf { it.isNotBlank() }
            ?.let { if (it.startsWith('/')) it else "/$it" }
            .orEmpty()
        SharedPreferencesManager.setStringData(ConstantUtil.SPM_CLOUD_API_BASE_URL_KEY, serviceBaseUrl)
        SharedPreferencesManager.setStringData(ConstantUtil.SPM_CLOUD_API_PREFIX_KEY, this.apiPrefix)
        this.tenantCode = tenantCode.orEmpty()
        this.workspaceId = workspaceId.orEmpty()
        SharedPreferencesManager.setStringData(ConstantUtil.SPM_CLOUD_TENANT_CODE_KEY, this.tenantCode)
        SharedPreferencesManager.setStringData(ConstantUtil.SPM_CLOUD_WORKSPACE_ID_KEY, this.workspaceId)
        SharedPreferencesManager.setStringData(
            ConstantUtil.SPM_CLOUD_API_CONFIG_UPDATED_AT_KEY,
            System.currentTimeMillis().toString()
        )
    }

    fun setBaseConfig(userLoginDO: UserLoginDO) {

        userInfo = userLoginDO
        if (userLoginDO.liveAddrEnc!= "") {
            try {
                liveUrl = String(Base64.decode(userLoginDO.liveAddrEnc, Base64.DEFAULT), Charset.defaultCharset())
            } catch (_: Exception) {
                liveUrl = ""
            }
        }
        if (userLoginDO.mqttBkEnc != "") {
            try {
                mqttBaseUrl = String(Base64.decode(userLoginDO.mqttBkEnc, Base64.DEFAULT), Charset.defaultCharset())
            } catch (_: Exception) {
            }
        }
        if (userLoginDO.mqttUnEnc != "") {
            try {
                mqttLoginAccount = String(Base64.decode(userLoginDO.mqttUnEnc, Base64.DEFAULT), Charset.defaultCharset())
            } catch (_: Exception) {
            }
        }
        if (userLoginDO.mqttPdEnc != "") {
            try {
                mqttLoginPassword =String(Base64.decode(userLoginDO.mqttPdEnc, Base64.DEFAULT), Charset.defaultCharset())
            } catch (_: Exception) {
            }
        }
    }

    fun isChineseLanguage():Boolean {
        return systemLanguage?.language?.lowercase() == "zh"
    }

    const val SERVER_TYPE_MAIN = "main"
    const val SERVER_TYPE_HK = "hk"

}
