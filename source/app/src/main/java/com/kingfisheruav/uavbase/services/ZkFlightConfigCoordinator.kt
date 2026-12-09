package com.kingfisheruav.uavbase.services

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.repository.FlightRepository
import com.kingfisheruav.uavbase.repository.PayloadRepository
import com.kingfisheruav.uavbase.repository.PayloadWidgetRepository
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConstantUtil
import dji.sdk.keyvalue.key.DJIKeyInfo
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.GimbalKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.sdk.keyvalue.value.flightcontroller.FailsafeAction
import dji.sdk.keyvalue.value.gimbal.GimbalResetType
import dji.sdk.keyvalue.value.payload.WidgetType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.payload.PayloadCenter
import dji.v5.manager.aircraft.payload.PayloadIndexType
import dji.v5.manager.aircraft.payload.data.PayloadWidgetInfo
import dji.v5.manager.aircraft.payload.widget.PayloadWidget
import dji.v5.manager.aircraft.perception.PerceptionManager
import dji.v5.manager.aircraft.perception.listener.PerceptionInformationListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** ZK 飞控参数的统一采集和下行设置入口。 */
@Singleton
class ZkFlightConfigCoordinator @Inject constructor(
    private val flightRepository: FlightRepository,
    private val payloadRepository: PayloadRepository,
    private val payloadWidgetRepository: PayloadWidgetRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val keyListenerHolder = Any()
    private var perceptionListener: PerceptionInformationListener? = null

    private val _snapshot = MutableStateFlow(FlightConfigSnapshot())
    private val snapshot = _snapshot.asStateFlow()

    init {
        scope.launch {
            flightRepository.flightControllerConnection.collect { connected ->
                if (connected) {
                    registerListeners()
                    refreshFlightConfig()
                } else {
                    unregisterListeners()
                    updateSnapshot { FlightConfigSnapshot() }
                }
            }
        }
    }

    fun buildFlightConfigOsd(): Map<String, Any> {
        val value = snapshot.value
        return buildMap {
            value.heightLimit?.let { put("height_limit", it) }
            value.distanceLimitEnabled?.let { enabled ->
                put("distance_limit_status", mapOf(
                    "enabled" to enabled,
                    "state" to if (enabled) 1 else 0,
                    "distance_limit" to value.distanceLimit
                ))
            }
            value.goHomeHeight?.let { put("rth_altitude", it) }
            value.failsafeAction?.let { put("failsafe_action", it) }
            value.lowBatteryWarningThreshold?.let { put("low_battery_warning_threshold", it) }
            value.seriousLowBatteryWarningThreshold?.let { put("serious_low_battery_warning_threshold", it) }
            put("obstacle_avoidance", mapOf(
                "horizontal_enabled" to value.horizontalObstacleEnabled,
                "upward_enabled" to value.upwardObstacleEnabled,
                "downward_enabled" to value.downwardObstacleEnabled
            ))
        }
    }

    /** Builds OSD only for connected payload positions. */
    fun buildPsdkSettingsOsd(): List<Map<String, Any>> {
        return payloadWidgetRepository.payloadWidgetDataMap.value
            .mapNotNull { (payloadIndex, info) ->
                info ?: return@mapNotNull null
                val componentIndex = ConstantUtil.payloadIndexToComponentIndex(payloadIndex)
                if (payloadRepository.payloadMap.value[componentIndex]?.isConnected != true) return@mapNotNull null

                buildMap<String, Any> {
                    put("payload_index", payloadIndex.name)
                    info.mainInterfaceWidgetList.toPsdkWidgetValues().takeIf { it.isNotEmpty() }
                        ?.let { put("main_interface_widget_list", it) }
                    info.configInterfaceWidgetList.toPsdkWidgetValues().takeIf { it.isNotEmpty() }
                        ?.let { put("config_interface_widget_list", it) }
                    putWidgetInfoIfPresent("text_input_box_widget", info.textInputBoxWidget)
                    putWidgetInfoIfPresent("floating_window_widget", info.floatingWindowWidget)
                    putWidgetInfoIfPresent("speaker_widget", info.speakerWidget)
                }
            }
    }

    fun onMqttMessage(topic: String, payload: String) {
        if (!topic.endsWith("/property/set")) return
        val message = runCatching {
            JsonParser.parseString(payload).asJsonObject
        }.getOrNull() ?: return
        val data = message.get("data")?.asJsonObjectOrNull() ?: return

        // 服务端当前使用扁平 data：{"distance_limit": 3000, "enabled": true}。
        // 兼容该服务调用，同时保留 property/set 的 distance_limit_status 协议。
        if (message.get("method")?.asStringOrNull() == METHOD_FLIGHT_CONTROLLER_SET_DISTANCE_LIMIT) {
            setDistanceLimit(data)
            return
        }

        if (message.get("method")?.asStringOrNull() == METHOD_PSDK_WIDGET_VALUE_SET) {
            setPsdkWidgetValue(data)
            return
        }

        if (message.get("method")?.asStringOrNull() == METHOD_GIMBAL_RESET) {
            resetGimbal(message, data)
            return
        }

        data.get("height_limit")?.asIntOrNull()?.let { setHeightLimit(it) }
        data.get("rth_altitude")?.asIntOrNull()?.let { setGoHomeHeight(it) }
        data.get("low_battery_warning_threshold")?.asIntOrNull()?.let { setLowBatteryWarningThreshold(it) }
        data.get("serious_low_battery_warning_threshold")?.asIntOrNull()?.let { setSeriousLowBatteryWarningThreshold(it) }
        data.get("failsafe_action")?.let { setFailsafeAction(it) }
        data.get("distance_limit_status")?.asJsonObjectOrNull()?.let { setDistanceLimit(it) }
        data.get("psdk_widget_value_set")?.asJsonObjectOrNull()?.let { setPsdkWidgetValue(it) }
    }

    private fun registerListeners() {
        KeyManager.getInstance().cancelListen(keyListenerHolder)
        listOf(
            FlightControllerKey.KeyHeightLimit,
            FlightControllerKey.KeyDistanceLimitEnabled,
            FlightControllerKey.KeyDistanceLimit,
            FlightControllerKey.KeyGoHomeHeight,
            FlightControllerKey.KeyFailsafeAction,
            FlightControllerKey.KeyLowBatteryWarningThreshold,
            FlightControllerKey.KeySeriousLowBatteryWarningThreshold
        ).forEach { key ->
            KeyManager.getInstance().listen(KeyTools.createKey(key), keyListenerHolder) { _, _ -> refreshFlightConfig() }
        }
        if (perceptionListener == null) {
            perceptionListener = PerceptionInformationListener { info ->
                updateSnapshot {
                    copy(
                        horizontalObstacleEnabled = info.isHorizontalObstacleAvoidanceEnabled,
                        upwardObstacleEnabled = info.isUpwardObstacleAvoidanceEnabled,
                        downwardObstacleEnabled = info.isDownwardObstacleAvoidanceEnabled
                    )
                }
            }
            PerceptionManager.getInstance().addPerceptionInformationListener(perceptionListener!!)
        }
    }

    private fun unregisterListeners() {
        KeyManager.getInstance().cancelListen(keyListenerHolder)
        perceptionListener?.let { PerceptionManager.getInstance().removePerceptionInformationListener(it) }
        perceptionListener = null
    }

    private fun refreshFlightConfig() {
        runCatching {
            val manager = KeyManager.getInstance()
            updateSnapshot {
                copy(
                    heightLimit = manager.getValue(KeyTools.createKey(FlightControllerKey.KeyHeightLimit)) as? Int,
                    distanceLimitEnabled = manager.getValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimitEnabled)) as? Boolean,
                    distanceLimit = manager.getValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimit)) as? Int,
                    goHomeHeight = manager.getValue(KeyTools.createKey(FlightControllerKey.KeyGoHomeHeight)) as? Int,
                    failsafeAction = (manager.getValue(KeyTools.createKey(FlightControllerKey.KeyFailsafeAction)) as? FailsafeAction)?.toOsdValue(),
                    lowBatteryWarningThreshold = manager.getValue(
                        KeyTools.createKey(FlightControllerKey.KeyLowBatteryWarningThreshold)
                    ) as? Int,
                    seriousLowBatteryWarningThreshold = manager.getValue(
                        KeyTools.createKey(FlightControllerKey.KeySeriousLowBatteryWarningThreshold)
                    ) as? Int
                )
            }
        }.onFailure { AppLog.w(TAG, "read flight config failed: ${it.message}") }
    }

    private fun setHeightLimit(value: Int) = setFlightValue(FlightControllerKey.KeyHeightLimit, value, "height_limit")

    private fun setGoHomeHeight(value: Int) = setFlightValue(FlightControllerKey.KeyGoHomeHeight, value, "rth_altitude")

    private fun setLowBatteryWarningThreshold(value: Int) =
        setFlightValue(FlightControllerKey.KeyLowBatteryWarningThreshold, value, "low_battery_warning_threshold")

    private fun setSeriousLowBatteryWarningThreshold(value: Int) =
        setFlightValue(
            FlightControllerKey.KeySeriousLowBatteryWarningThreshold,
            value,
            "serious_low_battery_warning_threshold"
        )

    private fun setDistanceLimit(data: JsonObject) {
        val enabled = data.first("enabled", "state")?.asBooleanOrNull()
        val limit = data.first("distance_limit", "distanceLimit")?.asIntOrNull()
        when (enabled) {
            true -> {
                if (limit == null) {
                    AppLog.w(TAG, "ignore distance_limit_status: enabled requires distance_limit")
                    return
                }
                // DJI 飞控启用限远前必须先接受距离值；两个 Key 并发下发会产生竞态。
                setFlightValue(FlightControllerKey.KeyDistanceLimit, limit, "distance_limit") {
                    setFlightValue(FlightControllerKey.KeyDistanceLimitEnabled, true, "distance_limit_enabled")
                }
            }
            false -> setFlightValue(FlightControllerKey.KeyDistanceLimitEnabled, false, "distance_limit_enabled")
            null -> limit?.let { setFlightValue(FlightControllerKey.KeyDistanceLimit, it, "distance_limit") }
        }
    }

    private fun setFailsafeAction(element: JsonElement) {
        val action = when (element.asStringOrNull()?.uppercase()) {
            "HOVER" -> FailsafeAction.HOVER
            "GOHOME", "GO_HOME", "RETURN_HOME" -> FailsafeAction.GOHOME
            "LAND", "LANDING" -> FailsafeAction.LANDING
            else -> null
        } ?: return AppLog.w(TAG, "ignore unsupported failsafe action=$element")
        setFlightValue(FlightControllerKey.KeyFailsafeAction, action, "failsafe_action")
    }

    private fun setPsdkWidgetValue(data: JsonObject) {
        val payloadIndex = data.first("payload_position", "payloadPosition")?.asIntOrNull()
            ?.let { position ->
                val componentIndex = ComponentIndexType.find(position)
                ConstantUtil.componentIndexToPayloadIndex(componentIndex)
                    .takeUnless { it == PayloadIndexType.UNKNOWN }
            }
            ?: data.first("payload_index", "payloadIndex")?.asStringOrNull()
                ?.let { name -> PayloadIndexType.values().firstOrNull { it.name == name } }
            ?: return AppLog.w(TAG, "ignore PSDK widget setting without valid payload_position or payload_index")
        val widgetIndex = data.first("widget_index", "widgetIndex", "index")?.asIntOrNull()
            ?: return AppLog.w(TAG, "ignore PSDK widget setting without widget_index")
        val value = data.get("value")?.asIntOrNull()
            ?: return AppLog.w(TAG, "ignore PSDK widget setting without value")
        val widget = payloadWidgetRepository.payloadWidgetDataMap.value[payloadIndex]
            ?.let { info ->
                (info.configInterfaceWidgetList.orEmpty() + info.mainInterfaceWidgetList.orEmpty())
                    .firstOrNull { it.widgetIndex == widgetIndex }
            }
            ?: return AppLog.w(TAG, "ignore unknown PSDK widget payload=$payloadIndex index=$widgetIndex")

        val payloadManager = PayloadCenter.getInstance().payloadManager[payloadIndex]
            ?: return AppLog.w(TAG, "ignore PSDK widget setting: payload manager unavailable payload=$payloadIndex")
        payloadWidgetRepository.setWidgetValue(payloadIndex, payloadManager, widget, value, "cloud",
            object : CommonCallbacks.CompletionCallback {
                override fun onSuccess() = AppLog.i(TAG, "set PSDK widget success payload=$payloadIndex index=$widgetIndex")
                override fun onFailure(error: IDJIError) = AppLog.w(TAG, "set PSDK widget failed: ${error.description()}")
            }
        )
    }

    /** Executes only the ZK main-gimbal reset command; no device_osd mutation is needed. */
    private fun resetGimbal(message: JsonObject, data: JsonObject) {
        val tid = message.get("tid")?.asStringOrNull().orEmpty()
        val bid = message.get("bid")?.asStringOrNull().orEmpty()
        val payloadIndex = data.first("payload_index", "payloadIndex")?.asStringOrNull().orEmpty()
        val payloadPosition = data.first("payload_position", "payloadPosition")?.asIntOrNull()
        val resetMode = data.first("reset_mode", "resetMode")?.asIntOrNull()
        fun trace(success: Boolean, reason: String) {
            AppLog.i(
                TAG,
                "gimbal_reset tid=$tid bid=$bid payload_index=$payloadIndex reset_mode=$resetMode success=$success reason=$reason"
            )
        }

        if (payloadPosition != MAIN_GIMBAL_POSITION) {
            trace(false, "unsupported payload_position=$payloadPosition")
            return
        }
        val gimbalIndex = payloadIndex.toGimbalIndexOrNull()
        if (gimbalIndex != ComponentIndexType.LEFT_OR_MAIN) {
            trace(false, "unknown or non-main payload_index")
            return
        }
        val resetType = when (resetMode) {
            RESET_MODE_FORWARD -> GimbalResetType.PITCH_YAW
            RESET_MODE_DOWN -> GimbalResetType.PITCH_UP_OR_DOWN
            else -> null
        }
        if (resetType == null) {
            trace(false, "unsupported reset_mode=$resetMode")
            return
        }
        if (!flightRepository.flightControllerConnection.value) {
            trace(false, "aircraft unavailable")
            return
        }
        val gimbalConnected = runCatching {
            KeyManager.getInstance().getValue(KeyTools.createKey(GimbalKey.KeyConnection, gimbalIndex)) as? Boolean
        }.getOrNull()
        if (gimbalConnected != true) {
            trace(false, "main gimbal unavailable")
            return
        }

        KeyManager.getInstance().performAction(
            KeyTools.createKey(GimbalKey.KeyGimbalReset, gimbalIndex),
            resetType,
            object : CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                override fun onSuccess(result: EmptyMsg?) {
                    trace(true, "reset completed")
                }

                override fun onFailure(error: IDJIError) {
                    trace(false, "MSDK reset failed: ${error.description()}")
                }
            }
        )
    }

    private fun <T> setFlightValue(
        key: DJIKeyInfo<T>,
        value: T,
        field: String,
        onSuccess: (() -> Unit)? = null
    ) {
        KeyManager.getInstance().setValue(KeyTools.createKey(key), value, object : CommonCallbacks.CompletionCallback {
            override fun onSuccess() {
                AppLog.i(TAG, "set $field success value=$value")
                refreshFlightConfig()
                onSuccess?.invoke()
            }

            override fun onFailure(error: IDJIError) {
                AppLog.w(TAG, "set $field failed: ${error.description()}")
            }
        })
    }

    private fun updateSnapshot(transform: FlightConfigSnapshot.() -> FlightConfigSnapshot) {
        _snapshot.value = _snapshot.value.transform()
    }

    private fun List<PayloadWidget>?.toPsdkWidgetValues(): List<Map<String, Int>> =
        orEmpty().map { widget ->
            mapOf(
                "widgetIndex" to widget.widgetIndex,
                "widgetValue" to widget.widgetValue
            )
        }

    /** Preserve all MSDK fields for non-list widget descriptors while omitting null/empty values. */
    private fun MutableMap<String, Any>.putWidgetInfoIfPresent(name: String, value: Any?) {
        val json = value?.let { GsonSingleton.gson.toJsonTree(it) }
            ?.takeIf { it.isJsonObject && it.asJsonObject.entrySet().isNotEmpty() }
            ?: return
        put(name, json)
    }

    private fun FailsafeAction.toOsdValue(): String = when (this) {
        FailsafeAction.HOVER -> "HOVER"
        FailsafeAction.GOHOME -> "GO_HOME"
        FailsafeAction.LANDING -> "LAND"
        else -> name
    }

    private fun JsonObject.first(vararg keys: String): JsonElement? = keys.firstNotNullOfOrNull { key -> get(key) }
    private fun JsonElement.asIntOrNull(): Int? = runCatching { asInt }.getOrNull()
    private fun JsonElement.asBooleanOrNull(): Boolean? = runCatching {
        if (isJsonPrimitive && asJsonPrimitive.isNumber) asInt != 0 else asBoolean
    }.getOrNull()
    private fun JsonElement.asStringOrNull(): String? = runCatching { asString }.getOrNull()
    private fun JsonElement.asJsonObjectOrNull(): JsonObject? = takeIf { isJsonObject }?.asJsonObject

    /** The final segment is the MSDK component index; preceding segments remain model-agnostic. */
    private fun String.toGimbalIndexOrNull(): ComponentIndexType? {
        val parts = split('-')
        if (parts.size != 3 || parts.any { it.toIntOrNull() == null }) return null
        return ComponentIndexType.find(parts.last().toInt())
            .takeUnless { it == ComponentIndexType.UNKNOWN }
    }

    private data class FlightConfigSnapshot(
        val heightLimit: Int? = null,
        val distanceLimitEnabled: Boolean? = null,
        val distanceLimit: Int? = null,
        val goHomeHeight: Int? = null,
        val failsafeAction: String? = null,
        val lowBatteryWarningThreshold: Int? = null,
        val seriousLowBatteryWarningThreshold: Int? = null,
        val horizontalObstacleEnabled: Boolean = false,
        val upwardObstacleEnabled: Boolean = false,
        val downwardObstacleEnabled: Boolean = false
    )

    private companion object {
        const val TAG = "ZkFlightConfig"
        const val METHOD_FLIGHT_CONTROLLER_SET_DISTANCE_LIMIT = "flight_controller_set_distance_limit"
        const val METHOD_PSDK_WIDGET_VALUE_SET = "psdk_widget_value_set"
        const val METHOD_GIMBAL_RESET = "gimbal_reset"
        const val MAIN_GIMBAL_POSITION = 0
        const val RESET_MODE_FORWARD = 0
        const val RESET_MODE_DOWN = 3
    }
}
