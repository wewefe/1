package com.kingfisheruav.uavbase.repository

import dji.sdk.keyvalue.value.common.MultiControlChannel
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import com.kingfisheruav.uavbase.repository.DeviceInfoRepository.RemoteControllerBasicInfo
import javax.inject.Inject

class TelemetryRepository @Inject constructor(
    private val flightRepository: FlightRepository,
    private val flightConfigCoordinator: com.kingfisheruav.uavbase.services.ZkFlightConfigCoordinator,
) {

    private companion object {
        private const val TOPO_DOMAIN_REMOTE_CONTROLLER = "2"
        private const val TOPO_DOMAIN_AIRCRAFT = "0"
        private const val UNKNOWN_TOPO_TYPE = 0
        private const val DEFAULT_AIRCRAFT_OSD_ATTITUDE_WINDOW_MS = 2_000L
    }

    private var lastAircraftOsdTimestamp: Long = 0L

    fun buildRemoteControllerOsdData(
        rcSn: String,
        remoteControllerInfo: RemoteControllerBasicInfo,
        remoteChannelTag: MultiControlChannel? = null
    ): Map<String, Any> {
        val uavInfo = flightRepository.uavInfo.value
        val channel = remoteChannelTag ?: flightRepository.remoteChannelTag.value ?: MultiControlChannel.CHANNEL_A
        return mutableMapOf<String, Any>(
            "sn" to rcSn,
            "timestamp" to System.currentTimeMillis(),
            "device_model_key" to topoModelKey(
                TOPO_DOMAIN_REMOTE_CONTROLLER,
                remoteControllerTopoType(remoteControllerInfo),
                0
            ),
            "device_type_name" to remoteControllerInfo.type?.toString().orEmpty(),
            "control_mode" to channel.toTopoControlMode(),
            "uavConnection" to uavInfo.uavConnection,
            "rc_battery" to mapOf(
                "percent" to uavInfo.rcBatteryPercent,
                "second_percent" to uavInfo.rcSecondBatteryPercent
            ),
            "live_stream" to mapOf(
                "is_streaming" to uavInfo.cIsLiveStreaming,
                "payload_index" to uavInfo.cVideoIndex,
                "quality" to uavInfo.cVideoQuality,
                "type" to uavInfo.cVideoType
            ),
            "airlink" to mapOf(
                "connection" to uavInfo.airLinkConnection,
                "type" to uavInfo.airLinkType,
                "signal_quality" to uavInfo.airLinkSignalQuality,
                "dynamic_data_rate" to uavInfo.airLinkDynamicDataRate,
                "frequency_band" to uavInfo.airLinkFrequencyBand,
                "channel_selection_mode" to uavInfo.airLinkChannelSelectionMode,
                "bandwidth" to uavInfo.airLinkBandwidth,
                "frequency_point" to uavInfo.airLinkFrequencyPoint,
                "wlm_link_quality_level" to uavInfo.airLinkWlmLinkQualityLevel
            )
        ).apply {
            putIfNotBlank("firmware_version", remoteControllerInfo.firmwareVersion.orEmpty())
            putIfNotBlank("remote_controller_type", remoteControllerInfo.type?.toString().orEmpty())
        }
    }

    fun buildAircraftOsdData(
        topoAircraftSn: String,
        rawAircraftSn: String,
        aircraftType: Int,
        payloadSns: List<String>,
        availableCameraIndexes: List<ComponentIndexType> = emptyList()
    ): Map<String, Any> {
        val uavInfo = flightRepository.uavInfo.value
        val osdTimestamp = System.currentTimeMillis()
        val previousOsdTimestamp = lastAircraftOsdTimestamp
        val aircraftIsFlying = flightRepository.isFlying.value
        val attitudeSamples = if (aircraftIsFlying) {
            flightRepository.consumeAircraftOsdAttitudeSamples(
                if (previousOsdTimestamp > 0L) previousOsdTimestamp else osdTimestamp - DEFAULT_AIRCRAFT_OSD_ATTITUDE_WINDOW_MS,
                osdTimestamp
            )
        } else {
            lastAircraftOsdTimestamp = 0L
            emptyList()
        }
        if (aircraftIsFlying) {
            lastAircraftOsdTimestamp = osdTimestamp
        }

        return mutableMapOf<String, Any>(
            "sn" to topoAircraftSn,
            "raw_sn" to rawAircraftSn,
            "timestamp" to osdTimestamp,
            "device_model_key" to topoModelKey(
                TOPO_DOMAIN_AIRCRAFT,
                aircraftType,
                0
            ),
            "device_type_name" to flightRepository.aircraftTypeDisplayName(),
            "position" to mapOf(
                "longitude" to uavInfo.lon,
                "latitude" to uavInfo.lat,
                "height" to uavInfo.alt,
                "have_position_info" to uavInfo.havePositionInfo
            ),
            "attitude" to mapOf(
                "yaw" to uavInfo.yaw,
                "roll" to uavInfo.roll,
                "pitch" to uavInfo.pitch
            ),
            "velocity" to mapOf(
                "x" to uavInfo.velocityX,
                "y" to uavInfo.velocityY,
                // DJI reports velocity in NED coordinates (down is positive); the OSD protocol
                // uses upward-positive vertical speed.
                "z" to -uavInfo.velocityZ
            ),
            "gps" to mapOf(
                "count" to uavInfo.gpsCount,
                "state" to uavInfo.gpsState
            ),
            "rtk" to mapOf(
                "state" to uavInfo.rtkState,
                "count" to uavInfo.rtkCount,
                "position_status" to uavInfo.rtkPositionStatus
            ),
            "battery" to listOf(
                mapOf(
                    "index" to 0,
                    "connection" to uavInfo.batteryLeftConnection,
                    "percent" to uavInfo.batteryLeftPercent,
                    "voltage" to uavInfo.batteryLeftVoltage
                ),
                mapOf(
                    "index" to 1,
                    "connection" to uavInfo.batteryRightConnection,
                    "percent" to uavInfo.batteryRightPercent,
                    "voltage" to uavInfo.batteryRightVoltage
                )
            ),
            "gimbal" to mapOf(
                "yaw" to uavInfo.gimbalYaw,
                "roll" to uavInfo.gimbalRoll,
                "pitch" to uavInfo.gimbalPitch,
                "heading_yaw" to uavInfo.gimbalHeadingYaw
            ),
            "wind" to mapOf(
                "speed" to (uavInfo.windSpeed ?: 0.0),
                "direction" to (uavInfo.windDirection ?: 0)
            ),
            "live_stream" to mapOf(
                "is_streaming" to uavInfo.cIsLiveStreaming,
                "payload_index" to uavInfo.cVideoIndex,
                "quality" to uavInfo.cVideoQuality,
                "type" to uavInfo.cVideoType,
                // DJI ComponentIndexType is the aircraft camera position.
                "camera_indexes" to availableCameraIndexes.map { it.name },
                "camera_positions" to availableCameraIndexes.map {
                    mapOf("index" to it.name, "value" to it.value())
                }
            ),
            "payload_sns" to payloadSns
        ).apply {
            put("flight_config", flightConfigCoordinator.buildFlightConfigOsd())
            put("psdk_settings", flightConfigCoordinator.buildPsdkSettingsOsd())
            putIfNotBlank("firmware_version", flightRepository.productFirmwareVersion.value.ifBlank {
                flightRepository.flightControllerFirmwareVersion.value
            })
            putIfNotBlank("product_firmware_version", flightRepository.productFirmwareVersion.value)
            putIfNotBlank("flight_controller_firmware_version", flightRepository.flightControllerFirmwareVersion.value)
            putIfNotBlank("uav_state", uavInfo.uavState)
            putIfNotBlank("uav_warning_state", uavInfo.uavWarningState)
            if (aircraftIsFlying) {
                put(
                    "attitude_detail",
                    mapOf(
                        "reference_time" to "osd_timestamp",
                        "samples" to attitudeSamples.map {
                            mapOf(
                                "mi" to (osdTimestamp - it.recordTime).toInt().coerceAtLeast(0),
                                "lon" to it.lon,
                                "lat" to it.lat,
                                "alt" to it.alt,
                                "uy" to it.yaw,
                                "ur" to it.roll,
                                "up" to it.pitch,
                                "gy" to it.gimbalYaw,
                                "gr" to it.gimbalRoll,
                                "gp" to it.gimbalPitch,
                                "ghy" to it.gimbalHeadingYaw
                            )
                        }
                    )
                )
            }
        }
    }

    private fun remoteControllerTopoType(info: RemoteControllerBasicInfo): Int {
        return info.type
            ?.takeIf { it != RemoteControllerType.NONE && it != RemoteControllerType.UNKNOWN }
            ?.value()
            ?: UNKNOWN_TOPO_TYPE
    }

    private fun MultiControlChannel.toTopoControlMode(): String {
        return when (this) {
            MultiControlChannel.CHANNEL_B -> "B"
            else -> "A"
        }
    }

    private fun topoModelKey(domain: String, type: Int, subType: Int): String {
        return "$domain-$type-$subType"
    }

    private fun MutableMap<String, Any>.putIfNotBlank(key: String, value: String) {
        if (value.isNotBlank()) {
            put(key, value)
        }
    }
}
