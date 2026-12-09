package com.kingfisheruav.uavbase.services

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.repository.FlightRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles the cloud-side selection of the App's client control target.
 *
 * This is deliberately an App-local selection only.  It must not be mapped to
 * DJI flight-controller, remote-controller, or payload control authority APIs.
 */
@Singleton
class ClientControlAuthorityCoordinator @Inject constructor(
    private val mqttManager: MqttManager,
    private val flightRepository: FlightRepository
) {
    private val lock = Any()
    private val replyCache = object : LinkedHashMap<String, Reply>(IDEMPOTENCY_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Reply>?): Boolean =
            size > IDEMPOTENCY_CACHE_SIZE
    }

    private val _clientControlTargetDeviceCode = MutableStateFlow<String?>(null)
    /** The aircraft currently selected as this App client's control target. */
    val clientControlTargetDeviceCode: StateFlow<String?> = _clientControlTargetDeviceCode.asStateFlow()

    fun onMqttMessage(topic: String, payload: String) {
        val request = parseRequest(payload)
        validateTopicGateway(topic, request)?.let { topicFailure ->
            publishReply(topic, topicFailure)
            return
        }
        val reply = synchronized(lock) {
            val idempotencyKey = request.tid?.takeIf { it.isNotBlank() }
                ?.let { tid -> request.bid?.takeIf { it.isNotBlank() }?.let { bid -> "$tid\u0000$bid" } }
            idempotencyKey?.let(replyCache::get) ?: handleRequest(request).also {
                if (idempotencyKey != null) replyCache[idempotencyKey] = it
            }
        }
        publishReply(topic, reply)
    }

    private fun handleRequest(request: Request): Reply {
        if (request.method != METHOD_CONTROL_AUTHORITY_SET) {
            return request.failure(ERROR_INVALID_METHOD, "unsupported method")
        }
        if (request.tid.isNullOrBlank() || request.bid.isNullOrBlank()) {
            return request.failure(ERROR_MISSING_TRANSACTION_ID, "tid and bid are required")
        }
        if (request.protocolVersion != PROTOCOL_VERSION) {
            return request.failure(ERROR_INVALID_PROTOCOL_VERSION, "data.protocolVersion must be $PROTOCOL_VERSION")
        }
        if (request.controlScope != CONTROL_SCOPE_CLIENT) {
            return request.failure(ERROR_INVALID_CONTROL_SCOPE, "data.controlScope must be $CONTROL_SCOPE_CLIENT")
        }
        if (request.action !in setOf(ACTION_ACQUIRE, ACTION_RELEASE)) {
            return request.failure(ERROR_INVALID_ACTION, "data.action must be acquire or release")
        }
        if (request.deviceCode.isNullOrBlank()) {
            return request.failure(ERROR_INVALID_DEVICE_CODE, "data.deviceCode is required")
        }

        val currentAircraftDeviceCode = flightRepository.aircraftSn.value
            .trim()
            .takeIf { it.isNotBlank() }
            ?.let { "RC_$it" }
        if (currentAircraftDeviceCode == null || request.deviceCode != currentAircraftDeviceCode) {
            return request.failure(ERROR_DEVICE_NOT_FOUND, "deviceCode is not the current aircraft")
        }

        if (request.action == ACTION_ACQUIRE) {
            _clientControlTargetDeviceCode.value = currentAircraftDeviceCode
            return request.success("client control target acquired")
        }

        if (_clientControlTargetDeviceCode.value == currentAircraftDeviceCode) {
            _clientControlTargetDeviceCode.value = null
        }
        return request.success("client control target released")
    }

    /** Validate before the idempotency cache so a cached reply cannot bypass gateway isolation. */
    private fun validateTopicGateway(topic: String, request: Request): Reply? {
        val gatewaySn = controlRequestGatewaySn(topic)
            ?: return request.failure(ERROR_INVALID_TOPIC_GATEWAY, "topic is not a control request topic")
        if (gatewaySn != mqttManager.currentGatewaySn()) {
            return request.failure(ERROR_INVALID_TOPIC_GATEWAY, "topic gatewaySn does not match the current gateway")
        }
        return null
    }

    private fun publishReply(requestTopic: String, reply: Reply) {
        val data = JsonObject().apply {
            addProperty("success", reply.success)
            addProperty("deviceCode", reply.deviceCode ?: "")
            addProperty("action", reply.action ?: "")
            addProperty("message", reply.message)
            addProperty("errorCode", reply.errorCode)
        }
        val root = JsonObject().apply {
            addProperty("tid", reply.tid ?: "")
            addProperty("bid", reply.bid ?: "")
            addProperty("method", reply.method ?: "")
            add("data", data)
        }
        mqttManager.publicMessageSync("${requestTopic}_reply", GsonSingleton.gson.toJson(root))
    }

    private fun parseRequest(payload: String): Request {
        val root = runCatching {
            var value = JsonParser.parseString(payload)
            if (value.isJsonPrimitive && value.asJsonPrimitive.isString) value = JsonParser.parseString(value.asString)
            value.takeIf { it.isJsonObject }?.asJsonObject
        }.getOrNull()
        val data = root?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
        return Request(
            tid = root.string("tid"),
            bid = root.string("bid"),
            method = root.string("method"),
            protocolVersion = data.string("protocolVersion"),
            action = data.string("action"),
            controlScope = data.string("controlScope"),
            deviceCode = data.string("deviceCode")
        )
    }

    private fun controlRequestGatewaySn(topic: String): String? =
        CONTROL_REQUEST_TOPIC.matchEntire(topic)?.groupValues?.get(1)

    private fun JsonObject?.string(name: String): String? =
        this?.get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

    private data class Request(
        val tid: String?,
        val bid: String?,
        val method: String?,
        val protocolVersion: String?,
        val action: String?,
        val controlScope: String?,
        val deviceCode: String?
    ) {
        fun success(message: String) = Reply(tid, bid, method, true, deviceCode, action, message, ERROR_NONE)
        fun failure(errorCode: String, message: String) = Reply(tid, bid, method, false, deviceCode, action, message, errorCode)
    }

    private data class Reply(
        val tid: String?,
        val bid: String?,
        val method: String?,
        val success: Boolean,
        val deviceCode: String?,
        val action: String?,
        val message: String,
        val errorCode: String
    )

    companion object {
        const val METHOD_CONTROL_AUTHORITY_SET = "control_authority_set"
        const val PROTOCOL_VERSION = "1.0"
        const val CONTROL_SCOPE_CLIENT = "client"
        const val ACTION_ACQUIRE = "acquire"
        const val ACTION_RELEASE = "release"

        private const val IDEMPOTENCY_CACHE_SIZE = 256
        private val CONTROL_REQUEST_TOPIC = Regex("zk/thing/product/([^/]+)/control/requests")
        private const val ERROR_NONE = ""
        private const val ERROR_INVALID_TOPIC_GATEWAY = "INVALID_TOPIC_GATEWAY"
        private const val ERROR_INVALID_METHOD = "INVALID_METHOD"
        private const val ERROR_MISSING_TRANSACTION_ID = "MISSING_TRANSACTION_ID"
        private const val ERROR_INVALID_PROTOCOL_VERSION = "INVALID_PROTOCOL_VERSION"
        private const val ERROR_INVALID_ACTION = "INVALID_ACTION"
        private const val ERROR_INVALID_CONTROL_SCOPE = "INVALID_CONTROL_SCOPE"
        private const val ERROR_INVALID_DEVICE_CODE = "INVALID_DEVICE_CODE"
        private const val ERROR_DEVICE_NOT_FOUND = "DEVICE_NOT_FOUND"
    }
}
