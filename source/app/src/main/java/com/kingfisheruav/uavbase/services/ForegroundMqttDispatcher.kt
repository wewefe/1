package com.kingfisheruav.uavbase.services

import com.google.gson.JsonParser
import com.kingfisheruav.uavbase.repository.MediaRepository
import com.kingfisheruav.uavbase.utils.AppLog
import org.eclipse.paho.client.mqttv3.MqttMessage
import javax.inject.Inject
import javax.inject.Singleton

/** Single application-level entry point for all enabled MQTT downlink messages. */
@Singleton
class ForegroundMqttDispatcher @Inject constructor(
    private val deviceBindingCoordinator: DeviceBindingCoordinator,
    private val mediaRepository: MediaRepository,
    private val liveStreamCoordinator: ZkLiveStreamCoordinator,
    private val flightConfigCoordinator: ZkFlightConfigCoordinator,
    private val serverConfigCoordinator: ServerConfigCoordinator,
    private val deviceAccessTokenCoordinator: DeviceAccessTokenCoordinator,
    private val clientControlAuthorityCoordinator: ClientControlAuthorityCoordinator
) {
    fun onMessage(topic: String, message: MqttMessage) {
        if (!topic.startsWith("zk/")) return // legacy uav/product and config protocols stay disabled
        val payload = message.payload.toString(Charsets.UTF_8)
        val method = runCatching {
            var element = JsonParser.parseString(payload)
            if (element.isJsonPrimitive && element.asJsonPrimitive.isString) element = JsonParser.parseString(element.asString)
            element.asJsonObject.get("method")?.asString
        }.getOrNull()
        when {
            // Route auth replies by their dedicated topic so Token diagnostics are emitted even
            // when the cloud reply has an unexpected method or malformed payload.
            topic.endsWith("/auth/requests_reply") -> {
                deviceAccessTokenCoordinator.onMqttMessage(topic, payload)
            }
            topic.endsWith("/control/requests") -> {
                clientControlAuthorityCoordinator.onMqttMessage(topic, payload)
            }
            topic.endsWith("/requests_reply") -> when (method) {
                MqttManager.METHOD_GET_DEVICE_BINDING_INFO,
                MqttManager.METHOD_BIND_DEVICE_TO_ORGANIZATION,
                MqttManager.METHOD_BIND_DEVICE_TO_ORGANIZATION_REPLY_LEGACY,
                MqttManager.METHOD_GET_DEVICE_ORGANIZATION_INFO,
                MqttManager.METHOD_GET_DEVICE_ORGANIZATION_INFO_REPLY_LEGACY -> deviceBindingCoordinator.handleReply(topic, payload)
                MqttManager.METHOD_STORAGE_CONFIG_GET -> mediaRepository.handleMediaUploadCredentialReply(topic, payload)
                MqttManager.METHOD_LIVE_STREAM_URL_GET -> liveStreamCoordinator.onMqttMessage(topic, message)
                MqttManager.METHOD_SERVER_CONFIG_GET -> serverConfigCoordinator.onMqttMessage(topic, payload)
                else -> AppLog.i(TAG, "ignore requests_reply method=$method topic=$topic")
            }
            topic.endsWith("/property/set") -> {
                liveStreamCoordinator.onMqttMessage(topic, message)
                flightConfigCoordinator.onMqttMessage(topic, payload)
            }
            topic.endsWith("/status_reply") -> AppLog.i(TAG, "ignore disabled status_reply method=$method topic=$topic")
        }
    }

    companion object { private const val TAG = "ForegroundMqttDispatcher" }
}
