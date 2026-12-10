package com.kingfisheruav.uavbase.repository

import android.os.SystemClock
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.LogUtil
import dji.v5.manager.aircraft.payload.data.PayloadBasicInfo
import dji.v5.manager.aircraft.payload.listener.PayloadBasicInfoListener
import dji.v5.manager.aircraft.payload.listener.PayloadDataListener
import dji.v5.manager.interfaces.IPayloadManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** All registry mutations and deliveries run on the receiver's serial dispatcher. */
internal class MethaneSubscriptions<Index : Any>(
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    val session: Long,
    private val isCurrent: () -> Boolean,
    private val basicInfo: (Index, PayloadBasicInfo, Boolean) -> Unit,
    private val receive: suspend (Port<Index>, ByteArray) -> Unit,
    private val managers: () -> Map<Index, IPayloadManager>,
    private val elapsed: () -> Long = SystemClock::elapsedRealtime
) {
    internal class Port<Index : Any>(val index: Index, val manager: IPayloadManager, val reception: MethaneReception) {
        val fragments = MethaneFrameBuffer()
        lateinit var infoListener: PayloadBasicInfoListener
        lateinit var dataListener: PayloadDataListener
        var previousBytes: ByteArray? = null
        var previousAt = 0L
        var receivedAt = 0L
        var receivedWallTime = 0L
        var positionBinding = 0L
        var positionModel: Pair<String, String>? = null
            private set
        private var positionSerial: String? = null

        fun updatePositionIdentity(model: Pair<String, String>?, serial: String?) {
            if (positionModel != model || positionSerial != serial) {
                positionBinding++
                positionModel = model
                positionSerial = serial
            }
        }
        var online = false
        var reportedName: String? = null
        internal var keyListener: PayloadDataListener? = null
        internal var cancelKeys: (() -> Unit)? = null
        internal var receivingFromKey = false
        var hasDataThisBinding = false
            internal set
    }

    private val ports = mutableMapOf<Index, Port<Index>>()
    private var bindingNumber = 0L
    private data class FailedBind(val manager: IPayloadManager, val count: Int, val reception: MethaneReception, val online: Boolean)
    private val failedBinds = mutableMapOf<Index, FailedBind>()
    operator fun get(index: Index?) = ports[index]

    /** One attempt per binding. An unknown payload can identify itself with a valid protocol frame. */
    fun observeSilentPorts(index: Index?, attach: (Port<Index>, PayloadDataListener) -> Unit,
                           cancel: (Port<Index>) -> Unit) {
        for (port in ports.values) {
            if (index != null && index != port.index) continue
            if (port.hasDataThisBinding || port.cancelKeys != null) continue
            val listener = newDataListener(port, fromKey = true)
            port.keyListener = listener
            port.cancelKeys = { cancel(port) }
            try {
                attach(port, listener)
            } catch (e: Exception) {
                port.keyListener = null
                runCatching { cancel(port) }
                AppLog.w(TAG, "payload key subscription failed port=${port.index}: ${e.message}")
            }
        }
    }

    fun forget(index: Index) {
        failedBinds.remove(index)
        detach(index)
    }

    fun discover() {
        val snapshot = managers().toMap()
        ((ports.keys + failedBinds.keys) - snapshot.keys).forEach(::forget)
        snapshot.forEach { (index, manager) ->
            val failure = failedBinds[index]
            val exhausted = failure?.manager === manager && failure.count >= 3
            if (ports[index]?.manager !== manager && !exhausted) bind(index, manager)
        }
    }

    fun rebind(port: Port<Index>, legacy: Boolean) {
        val manager = managers()[port.index] ?: return
        if (legacy && manager === port.manager) {
            try {
                manager.init()
                manager.removePayloadDataListener(port.dataListener)
                port.fragments.reset()
                port.positionBinding++
                port.dataListener = newDataListener(port)
                manager.addPayloadDataListener(port.dataListener)
            } catch (e: Exception) {
                bindingFailed(port.index, manager, e)
            }
        } else {
            bind(port.index, manager)
        }
    }

    private fun bind(index: Index, manager: IPayloadManager) {
        val old = ports[index]
        // Only a retry against the same manager shares its silence clock and retry budget.
        val previous = old?.takeIf { it.manager === manager }
        val failed = failedBinds[index]?.takeIf { it.manager === manager }
        val clock = previous?.reception ?: failed?.reception ?: MethaneReception(elapsed())
        detach(index)
        val port = Port(index, manager, clock)
        var firstInfo = true
        port.online = previous?.online ?: failed?.online ?: false
        var replay = port.online
        port.infoListener = PayloadBasicInfoListener { info ->
            scope.launch(dispatcher) {
                if (!isCurrent() || ports[index] !== port) return@launch
                // A re-registration may synchronously replay the default offline snapshot.
                // It must not start the physical-unplug timer or end a static capture.
                val defaultReplay = replay && firstInfo && !info.isConnected && info.payloadProductName.isNullOrBlank()
                firstInfo = false
                if (!defaultReplay) {
                    if (info.isConnected && !port.online) {
                        LogUtil.recordLog("payload_online session=$session port=$index model=${info.payloadProductName} firmware=${info.firmwareVersion}")
                    }
                    val model = if (info.isConnected) info.payloadProductName.orEmpty() to info.firmwareVersion.orEmpty() else null
                    port.updatePositionIdentity(model, if (info.isConnected) info.serialNumber else null)
                    port.online = info.isConnected
                    basicInfo(index, info, replay)
                    replay = false
                }
            }
        }
        port.dataListener = newDataListener(port)
        ports[index] = port
        try {
            manager.addPayloadBasicInfoListener(port.infoListener)
            manager.addPayloadDataListener(port.dataListener)
            failedBinds.remove(index)
            LogUtil.recordLog("methane_bound session=$session port=$index binding=${++bindingNumber} managerChanged=${old != null && old.manager !== manager}")
            AppLog.i(TAG, "payload data listener bound payload=$index replace=${old != null} session=$session")
        } catch (e: Exception) {
            bindingFailed(index, manager, e)
        }
    }

    private fun bindingFailed(index: Index, manager: IPayloadManager, error: Exception) {
        val port = ports.getValue(index)
        detach(index)
        val count = failedBinds[index]?.takeIf { it.manager === manager }?.count ?: 0
        failedBinds[index] = FailedBind(manager, count + 1, port.reception, port.online)
        LogUtil.recordLog("methane_bind_failed session=$session port=$index type=${error.javaClass.simpleName}")
    }

    private fun newDataListener(port: Port<Index>, fromKey: Boolean = false): PayloadDataListener {
        val index = port.index
        lateinit var listener: PayloadDataListener
        listener = PayloadDataListener { bytes ->
            if (bytes.isEmpty()) return@PayloadDataListener
            val receivedAt = elapsed()
            val receivedWallTime = System.currentTimeMillis()
            val data = bytes.copyOf()
            scope.launch(dispatcher) {
                if (!isCurrent() || ports[index] !== port) return@launch
                // The first live source owns the byte stream. Never interleave fragments
                // from the manager and the direct key, even when both forward the same packet.
                if (fromKey) {
                    if (port.keyListener !== listener || (!port.receivingFromKey && port.hasDataThisBinding)) return@launch
                    port.receivingFromKey = true
                } else if (port.dataListener !== listener || port.receivingFromKey) return@launch
                port.hasDataThisBinding = true
                val now = elapsed()
                if (port.reception.rawCount == 0L) {
                    LogUtil.recordLog("payload_first_bytes session=$session port=$index elapsed=${now-port.reception.startedAt} source=${if (fromKey) "key" else "manager"}")
                }
                port.reception.raw(now, data.size)
                if (now - port.previousAt < 50 && port.previousBytes?.contentEquals(data) == true) return@launch
                port.previousAt = now
                port.previousBytes = data
                port.receivedAt = receivedAt
                port.receivedWallTime = receivedWallTime
                runCatching { receive(port, data) }.onFailure { AppLog.e(TAG, "payload receive failed index=$index", it) }
            }
        }
        return listener
    }

    private fun detach(index: Index) {
        val port = ports.remove(index) ?: return
        runCatching { port.cancelKeys?.invoke() }
            .onFailure { AppLog.w(TAG, "remove payload keys $index: ${it.message}") }
        runCatching { port.manager.removePayloadBasicInfoListener(port.infoListener) }
            .onFailure { AppLog.w(TAG, "remove basic info listener $index: ${it.message}") }
        runCatching { port.manager.removePayloadDataListener(port.dataListener) }
            .onFailure { AppLog.w(TAG, "remove data listener $index: ${it.message}") }
    }

    fun close() = ports.keys.toList().forEach(::detach)

    private companion object { const val TAG = "PayloadRepository" }
}
