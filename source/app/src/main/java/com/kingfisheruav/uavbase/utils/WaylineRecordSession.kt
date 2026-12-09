package com.kingfisheruav.uavbase.utils

import com.kingfisheruav.uavbase.db.entity.WaypointRecordDO

/**
 * 缓存一次航线执行的开始记录。
 *
 * 进入航线时快照一次历史版本，结束前保持不变。
 */
class WaylineRecordSession {
    companion object {
        private const val VERSION_PREFIX = "wayline:"
    }

    private var enteredRecord: WaypointRecordDO? = null
    private var standaloneVersionKey: String? = null

    @Synchronized
    fun markEntered(record: WaypointRecordDO): Boolean {
        enteredRecord?.takeIf {
            it.waypointKey == record.waypointKey && it.waypointStatus == 0
        }?.let {
            return false
        }
        enteredRecord = record
        return true
    }

    @Synchronized
    fun resolveVersionKey(
        waypointKey: String,
        nowMillis: Long,
        preferredVersionKey: String? = null
    ): String {
        enteredRecord?.takeIf { it.waypointKey == waypointKey }?.let {
            return it.versionKey
        }
        standaloneVersionKey?.let {
            return it
        }
        return (preferredVersionKey?.takeIf { it.isNotBlank() }
            ?: "$VERSION_PREFIX$nowMillis:$waypointKey").also {
            standaloneVersionKey = it
        }
    }

    @Synchronized
    fun resolveFinishRecord(finishCandidate: WaypointRecordDO): WaypointRecordDO {
        val startRecord = enteredRecord
        enteredRecord = null
        standaloneVersionKey = null
        return if (startRecord != null && startRecord.waypointKey == finishCandidate.waypointKey) {
            startRecord.copy(
                waypointStatus = finishCandidate.waypointStatus,
                endOrderId = finishCandidate.endOrderId,
                updateAt = finishCandidate.updateAt
            )
        } else {
            finishCandidate
        }
    }

    @Synchronized
    fun clear() {
        enteredRecord = null
        standaloneVersionKey = null
    }
}
