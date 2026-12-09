package com.kingfisheruav.uavbase.repository

import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.utils.AppLog
import dji.sdk.keyvalue.value.remotecontroller.ControlMode
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DeviceInfoRepository @Inject constructor(
    private val msdkRepository: MsdkRepository
) {
    data class RemoteControllerBasicInfo(
        val sn: String? = null,
        val type: RemoteControllerType? = null,
        val controlMode: ControlMode? = null,
        val firmwareVersion: String? = null
    ) {
        val defaultDeviceName: String
            get() {
                val typeName = type
                    ?.takeIf { it != RemoteControllerType.NONE }
                    ?.toString()
                    ?.takeIf { it.isNotBlank() }
                return listOfNotNull(typeName, sn?.takeIf { it.isNotBlank() })
                    .joinToString("-")
            }
    }

    private val _remoteControllerBasicInfo = MutableStateFlow(RemoteControllerBasicInfo())
    val remoteControllerBasicInfo: StateFlow<RemoteControllerBasicInfo> = _remoteControllerBasicInfo.asStateFlow()

    fun currentRemoteControllerBasicInfo(forceRefresh: Boolean = false): RemoteControllerBasicInfo {
        val cachedInfo = _remoteControllerBasicInfo.value
        if (!forceRefresh && !cachedInfo.sn.isNullOrBlank()) {
            return cachedInfo
        }

        msdkRepository.refreshRemoteControllerBasicInfo(forceRefresh)
        val info = RemoteControllerBasicInfo(
            sn = msdkRepository.rcSn.value.takeIf { it.isNotBlank() },
            type = msdkRepository.rcType.value,
            controlMode = msdkRepository.rcControlMode.value,
            firmwareVersion = msdkRepository.rcFirmwareVersion.value.takeIf { it.isNotBlank() }
        )

        if (info != cachedInfo) {
            _remoteControllerBasicInfo.value = info
            AppLog.i(
                "DeviceInfoRepository",
                "remote controller basic info updated sn=${info.sn ?: "<empty>"} type=${info.type ?: "<empty>"} " +
                    "controlMode=${info.controlMode ?: "<empty>"} firmware=${info.firmwareVersion ?: "<empty>"}"
            )
        }
        return info
    }

    fun currentRemoteControllerSn(): String? {
        try {
            return currentRemoteControllerBasicInfo().sn
        } catch (e: Throwable) {
            AppLog.e("DeviceInfoRepository", "get remote controller sn error", e)
            return null
        }
    }
}
