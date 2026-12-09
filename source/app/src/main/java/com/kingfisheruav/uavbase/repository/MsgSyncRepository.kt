package com.kingfisheruav.uavbase.repository

import android.content.Context
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.services.MessageRetryService
import com.kingfisheruav.uavbase.services.MqttManager
import com.kingfisheruav.uavbase.utils.AppLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 消息同步处理仓库
 *
 * 处理内容：
 * 1. mqtt 甲烷消息自动监测重发
 */
@Singleton
class MsgSyncRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val mqttManager: MqttManager,
    private val messageRetryService: MessageRetryService,
    ) {
    companion object {
        private const val TAG = "MsgSyncRepository"
    }

    // 监听器holder
    private val baseHolder = Any()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 是否正在处理mqtt消息
     */
    private var isHandlingMqttMsg = false

    /**
     * 剩余的mqtt消息待处理数量
     */
    private val _remainToProcessNum = MutableStateFlow<Int>(0)
    val remainToProcessNum: StateFlow<Int> = _remainToProcessNum.asStateFlow()

    /**
     * 处理mqtt消息自动重发
     */
    suspend fun handleMqttMessageRetry() {
        if (isHandlingMqttMsg) {
            return
        }
        // 判断mqtt连接状态，如果连接了则开始上传
        if (!mqttManager.mqttConnectState.value) {
            return
        }
        isHandlingMqttMsg = true
        val syncClearVersion = messageRetryService.currentPendingSyncClearVersion()
        try {
            // 查询待同步服务端数据
            var waitSyncData = withContext(Dispatchers.IO) {
                messageRetryService.waitSyncAllMqttData()
            }
//        AppLog.d(TAG, "waitsyncMqttData $waitSyncData")
            for (msgRetryDO in waitSyncData) {
                if (syncClearVersion != messageRetryService.currentPendingSyncClearVersion()) {
                    AppLog.i(TAG, "stop mqtt retry because pending sync data was cleared")
                    break
                }
                // 处理mqtt发送
                handleMqttMessageRetry(msgRetryDO)
            }
            // 查询mqtt消息的剩余未处理消息
            waitSyncData = withContext(Dispatchers.IO) {
                messageRetryService.waitSyncAllMqttData()
            }
            _remainToProcessNum.value = waitSyncData.size
            // 执行补发，如果成功则删除
            // 成功则定义成功统计数量，用于viewmodel订阅修改成功数量
        } finally {
            isHandlingMqttMsg = false
        }
    }


    /**
     * 为mqtt消息添加重试标识
     */
    private fun addRetryTag(message:String):String {
        return message.substring(0, message.length-1)+",\"rt\":1}"
    }
    /**
     * 补充发送mqtt消息
     */
    fun handleMqttMessageRetry(messageRetryDO: MessageRetryDO):Boolean {
        AppLog.i(TAG, "start:message $messageRetryDO")
        if(messageRetryDO.mqttMessage == null || !listOf("data","imdata","sdata").contains(messageRetryDO.mqttType)) {
            // 删除这条记录
            runBlocking {
                messageRetryService.delete(messageRetryDO)
            }
            AppLog.i(TAG, "delete:with empty message ${messageRetryDO.id}")
            return false
        }
        val pubState = if(messageRetryDO.mqttTopic?.isNotBlank() == true)
            mqttManager.publicMessageSync(messageRetryDO.mqttTopic!!, addRetryTag(messageRetryDO.mqttMessage!!))
        else
            mqttManager.syncPubDataMsg(addRetryTag(messageRetryDO.mqttMessage!!), messageRetryDO.dataId)
        if (!pubState) {
            // 更新重试次数
            runBlocking {
                messageRetryService.incrementRetryNum(messageRetryDO)
            }
            AppLog.i(TAG, "incrementRetryNum:with error $pubState ${messageRetryDO.id}")
        } else {
            runBlocking {
                messageRetryService.delete(messageRetryDO)
            }
            AppLog.i(TAG, "delete:with success ${messageRetryDO.id}")
        }
        return pubState
    }
}
