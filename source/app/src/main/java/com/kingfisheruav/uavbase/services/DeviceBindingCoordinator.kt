package com.kingfisheruav.uavbase.services

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kingfisheruav.uavbase.db.entity.UserLoginDO
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.RequestFactory
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class PendingDeviceBindRequest(
    val organizationId: String,
    val deviceBindCode: String,
    val deviceName: String,
    val isDeviceNameFromFallback: Boolean,
    val gatewaySn: String,
    val deviceModelKey: String,
    val deviceTypeName: String,
    val organizationName: String? = null
)

/** Owns device-binding MQTT state so replies are handled without an Activity/ViewModel. */
@Singleton
class DeviceBindingCoordinator @Inject constructor(
    private val authService: AuthService,
    private val mqttManager: MqttManager,
    private val serverConfigCoordinator: ServerConfigCoordinator
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendingRequest: PendingDeviceBindRequest? = null
    private val _confirmRequest = MutableStateFlow<PendingDeviceBindRequest?>(null)
    val confirmRequest = _confirmRequest.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _bindingUserChanged = MutableSharedFlow<UserLoginDO?>(extraBufferCapacity = 4)
    val bindingUserChanged = _bindingUserChanged.asSharedFlow()

    fun begin(request: PendingDeviceBindRequest) { pendingRequest = request; _confirmRequest.value = null; _message.value = null }
    fun cancel() { pendingRequest = null; _confirmRequest.value = null }
    fun clearMessage() { _message.value = null }

    fun requestOrganizationInfo(): Boolean {
        val request = pendingRequest ?: return false
        return mqttManager.requestDeviceBindOrganizationInfo(request.gatewaySn, request.organizationId, request.deviceBindCode)
            .also { if (!it) pendingRequest = null }
    }

    fun confirm(): Boolean {
        val request = _confirmRequest.value ?: pendingRequest ?: return false
        return mqttManager.bindDeviceToOrganization(request.gatewaySn, request.organizationId, request.deviceBindCode,
            request.deviceName, request.deviceModelKey, request.deviceTypeName).also { if (it) _confirmRequest.value = null }
    }

    fun handleReply(topic: String, payload: String) {
        scope.launch {
            runCatching { handleReplyInternal(topic, payload) }
                .onFailure { AppLog.e(TAG, "binding reply failed topic=$topic payload=$payload", it) }
        }
    }

    private suspend fun handleReplyInternal(topic: String, payload: String) {
        val root = parseObject(payload) ?: return
        val method = root.string("method") ?: return
        if (method !in BINDING_METHODS) return
        val data = root.obj("data") ?: root
        val result = data.int("result") ?: root.int("result") ?: 0
        val output = data.obj("output") ?: data.obj("data") ?: data

        if (method == MqttManager.METHOD_GET_DEVICE_ORGANIZATION_INFO ||
            method == MqttManager.METHOD_GET_DEVICE_ORGANIZATION_INFO_REPLY_LEGACY) {
            if (result != 0) { _message.value = errorMessage(output, result); return }
            val request = pendingRequest ?: return
            val name = output.string("organization_name") ?: output.string("org_name")
                ?: output.string("workspace_name") ?: request.organizationId
            request.copy(organizationName = name).also { pendingRequest = it; _confirmRequest.value = it }
            return
        }

        if (method == MqttManager.METHOD_BIND_DEVICE_TO_ORGANIZATION ||
            method == MqttManager.METHOD_BIND_DEVICE_TO_ORGANIZATION_REPLY_LEGACY) {
            if (result != 0) { _message.value = errorMessage(output, result); return }
            val request = pendingRequest ?: _confirmRequest.value ?: return
            val saved = authService.saveDeviceBinding(request.organizationId,
                request.organizationName ?: request.organizationId, request.gatewaySn, request.gatewaySn,
                request.deviceBindCode, request.deviceName)
            if (saved.isSuccess && saved.data != null) {
                SharedPreferencesManager.setStringData(ConstantUtil.SPM_DEVICE_BIND_ORG_ID_KEY, request.organizationId)
                SharedPreferencesManager.setStringData(ConstantUtil.SPM_DEVICE_BIND_CODE_KEY, request.deviceBindCode)
                if (!request.isDeviceNameFromFallback) SharedPreferencesManager.setStringData(ConstantUtil.SPM_DEVICE_BIND_DEVICE_NAME_KEY, request.deviceName)
                SharedPreferencesManager.setBooleanData(
                    ConstantUtil.SPM_DEVICE_BIND_STATUS_QUERY_ENABLED_KEY,
                    true
                )
                pendingRequest = null; _confirmRequest.value = null; _message.value = "设备绑定成功"
                activateUser(saved.data)
                _bindingUserChanged.emit(saved.data)
            } else _message.value = saved.errorMsg.ifBlank { "设备绑定保存失败" }
            return
        }

        if (result != 0) return
        if (!SharedPreferencesManager.getBooleanData(
                ConstantUtil.SPM_DEVICE_BIND_STATUS_QUERY_ENABLED_KEY,
                false
            )
        ) {
            AppLog.i(TAG, "ignore app bind status reply because local binding status is disabled")
            return
        }
        val bindStatus = output.array("bindStatus")?.firstOrNull { it.bool("is_device_bind_organization") == true }
            ?: output.array("bind_status")?.firstOrNull { it.bool("is_device_bind_organization") == true }
            ?: output.obj("bindStatus") ?: output.obj("bind_status")
        if (bindStatus == null) {
            authService.userLogout()
            RequestFactory.userLoginDO = null
            serverConfigCoordinator.onDeviceBindingChanged(false)
            _bindingUserChanged.emit(null)
            return
        }
        val gatewaySn = output.string("gateway_sn") ?: bindStatus.string("gateway_sn") ?: bindStatus.string("sn") ?: mqttManager.currentGatewaySn().orEmpty()
        val organizationId = bindStatus.string("organization_id") ?: bindStatus.string("org_id") ?: bindStatus.string("workspace_id")
            ?: SharedPreferencesManager.getStringData(ConstantUtil.SPM_DEVICE_BIND_ORG_ID_KEY).orEmpty()
        val organizationName = bindStatus.string("organization_name") ?: bindStatus.string("org_name") ?: bindStatus.string("workspace_name") ?: organizationId
        val callsign = bindStatus.string("device_callsign") ?: bindStatus.string("device_name") ?: bindStatus.string("callsign") ?: gatewaySn
        val dataId = bindStatus.string("data_id") ?: bindStatus.string("device_id") ?: bindStatus.string("gateway_sn") ?: bindStatus.string("sn") ?: gatewaySn
        (output.string("mqtt_addr") ?: output.string("mqtt_broker") ?: output.string("mqtt_url")
            ?: output.string("mqtt_base_url"))?.let { ConfigConstant.mqttBaseUrl = it }
        (output.string("mqtt_username") ?: output.string("mqtt_user")
            ?: output.string("mqtt_account"))?.let { ConfigConstant.mqttLoginAccount = it }
        (output.string("mqtt_password") ?: output.string("mqtt_pwd"))
            ?.let { ConfigConstant.mqttLoginPassword = it }
        val saved = authService.saveDeviceBinding(organizationId, organizationName, dataId, gatewaySn,
            SharedPreferencesManager.getStringData(ConstantUtil.SPM_DEVICE_BIND_CODE_KEY).orEmpty(), callsign)
        if (saved.isSuccess && saved.data != null) {
            activateUser(saved.data)
            _bindingUserChanged.emit(saved.data)
        }
    }

    private fun activateUser(user: UserLoginDO) {
        RequestFactory.userLoginDO = user
        ConfigConstant.setBaseConfig(user)
        serverConfigCoordinator.onDeviceBindingChanged(true)
    }

    private fun errorMessage(output: JsonObject, code: Int) = output.string("message") ?: output.string("error_message") ?: "设备绑定失败($code)"
    private fun parseObject(raw: String): JsonObject? = runCatching {
        var e = JsonParser.parseString(raw); if (e.isJsonPrimitive && e.asJsonPrimitive.isString) e = JsonParser.parseString(e.asString)
        e.takeIf { it.isJsonObject }?.asJsonObject
    }.getOrNull()
    private fun JsonObject.string(key: String) = get(key)?.takeUnless { it.isJsonNull }?.asString
    private fun JsonObject.int(key: String) = runCatching { get(key)?.asInt }.getOrNull()
    private fun JsonObject.bool(key: String) = runCatching { get(key)?.asBoolean }.getOrNull()
    private fun JsonObject.obj(key: String) = get(key)?.takeIf { it.isJsonObject }?.asJsonObject
    private fun JsonObject.array(key: String) = get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { it.takeIf { v -> v.isJsonObject }?.asJsonObject }

    companion object {
        private const val TAG = "DeviceBindingCoordinator"
        private val BINDING_METHODS = setOf(MqttManager.METHOD_GET_DEVICE_BINDING_INFO,
            MqttManager.METHOD_BIND_DEVICE_TO_ORGANIZATION, MqttManager.METHOD_BIND_DEVICE_TO_ORGANIZATION_REPLY_LEGACY,
            MqttManager.METHOD_GET_DEVICE_ORGANIZATION_INFO, MqttManager.METHOD_GET_DEVICE_ORGANIZATION_INFO_REPLY_LEGACY)
    }
}
