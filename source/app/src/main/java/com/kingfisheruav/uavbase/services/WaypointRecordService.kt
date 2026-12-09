package com.kingfisheruav.uavbase.services

import android.content.Context
import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.db.entity.WaypointRecordDO
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConstantUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Objects
import javax.inject.Inject

class WaypointRecordService @Inject constructor(private val uavDatabase: UavDatabase,
                                                private val mqttManager: MqttManager,
                                                @ApplicationContext private val context: Context
    ){

    private val recordMutex = Mutex()

    /**
     * 查询已存在的数据
     */
    suspend fun queryData(versionKey:String, waypointKey:String):WaypointRecordDO? {
        return uavDatabase.waypointRecordDao().queryData(versionKey, waypointKey,null);
    }

    /**
     * 查询已存在的数据
     */
    suspend fun queryDataWithStatus(versionKey:String, waypointKey:String, waypointStatus:Int):WaypointRecordDO? {
        return uavDatabase.waypointRecordDao().queryData(versionKey, waypointKey,waypointStatus);
    }

    /**
     * 航线/记录关系初始化
     */
    suspend fun init(waypointRecordDO: WaypointRecordDO) {
        recordMutex.withLock {
            val existWaypointRecordDO = queryDataWithStatus(waypointRecordDO.versionKey, waypointRecordDO.waypointKey, 0)
            if (!Objects.isNull(existWaypointRecordDO)) {
                // 存在则不写入
                return
            }
            // 创建
            waypointRecordDO.createAt = System.currentTimeMillis()
            uavDatabase.waypointRecordDao().save(waypointRecordDO)
            // 发送mqtt消息
            mqttManager.syncProductEvent(waypointRecordDO, ConstantUtil.MQTT_METHOD_SYNC_WAYPOINT_RECORD)
            AppLog.d("WaypointRecordService", "WaypointRecordService init $waypointRecordDO")
        }
    }

    suspend fun updateStatus(waypointRecordDO: WaypointRecordDO ) {
        recordMutex.withLock {
            waypointRecordDO.updateAt = System.currentTimeMillis()
            val existWaypointRecordDO = queryDataWithStatus(waypointRecordDO.versionKey, waypointRecordDO.waypointKey, 0)
            if (Objects.isNull(existWaypointRecordDO)) {
                AppLog.d("WaypointRecordService", "WaypointRecordService ignore finish without active record $waypointRecordDO")
                return
            } else {
                // 更新
                uavDatabase.waypointRecordDao().updateStatus(existWaypointRecordDO!!.waypointRecordId!!, waypointRecordDO.waypointStatus, waypointRecordDO.endOrderId ?: 0, waypointRecordDO.updateAt!!)
                // 发送mqtt消息
                existWaypointRecordDO.updateAt = waypointRecordDO.updateAt
                existWaypointRecordDO.waypointStatus = waypointRecordDO.waypointStatus
                existWaypointRecordDO.endOrderId = waypointRecordDO.endOrderId
                mqttManager.syncProductEvent(existWaypointRecordDO, ConstantUtil.MQTT_METHOD_SYNC_WAYPOINT_RECORD)
            }
        }
    }

    suspend fun waypointRecordListWithVersion(versionKeys: List<String>):List<WaypointRecordDO> {
        return uavDatabase.waypointRecordDao().queryListWithVersion(versionKeys);
    }
}
