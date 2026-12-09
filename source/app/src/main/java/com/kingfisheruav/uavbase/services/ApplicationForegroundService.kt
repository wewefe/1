package com.kingfisheruav.uavbase.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.ZkApplication
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.repository.FlightRepository
import com.kingfisheruav.uavbase.repository.MsgSyncRepository
import com.kingfisheruav.uavbase.repository.PayloadRepository
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.ConstantUtil.NOTIFICATION_CHANNEL_ID
import com.kingfisheruav.uavbase.utils.ConstantUtil.NOTIFICATION_CHANNEL_NAME
import dagger.hilt.android.AndroidEntryPoint
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.payload.PayloadCenter
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/**
 * 前台服务：应用位于后台时继续运行，用户移除最近任务时停止。
 */
@AndroidEntryPoint
class ApplicationForegroundService:Service() {

    @Inject
    lateinit var msdkRepository: MsdkRepository
    // 注入msdkRepository
    @Inject
    lateinit var flightRepository: FlightRepository

    @Inject
    lateinit var mqttManager: MqttManager

    @Inject
    lateinit var payloadRepository: PayloadRepository

    @Inject
    lateinit var uavProductHandleService: UavProductHandleService

    @Inject
    lateinit var msgSyncRepository: MsgSyncRepository

    @Inject
    lateinit var zkTelemetryScheduler: ZkTelemetryScheduler

    @Inject
    lateinit var foregroundMqttDispatcher: ForegroundMqttDispatcher

    @Inject
    lateinit var zkLiveStreamCoordinator: ZkLiveStreamCoordinator

    @Inject
    lateinit var serverConfigCoordinator: ServerConfigCoordinator

    private val TAG = this::class.simpleName
    private val mqttDownlinkListener: (String, org.eclipse.paho.client.mqttv3.MqttMessage) -> Unit = { topic, message ->
        foregroundMqttDispatcher.onMessage(topic, message)
    }

    // 周期
    private val scope = CoroutineScope(Dispatchers.IO + Job())

    // 是否还在运行
    private var isRunning = true
    private var exitCleanupDone = false
    // handler处理器
    private val handler = Handler(Looper.getMainLooper())
    // 周期执行
    private val PER_1_SECOND = 1000L// 1秒周期
    private val PER_5_SECOND = 5000L // 5秒周期

    // 已经注册监听器的负载位置shuzu
    private val HAVE_REGISTER_LISTEN_COMPONENT_INDEX_LIST = mutableListOf<ComponentIndexType>()

    private var payloadUpdateJob: Job? = null
    private var lastHandleTime = 0L

    /**
     * 日志清理相关常量
     */
    private val PREFS_NAME = "clean_prefs"
    private val KEY_LAST_CLEAN = "last_clean_time"
    private val CLEAN_INTERVAL_MILLIS = 30 * 60 * 1000L // 30分钟


    // 周期执行1秒
    private val runnablePer5Second = object: Runnable{
        override fun run() {
            if(!isRunning) {
                return
            }
            handleActionPer5()
            handler.postDelayed(this, PER_5_SECOND)
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppLog.i(TAG, "onCreate pid=${android.os.Process.myPid()} flightRepository=$flightRepository")
        // 创建前台服务通知
        val notification = createNotification()
        // 启动前台服务
        startForeground(1001, notification)
        msdkRepository.onProjectTelemetryStarted()

        // 执行日志清理
        triggerClearLogFile(application)

        mqttManager.addMessageListener(mqttDownlinkListener)
        mqttManager.reconnectMqtt({})
        serverConfigCoordinator.start()
        zkTelemetryScheduler.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        AppLog.i(
            TAG,
            "onStartCommand pid=${android.os.Process.myPid()} action=${intent?.action} startId=$startId flags=$flags"
        )

        //启动周期任务
        handler.removeCallbacks(runnablePer5Second)
        handler.post(runnablePer5Second)
        zkTelemetryScheduler.start()

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        AppLog.i(TAG, "onTaskRemoved: stopping foreground service")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacks(runnablePer5Second)
        mqttManager.removeMessageListener(mqttDownlinkListener)
        shutdownForAppExit()
        zkTelemetryScheduler.shutdownForAppExit()
        zkLiveStreamCoordinator.shutdownForAppExit()
        serverConfigCoordinator.shutdownForAppExit()
        zkTelemetryScheduler.stop()
        zkLiveStreamCoordinator.stopForServiceDestroy()
        serverConfigCoordinator.stopForServiceDestroy()
        scope.cancel()
        runCatching {
            msdkRepository.onProjectTelemetryStopped()
        }.onFailure {
            AppLog.e(TAG, "Telemetry shutdown failure: ${it.message}")
        }
        AppLog.i(TAG, "onDestroy pid=${android.os.Process.myPid()}")
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    /**
     * 与旧 data/{dataId} 链路一致：后台时保持发送，任务真正退出时
     * 统一释放所有发送链路，再结束进程。
     */
    private fun shutdownForAppExit() {
        if (exitCleanupDone) return
        exitCleanupDone = true
        runCatching {
            payloadRepository.shutdownForAppExit()
        }.onFailure {
            AppLog.e(TAG, "payload shutdown on app exit failure: ${it.message}", it)
        }
        runCatching {
            mqttManager.shutdownForAppExit()
        }.onFailure {
            AppLog.e(TAG, "mqtt shutdown on app exit failure: ${it.message}", it)
        }
    }

    /**
     * 触发日志目录清理
     */
    private fun triggerClearLogFile(context: Context) {
        var lastCleanTime = (SharedPreferencesManager.getStringData(PREFS_NAME+KEY_LAST_CLEAN) ?: "0").toLong();
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastCleanTime >= CLEAN_INTERVAL_MILLIS) {
            // 执行清理
            try {
                val logsDir = File(context.getExternalFilesDir(null), "LOG/CSDK/Logs")
                if (!logsDir.exists()) {
                    return
                }
                logsDir.listFiles()?.forEach { file ->
                    if (file.isFile) {
                        file.delete()
                    }
                }
            } catch (ignore:Exception){

            }
            SharedPreferencesManager.setStringData(PREFS_NAME+KEY_LAST_CLEAN, currentTime.toString())
        }
    }

    // 5秒执行一次的方法
    fun handleActionPer5() {
        scope.launch {
            msgSyncRepository.handleMqttMessageRetry()
        }
    }


    fun createNotification():Notification{
        // 创建通知
        val channelName = NOTIFICATION_CHANNEL_NAME
        val notificationText = "Ch4 Assistant run in background"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                channelName,
                NotificationManager.IMPORTANCE_LOW
            )
            channel.setSound(null, null)
            channel.description = NOTIFICATION_CHANNEL_NAME
            val notificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }

        // 创建通知
        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("Ch4 Assistant")
            .setContentText(notificationText)
            .setSmallIcon(R.drawable.uav_icon_v3)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT) // 设置通知优先级
            .setAutoCancel(false)
            .build()
    }


}
