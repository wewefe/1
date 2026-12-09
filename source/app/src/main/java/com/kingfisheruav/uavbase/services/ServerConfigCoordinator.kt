package com.kingfisheruav.uavbase.services

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kingfisheruav.uavbase.repository.FlightRepository
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.DeviceAccessTokenStore
import com.kingfisheruav.uavbase.utils.RetrofitClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/** Obtains and persists the HTTP endpoint used by resource APIs such as waylines and KMZ files. */
@Singleton
class ServerConfigCoordinator @Inject constructor(
    private val mqttManager: MqttManager,
    private val flightRepository: FlightRepository,
    private val authService: AuthService,
    private val deviceAccessTokenCoordinator: DeviceAccessTokenCoordinator
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val requestMutex = Mutex()
    private val started = AtomicBoolean(false)
    private val deviceBound = AtomicBoolean(false)
    private val httpConfigReady = AtomicBoolean(false)
    private val httpConfigReadyState = kotlinx.coroutines.flow.MutableStateFlow(false)
    @Volatile private var pendingRequest: PendingRequest? = null
    private var mqttConnectionJob: Job? = null
    private var flightConnectionJob: Job? = null

    fun start() {
        if (!started.compareAndSet(false, true)) return
        mqttConnectionJob = scope.launch {
            mqttManager.mqttConnectState.filter { it }.collect { refresh("mqtt_connected") }
        }
        flightConnectionJob = scope.launch {
            flightRepository.flightControllerConnection.filter { it }.collect { refresh("flight_connected") }
        }
        scope.launch {
            val bound = authService.checkDeviceBindingState().isSuccess
            if (bound) {
                AppLog.i(TAG, "stored device binding detected; request server config")
                onDeviceBindingChanged(true)
            } else {
                AppLog.i(TAG, "skip server config request until device binding is confirmed")
            }
        }
    }

    /** Called after the MQTT binding-status flow confirms a bound or unbound device. */
    fun onDeviceBindingChanged(isBound: Boolean) {
        if (isBound) {
            if (deviceBound.getAndSet(true)) {
                AppLog.i(TAG, "device binding already confirmed; keep current server config request")
                return
            }
            httpConfigReady.set(false)
            httpConfigReadyState.value = false
            DeviceAccessTokenStore.clear()
            AppLog.i(TAG, "device binding confirmed; request server config")
            refresh("binding_confirmed")
        } else {
            deviceBound.set(false)
            httpConfigReady.set(false)
            httpConfigReadyState.value = false
            DeviceAccessTokenStore.clear()
            pendingRequest?.completion?.cancel()
            pendingRequest = null
            AppLog.i(TAG, "device binding cleared; skip server config requests")
        }
    }

    fun stopForServiceDestroy() {
        // Keep the singleton ready for a recreated foreground service, but do not retain a stale request.
        pendingRequest?.completion?.cancel()
        pendingRequest = null
    }

    fun shutdownForAppExit() {
        pendingRequest?.completion?.cancel()
        pendingRequest = null
        mqttConnectionJob?.cancel()
        flightConnectionJob?.cancel()
    }

    fun refresh(reason: String) {
        scope.launch {
            if (!deviceBound.get()) {
                AppLog.i(TAG, "skip server config request before device binding reason=$reason")
                return@launch
            }
            requestMutex.withLock {
                requestServerConfig(reason)
            }
        }
    }

    /** Re-fetches the cloud HTTP configuration after an HTTP connection is refused. */
    suspend fun refreshAfterHttpConnectionRefused(): Boolean {
        if (!deviceBound.get()) {
            AppLog.w(TAG, "skip HTTP connection recovery before device binding")
            return false
        }
        return requestMutex.withLock {
            requestServerConfig("http_connection_refused")
        }
    }

    /** Resource HTTP requests are allowed only after this process receives server_config_get after binding. */
    fun hasValidHttpConfig(): Boolean = deviceBound.get() && httpConfigReady.get()

    /**
     * Wait for the MQTT-provided cloud endpoint before issuing an HTTP request.
     * This prevents callers from falling back to the locally configured server address.
     */
    suspend fun awaitValidHttpConfig(timeoutMillis: Long = REQUEST_TIMEOUT_MS): Boolean {
        if (hasValidHttpConfig()) return true
        return withTimeoutOrNull(timeoutMillis) {
            httpConfigReadyState.filter { it }.first()
            hasValidHttpConfig()
        } ?: false
    }

    fun onMqttMessage(topic: String, payload: String) {
        if (!topic.endsWith("/config/requests_reply")) return
        val root = runCatching { JsonParser.parseString(payload).asJsonObject }.getOrNull() ?: return
        if (root.get("method")?.asString != MqttManager.METHOD_SERVER_CONFIG_GET) return
        AppLog.i(TAG, "server_config_get reply topic=$topic payload=$payload")
        val tid = root.get("tid")?.asString ?: return
        val pending = pendingRequest ?: return
        if (pending.tid != tid) {
            AppLog.w(TAG, "ignore server config reply with unmatched tid=$tid")
            return
        }
        val data = root.getAsJsonObject("data")
        if (data == null) {
            pending.completion.complete(ServerConfigReply(false, "missing data"))
            return
        }
        val success = data.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
        if (!success) {
            pending.completion.complete(ServerConfigReply(false, data.get("message")?.asString))
            return
        }
        // Cloud replies use snake_case; retain camelCase support for existing deployments.
        val apiBaseUrl = data.firstString("api_base_url", "apiBaseUrl").orEmpty().trim()
        val apiPrefix = data.firstString("api_prefix", "apiPrefix").orEmpty().trim()
        if (apiBaseUrl.isBlank()) {
            pending.completion.complete(ServerConfigReply(false, "missing apiBaseUrl"))
            return
        }
        pending.completion.complete(
            ServerConfigReply(
                true,
                apiBaseUrl = apiBaseUrl,
                apiPrefix = apiPrefix,
                tenantCode = data.firstString("tenant_code", "tenantCode"),
                workspaceId = data.firstString("workspace_id", "workspaceId")
            )
        )
    }

    private suspend fun requestServerConfig(reason: String): Boolean {
        val gatewaySn = mqttManager.currentGatewaySn()
        if (gatewaySn.isNullOrBlank()) {
            AppLog.i(TAG, "skip server config request without gateway SN reason=$reason")
            return false
        }
        repeat(MAX_ATTEMPTS) { attempt ->
            val tid = UUID.randomUUID().toString()
            val completion = CompletableDeferred<ServerConfigReply>()
            val request = PendingRequest(tid, completion)
            pendingRequest = request
            val sent = mqttManager.requestServerConfig(gatewaySn, tid, ConfigConstant.appVersion)
            if (!sent) {
                pendingRequest = null
                AppLog.w(TAG, "server config publish failed attempt=${attempt + 1} reason=$reason")
                if (attempt == MAX_ATTEMPTS - 1) return false
                delay(RETRY_DELAY_MS)
                return@repeat
            }
            val reply = withTimeoutOrNull(REQUEST_TIMEOUT_MS) { completion.await() }
            if (pendingRequest === request) pendingRequest = null
            when {
                reply?.success == true -> {
                    ConfigConstant.applyCloudHttpConfig(
                        reply.apiBaseUrl!!,
                        reply.apiPrefix.orEmpty(),
                        reply.tenantCode,
                        reply.workspaceId
                    )
                    RetrofitClient.updateRetrofit()
                    httpConfigReady.set(true)
                    httpConfigReadyState.value = true
                    AppLog.i(TAG, "server config updated httpBaseUrl=${ConfigConstant.httpBaseUrl}")
                    AppLog.i(TAG, "server config succeeded; request device_access_token_get")
                    val tokenReady = deviceAccessTokenCoordinator.ensureValidToken(forceRefresh = true)
                    AppLog.i(TAG, "device_access_token_get completed success=$tokenReady")
                    return true
                }
                reply != null -> {
                    // The server explicitly rejected the request: preserve a previously valid configuration.
                    AppLog.w(TAG, "server config rejected: ${reply.message}")
                    return false
                }
                else -> AppLog.w(TAG, "server config timeout attempt=${attempt + 1} reason=$reason")
            }
        }
        return false
    }

    private data class PendingRequest(val tid: String, val completion: CompletableDeferred<ServerConfigReply>)

    private fun JsonObject.firstString(vararg names: String): String? = names
        .firstNotNullOfOrNull { name -> get(name)?.takeIf { it.isJsonPrimitive }?.asString }

    private data class ServerConfigReply(
        val success: Boolean,
        val message: String? = null,
        val apiBaseUrl: String? = null,
        val apiPrefix: String? = null,
        val tenantCode: String? = null,
        val workspaceId: String? = null
    )

    private companion object {
        const val TAG = "ServerConfigCoordinator"
        const val REQUEST_TIMEOUT_MS = 5_000L
        const val RETRY_DELAY_MS = 200L
        const val MAX_ATTEMPTS = 2
    }
}
