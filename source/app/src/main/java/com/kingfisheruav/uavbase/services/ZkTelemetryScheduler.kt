package com.kingfisheruav.uavbase.services

import com.kingfisheruav.uavbase.repository.DeviceInfoRepository
import com.kingfisheruav.uavbase.repository.FlightRepository
import com.kingfisheruav.uavbase.repository.PayloadRepository
import com.kingfisheruav.uavbase.repository.StreamRepository
import com.kingfisheruav.uavbase.repository.TelemetryRepository
import com.kingfisheruav.uavbase.utils.AppLog
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.PayloadKey
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.product.ProductType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 前台服务拥有的周期性 zk 消息调度器。
 * MQTTManager 只负责传输，本类负责 OSD 周期和数据快照。
 */
@Singleton
class ZkTelemetryScheduler @Inject constructor(
    private val mqttManager: MqttManager,
    private val deviceInfoRepository: DeviceInfoRepository,
    private val flightRepository: FlightRepository,
    private val payloadRepository: PayloadRepository,
    private val telemetryRepository: TelemetryRepository,
    private val streamRepository: StreamRepository
) {
    companion object {
        private const val RC_OSD_INTERVAL_MS = 2_000L
        private const val AIRCRAFT_OSD_INTERVAL_MS = 2_000L
        private const val UNKNOWN_TOPO_TYPE = 0
    }

    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var rcJob: Job? = null
    private var aircraftJob: Job? = null
    private var topologyJob: Job? = null

    @Synchronized
    fun start() {
        if (rcJob?.isActive == true && aircraftJob?.isActive == true) return
        if (!scope.isActive) {
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        }
        stopJobs()
        AppLog.i("ZkTelemetryScheduler", "start foreground zk telemetry jobs")
        rcJob = scope.launch { runRemoteControllerOsd() }
        aircraftJob = scope.launch { runAircraftOsd() }
    }

    fun stop() {
        stopJobs()
        topologyJob?.cancel()
        topologyJob = null
        AppLog.i("ZkTelemetryScheduler", "stop foreground zk telemetry jobs")
    }

    fun scheduleTopology(delayMillis: Long, task: suspend () -> Unit) {
        topologyJob?.cancel()
        topologyJob = scope.launch {
            delay(delayMillis)
            task()
        }
    }

    fun cancelTopology() {
        topologyJob?.cancel()
        topologyJob = null
    }

    fun shutdownForAppExit() {
        stopJobs()
        topologyJob?.cancel()
        topologyJob = null
        scope.cancel()
        AppLog.i("ZkTelemetryScheduler", "shutdown foreground zk telemetry scheduler")
    }

    private fun stopJobs() {
        rcJob?.cancel()
        aircraftJob?.cancel()
        rcJob = null
        aircraftJob = null
    }

    private suspend fun runRemoteControllerOsd() {
        delay(RC_OSD_INTERVAL_MS)
        while (scope.isActive) {
            var sn = ""
            try {
                val info = deviceInfoRepository.currentRemoteControllerBasicInfo(true)
                sn = info.sn.orEmpty()
                if (sn.isNotBlank() && mqttManager.mqttConnectState.value) {
                    val data = telemetryRepository.buildRemoteControllerOsdData(sn, info)
                    if (!mqttManager.syncThingProductOsd(sn, data)) {
                        AppLog.w("ZkTelemetryScheduler", "remote controller osd send failed sn=$sn")
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.e("ZkTelemetryScheduler", "remote controller osd error sn=$sn", e)
            }
            delay(RC_OSD_INTERVAL_MS)
        }
    }

    private suspend fun runAircraftOsd() {
        delay(AIRCRAFT_OSD_INTERVAL_MS)
        while (scope.isActive) {
            var topoSn = ""
            try {
                val rawSn = flightRepository.aircraftSn.value
                val aircraftType = flightRepository.productType.value
                    .takeIf { it != ProductType.UNKNOWN && it != ProductType.UNRECOGNIZED }
                    ?.value() ?: UNKNOWN_TOPO_TYPE
                topoSn = rawSn.cleanTopoSn()?.let { "RC_$it" }.orEmpty()
                if (topoSn.isNotBlank() && aircraftType > UNKNOWN_TOPO_TYPE && mqttManager.mqttConnectState.value) {
                    val payloadSns = payloadRepository.payloadMap.value.values
                        .filter { it.isConnected && it.isReady }
                        .mapNotNull { it.resolveTopoPayloadSn() }
                    val data = telemetryRepository.buildAircraftOsdData(
                        topoAircraftSn = topoSn,
                        rawAircraftSn = rawSn,
                        aircraftType = aircraftType,
                        payloadSns = payloadSns,
                        availableCameraIndexes = streamRepository.availableCameras.value
                    )
                    if (!mqttManager.syncThingProductOsd(topoSn, data)) {
                        AppLog.w("ZkTelemetryScheduler", "aircraft osd send failed sn=$topoSn type=$aircraftType")
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.e("ZkTelemetryScheduler", "aircraft osd error sn=$topoSn", e)
            }
            delay(AIRCRAFT_OSD_INTERVAL_MS)
        }
    }

    private fun com.kingfisheruav.uavbase.models.dto.PayloadDTO.resolveTopoPayloadSn(): String? {
        val componentIndex = componentIndexType
        val keySn = componentIndex?.let { readPayloadSerialNumber(it) }
        return listOf(gimbalSerialNumber, payloadBasicInfo?.serialNumber, keySn)
            .firstOrNull { !it.isNullOrBlank() }
            ?.cleanTopoSn()
            ?: componentIndex?.value()?.toString()?.takeIf { it.isNotBlank() }
    }

    private fun readPayloadSerialNumber(index: ComponentIndexType): String? {
        return runCatching {
            KeyManagerHolder.readPayloadSerialNumber(index)
        }.getOrNull()
    }

    private fun String.cleanTopoSn(): String? = replace("\u0000", "").trim().takeIf { it.isNotBlank() }

    private object KeyManagerHolder {
        fun readPayloadSerialNumber(index: ComponentIndexType): String? {
            return dji.v5.manager.KeyManager.getInstance()
                .getValue(KeyTools.createKey(PayloadKey.KeyPayloadSerialNumber, index))
        }
    }
}
