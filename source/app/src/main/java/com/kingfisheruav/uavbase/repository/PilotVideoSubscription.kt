package com.kingfisheruav.uavbase.repository

import android.os.RemoteException
import com.kingfisheruav.uavbase.utils.AppLog
import dji.open.pilot.base.ICameraStreamManager
import dji.open.pilot.base.callback.ICameraStreamListener
import dji.open.pilot.client.manager.liveView.RemoteDJIVideoManager
import dji.sdk.keyvalue.key.AirLinkKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.airlink.VideoSourceEntity
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.v5.manager.KeyManager
import dji.v5.manager.datacenter.MediaDataCenter

internal fun supportsPilotVideoReplay(sdkArtifact: String, pilotSession: Long): Boolean =
    when (sdkArtifact) {
        "com.dji:dji-sdk-v5-aircraft:5.21.0" -> pilotSession > 0L
        "aircraft-release-5.21.0_beta2_2456_sec.aar" -> pilotSession > 1L
        else -> false
    }

internal fun <T : Any> hasExclusivePilotChannel(camera: T?, channel: Int,
                                                sources: List<Pair<T?, Int?>>, listenerCount: Int): Boolean {
    if (camera == null || listenerCount != 1) return false
    return sources.any { it.first == camera && it.second == channel } &&
        sources.none { (index, id) -> (index == camera && id != channel) || (id == channel && index != camera) }
}

/**
 * Compatibility with the 5.21.0 release and beta2 (2456) Pilot bridges.
 * updateDelegate() retains the SDK's local listener set, so adding a second local listener can
 * skip registration with the new process. Replay only this plugin's own existing callback.
 */
internal object PilotVideoSubscription {
    fun sources(): List<Pair<ComponentIndexType?, Int?>> {
        val sources = KeyManager.getInstance().getValue(KeyTools.createKey(AirLinkKey.KeyLiveVideoSource)).orEmpty()
        val manager = MediaDataCenter.getInstance().cameraStreamManager
        return sources.map { live ->
            val info = live.basicInfo ?: return@map null to live.channelId
            val copy = VideoSourceEntity(info.sourceId, info.majorType, info.minorType, info.position, info.componentId)
            manager.updateSource(copy)
            copy.position to live.channelId
        }
    }

    fun restore(cameras: Set<ComponentIndexType>, exclusive: Boolean = false,
                checkConsumers: () -> Boolean = { true },
                stillEligible: () -> Boolean = { true }): Set<ComponentIndexType> {
        if (cameras.isEmpty()) return emptySet()
        val restored = mutableSetOf<ComponentIndexType>()
        try {
            val mapped = sources()
            val channels = mapped.filter { it.first in cameras }.mapNotNull { it.second }.distinct()
            val bridge = RemoteDJIVideoManager.getInstance()
            if (!checkConsumers()) return emptySet()
            synchronized(bridge) {
                // These two handles and the active subscription table are private to this SDK build.
                // Match by exact type and fail closed if an updated SDK changes its layout.
                val fields = RemoteDJIVideoManager::class.java.declaredFields
                fun read(type: Class<*>): Any? = fields.singleOrNull { it.type == type }?.let {
                    it.isAccessible = true
                    it.get(bridge)
                }
                val service = read(ICameraStreamManager::class.java) as? ICameraStreamManager
                val callback = read(ICameraStreamListener::class.java) as? ICameraStreamListener
                val subscriptions = read(Map::class.java) as? Map<*, *>
                if (service == null || callback == null || subscriptions == null || !service.asBinder().isBinderAlive) {
                    AppLog.w("PreviewOutputs", "Pilot video registration unavailable")
                    return emptySet()
                }
                val activeChannels = channels.filter { channel ->
                    val listeners = subscriptions[channel] as? Set<*>
                    return@filter !listeners.isNullOrEmpty() && (!exclusive ||
                        hasExclusivePilotChannel(cameras.singleOrNull(), channel, mapped, listeners.size))
                }
                AppLog.i("PreviewOutputs", "restore Pilot video cameras=$cameras sources=$mapped channels=$activeChannels")
                for (channel in activeChannels) {
                    if (!stillEligible()) break
                    service.unregisterCameraStreamListener(channel, callback)
                    service.registerCameraStreamListener(channel, callback)
                    restored.addAll(mapped.filter { it.second == channel }.mapNotNull { it.first }.filter { it in cameras })
                }
            }
        } catch (error: RemoteException) {
            AppLog.w("PreviewOutputs", "Pilot video service disconnected: ${error.javaClass.simpleName}")
        } catch (error: ReflectiveOperationException) {
            AppLog.w("PreviewOutputs", "Pilot video registration incompatible: ${error.javaClass.simpleName}")
        } catch (error: RuntimeException) {
            AppLog.w("PreviewOutputs", "Pilot video registration failed: ${error.javaClass.simpleName}")
        }
        return restored
    }
}
