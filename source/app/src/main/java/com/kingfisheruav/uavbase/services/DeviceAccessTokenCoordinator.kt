package com.kingfisheruav.uavbase.services

import com.google.gson.JsonParser
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.DeviceAccessTokenStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Retrieves the short-lived device HTTP token over MQTT. Tokens are never persisted or logged. */
@Singleton
class DeviceAccessTokenCoordinator @Inject constructor(private val mqttManager: MqttManager) {
    private val requestMutex = Mutex()
    @Volatile private var pendingRequest: PendingRequest? = null

    suspend fun ensureValidToken(forceRefresh: Boolean = false): Boolean {
        if (!forceRefresh && DeviceAccessTokenStore.authorizationValue() != null) return true
        return requestMutex.withLock {
            if (!forceRefresh && DeviceAccessTokenStore.authorizationValue() != null) return@withLock true
            requestToken()
        }
    }

    fun onMqttMessage(topic: String, payload: String) {
        if (!topic.endsWith("/auth/requests_reply")) return
        AppLog.i(TAG, "device auth reply received topic=$topic payload=${payloadForLog(payload)}")
        val root = parseObject(payload) ?: run {
            AppLog.w(TAG, "ignore device auth reply: invalid JSON")
            return
        }
        if (root.get("method")?.asString != MqttManager.METHOD_DEVICE_ACCESS_TOKEN_GET) {
            AppLog.w(TAG, "ignore device auth reply: unexpected method=${root.get("method")?.asString}")
            return
        }
        val pending = pendingRequest ?: return
        if (root.get("tid")?.asString != pending.tid) return
        val data = root.getAsJsonObject("data")
        if (data == null) {
            pending.completion.complete(TokenReply(false, "missing data"))
            return
        }
        if (data.get("success")?.asBoolean != true) {
            pending.completion.complete(TokenReply(false, data.get("message")?.asString))
            return
        }
        val token = data.firstString("access_token", "accessToken").orEmpty()
        if (token.isBlank()) {
            pending.completion.complete(TokenReply(false, "missing access token"))
            return
        }
        pending.completion.complete(
            TokenReply(
                success = true,
                accessToken = token,
                tokenType = data.firstString("token_type", "tokenType"),
                expiresInSeconds = data.firstLong("expires_in", "expiresIn") ?: 0L
            )
        )
    }

    private suspend fun requestToken(): Boolean {
        val gatewaySn = mqttManager.currentGatewaySn() ?: return false
        repeat(MAX_ATTEMPTS) { attempt ->
            val request = PendingRequest(UUID.randomUUID().toString(), CompletableDeferred())
            pendingRequest = request
            val sent = mqttManager.requestDeviceAccessToken(gatewaySn, request.tid, ConfigConstant.appVersion)
            AppLog.i(TAG, "device_access_token_get request attempt=${attempt + 1} tid=${request.tid} sent=$sent")
            if (!sent) {
                pendingRequest = null
                AppLog.w(TAG, "device token publish failed attempt=${attempt + 1}")
                return@repeat
            }
            val reply = withTimeoutOrNull(REQUEST_TIMEOUT_MS) { request.completion.await() }
            if (pendingRequest === request) pendingRequest = null
            if (reply?.success == true) {
                DeviceAccessTokenStore.update(reply.accessToken!!, reply.tokenType, reply.expiresInSeconds)
                return true
            }
            if (reply != null) {
                AppLog.w(TAG, "device token rejected: ${reply.message}")
                return false
            }
            AppLog.w(TAG, "device token timeout attempt=${attempt + 1}")
        }
        return false
    }

    private fun payloadForLog(payload: String): String {
        val safeRoot = parseObject(payload)?.deepCopy()
            ?: return "<invalid JSON, bytes=${payload.toByteArray().size}>"
        safeRoot.getAsJsonObject("data")?.let { data ->
            (data.get("access_token") ?: data.get("accessToken"))?.takeIf { it.isJsonPrimitive }?.let { token ->
                val value = token.asString
                val masked = when {
                    value.length <= 8 -> "****"
                    else -> "${value.take(4)}****${value.takeLast(4)}"
                }
                if (data.has("access_token")) data.addProperty("access_token", masked)
                else data.addProperty("accessToken", masked)
            }
        }
        return safeRoot.toString()
    }

    private fun parseObject(payload: String) = runCatching {
        var element = JsonParser.parseString(payload)
        if (element.isJsonPrimitive && element.asJsonPrimitive.isString) {
            element = JsonParser.parseString(element.asString)
        }
        element.takeIf { it.isJsonObject }?.asJsonObject
    }.getOrNull()

    private fun com.google.gson.JsonObject.firstString(vararg names: String): String? = names
        .firstNotNullOfOrNull { name -> get(name)?.takeIf { it.isJsonPrimitive }?.asString }

    private fun com.google.gson.JsonObject.firstLong(vararg names: String): Long? = names
        .firstNotNullOfOrNull { name -> runCatching { get(name)?.takeIf { it.isJsonPrimitive }?.asLong }.getOrNull() }

    private data class PendingRequest(val tid: String, val completion: CompletableDeferred<TokenReply>)
    private data class TokenReply(
        val success: Boolean,
        val message: String? = null,
        val accessToken: String? = null,
        val tokenType: String? = null,
        val expiresInSeconds: Long = 0L
    )

    private companion object {
        const val TAG = "DeviceAccessToken"
        const val REQUEST_TIMEOUT_MS = 5_000L
        const val MAX_ATTEMPTS = 2
    }
}
