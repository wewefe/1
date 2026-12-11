package com.kingfisheruav.uavbase.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.gson.JsonParser
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.repository.DeviceInfoRepository
import com.kingfisheruav.uavbase.models.dto.ConfigSyncToServerDTO
import com.kingfisheruav.uavbase.models.dto.FlightStateDTO
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import com.kingfisheruav.uavbase.models.dto.MqttVideoRecordStateDTO
import com.kingfisheruav.uavbase.models.dto.StreamingStateDTO
import com.kingfisheruav.uavbase.models.dto.UavProductMqttPayload
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil.NOTIFICATION_CHANNEL_ID
import com.kingfisheruav.uavbase.utils.ConstantUtil.NOTIFICATION_CHANNEL_NAME
import com.kingfisheruav.uavbase.utils.safeLaunch
import com.kingfisheruav.uavbase.utils.safeRun
import com.tencent.bugly.crashreport.CrashReport
import dagger.hilt.android.qualifiers.ApplicationContext
import info.mqtt.android.service.MqttAndroidClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttException
import org.eclipse.paho.client.mqttv3.MqttMessage
import java.util.UUID
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MqttManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val deviceInfoRepository: DeviceInfoRepository
){
    private val TAG = this::class.simpleName
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Paho 的 callback 线程只负责快速入队，不能直接执行业务逻辑。
     * 下行消息目前都是控制/回复消息，不能静默丢弃，因此队列满时记录告警，
     * 让 QoS 1 的 MQTT 重投机制接管，而不是阻塞 Paho callback 线程。
     */
    private val inboundMessageChannel = Channel<InboundMqttMessage>(capacity = 256)

    private var mqttClient: MqttAndroidClient? = null

    private var mqttConnectOptions: MqttConnectOptions? = null;
    private var currentClientId: String? = null
    private val connectLock = Any()
    @Volatile
    private var isConnecting = false
    private val pendingConnectActions = mutableListOf<() -> Unit>()
    private val subscribedTopics = mutableSetOf<String>()

    var messageRetryService:MessageRetryService?=null

//    /**
//     * 数据标识:废弃，使用遥控器SN作为gatewaySn
//     */
//    private var dataId:String? = null


    private var manualClose:Boolean = false

    private val mqttPayloadLogMaxLength = 4000

    /**
     * 重新连接次数
     */
    private var reconnectTime = 1
    private val reconnectScheduled = AtomicBoolean(false)

    // mqtt连接状态：true连接， false断开连接
    private val _mqttConnectState = MutableStateFlow(false)
    val mqttConnectState: StateFlow<Boolean> = _mqttConnectState.asStateFlow()

    /**
     * 重新连接单次延长时间：毫秒
     */
    private val reconnectMilliSecond = 5000L

    companion object {
        // 订阅的topic前缀（后面跟dataId-用户登录的dataId）
        const val SUB_TOPIC_PREFIX = "dsub/{dataId}"
        // 同步甲烷参数配置到云平台
        const val PUB_CONFIG_SYNC_PREFIX = "configsync/{dataId}"
        // 订阅甲烷topic
        const val SUB_TOPIC_METHANE_PREFIX = "config/methane/{dataId}"
        // 订阅配置topic
        const val SUB_TOPIC_CONFIG_PREFIX = "config/{dataId}"
        // 发送的数据topic前缀（后面跟dataId-用户登录的dataId）
        const val PUB_DATA_TOPIC_PREFIX = "data/";
        // 发送的数据topic前缀（后面跟dataId-用户登录的dataId） 图片信息补发
        const val PUB_IMDATA_TOPIC_PREFIX = "imdata/";
        // 发送的数据topic前缀（后面跟dataId-用户登录的dataId）
        const val PUB_SDATA_TOPIC_PREFIX = "sdata/";
        //
        // 发送数据：视频录像状态同步topic前缀（后面跟dataId-用户登录的dataId）
        const val PUB_VIDEO_TOPIC_PREFIX = "videostate/"
        // 发送负载相关的数据
        const val PUB_PAYLOAD_TOPIC_PREFIX = "payload/"

        // 扩展远程控制topic
        // 无人机状态同步osd up
        const val UAV_PRODUCT_OSD_TOPIC = "uav/product/{dataId}/osd"
        //无人机状态变更同步state up
        const val UAV_PRODUCT_STATE_TOPIC = "uav/product/{dataId}/state"
        // 控制命令接受 down
        const val UAV_PRODUCT_SERVICES_TOPIC = "uav/product/{dataId}/services"
        // 控制命令接受-回复 up
        const val UAV_PRODUCT_SERVICES_REPLY_TOPIC = "uav/product/{dataId}/services_reply"
        // 飞行控制 down
        const val UAV_PRODUCT_DRC_DOWN_TOPIC = "uav/product/{dataId}/drc/down"
        // 飞行控制回复 up
        const val UAV_PRODUCT_DRC_UP_TOPIC = "uav/product/{dataId}/drc/up"
        // 航线数据同步 up
        const val UAV_PRODUCT_EVENT_TOPIC = "uav/product/{dataId}/events"

        // 新云平台设备绑定请求 up
        const val THING_PRODUCT_REQUESTS_TOPIC = "zk/thing/product/{gatewaySn}/requests"
        // 新云平台设备绑定请求回复 down
        const val THING_PRODUCT_REQUESTS_REPLY_TOPIC = "zk/thing/product/{gatewaySn}/requests_reply"
        // 新云平台设备拓扑状态 up
        const val SYS_PRODUCT_STATUS_TOPIC = "zk/sys/product/{gatewaySn}/status"
        // 新云平台状态回复 down
        const val SYS_PRODUCT_STATUS_REPLY_TOPIC = "zk/sys/product/{gatewaySn}/status_reply"
        // 新云平台设备OSD up
        const val THING_PRODUCT_OSD_TOPIC = "zk/thing/product/{sn}/osd"
        // 新云平台设备状态变更 up
        const val THING_PRODUCT_STATE_TOPIC = "zk/thing/product/{sn}/state"
        // 新云平台设备事件 up
        const val THING_PRODUCT_EVENTS_TOPIC = "zk/thing/product/{sn}/events"
        // 新云平台设备属性设置 down
        const val THING_PRODUCT_PROPERTY_SET_TOPIC = "zk/thing/product/{gatewaySn}/property/set"
        // App 客户端控制目标设置 down；回复发布到同路径追加 _reply。
        const val THING_PRODUCT_CONTROL_REQUESTS_TOPIC = "zk/thing/product/{gatewaySn}/control/requests"
        // 新云平台 HTTP 服务配置请求 up/down
        const val THING_PRODUCT_CONFIG_REQUESTS_TOPIC = "zk/thing/product/{gatewaySn}/config/requests"
        const val THING_PRODUCT_CONFIG_REQUESTS_REPLY_TOPIC = "zk/thing/product/{gatewaySn}/config/requests_reply"
        const val THING_PRODUCT_AUTH_REQUESTS_TOPIC = "zk/thing/product/{gatewaySn}/auth/requests"
        const val THING_PRODUCT_AUTH_REQUESTS_REPLY_TOPIC = "zk/thing/product/{gatewaySn}/auth/requests_reply"

        const val METHOD_GET_DEVICE_BINDING_INFO = "app_bind_status"
        const val METHOD_BIND_DEVICE_TO_ORGANIZATION = "app_organization_bind"
        const val METHOD_BIND_DEVICE_TO_ORGANIZATION_REPLY_LEGACY = "airport_organization_bind"
        const val METHOD_GET_DEVICE_ORGANIZATION_INFO = "app_organization_get"
        const val METHOD_GET_DEVICE_ORGANIZATION_INFO_REPLY_LEGACY = "airport_organization_get"
        const val METHOD_UPDATE_TOPO = "update_topo"
        const val METHOD_CUSTOM_DATA_TRANSMISSION_FROM_PSDK = "custom_data_transmission_from_psdk"
        const val METHOD_STORAGE_CONFIG_GET = "storage_config_get"
        const val METHOD_FILE_UPLOAD_CALLBACK = "file_upload_callback"
        const val METHOD_PSDK_UI_RESOURCE_UPLOAD_RESULT = "psdk_ui_resource_upload_result"
        const val METHOD_LIVE_STREAM_URL_GET = "live_stream_url_get"
        const val METHOD_LIVE_STREAM_START = "live_stream_start"
        const val METHOD_LIVE_STREAM_STOP = "live_stream_stop"
        const val METHOD_LIVE_STREAM_START_REPLY = "live_stream_start_reply"
        const val METHOD_LIVE_STREAM_STOP_REPLY = "live_stream_stop_reply"
        const val METHOD_SERVER_CONFIG_GET = "server_config_get"
        const val METHOD_DEVICE_ACCESS_TOKEN_GET = "device_access_token_get"

        private val EMPTY_CONNECT_ACTION: () -> Unit = {}
    }

    private val messageListeners = CopyOnWriteArraySet<(String, MqttMessage) -> Unit>()

    fun addMessageListener(listener: (String, MqttMessage) -> Unit) {
        messageListeners.add(listener)
    }

    fun removeMessageListener(listener: (String, MqttMessage) -> Unit) {
        messageListeners.remove(listener)
    }

    init {
        scope.safeLaunch("MqttManager/inboundMessageDispatcher") {
            for (inboundMessage in inboundMessageChannel) {
                messageListeners.forEach { listener ->
                    safeRun("MqttManager/messageListener") {
                        listener(inboundMessage.topic, inboundMessage.message)
                    }
                }
            }
        }
        initMqttClient()
    }

    private fun maskSecret(value: String): String {
        if (value.isBlank()) return "<empty>"
        if (value.length <= 4) return "****"
        return "${value.take(2)}****${value.takeLast(2)}"
    }

    private fun mqttConfigForLog(clientId: String? = null): String {
        return "addr=${ConfigConstant.mqttBaseUrl}, " +
            "username=${ConfigConstant.mqttLoginAccount.ifBlank { "<empty>" }}, " +
            "password=${maskSecret(ConfigConstant.mqttLoginPassword)}, " +
            "passwordLength=${ConfigConstant.mqttLoginPassword.length}, " +
            "clientId=${clientId ?: currentClientId ?: "<not-created>"}, " +
            "deviceId=${deviceInfoRepository.currentRemoteControllerSn() ?: "<empty>"}"
    }

    private fun payloadForLog(payload: String): String {
        return if (payload.length <= mqttPayloadLogMaxLength) {
            payload
        } else {
            "${payload.take(mqttPayloadLogMaxLength)}...<truncated ${payload.length - mqttPayloadLogMaxLength} chars>"
        }
    }

    private fun logMqttSend(stage: String, topic: String, payload: String, qos: Int = 0) {
//        AppLog.i(
//            TAG,
//            "mqtt send $stage topic=$topic qos=$qos bytes=${payload.toByteArray().size} payload=${payloadForLog(payload)}"
//        )
    }

    private fun logMqttReceive(topic: String, message: MqttMessage) {
        val payload = message.payload?.toString(Charsets.UTF_8) ?: ""
        AppLog.i(
            TAG,
            "mqtt receive topic=$topic qos=${message.qos} retained=${message.isRetained} bytes=${message.payload?.size ?: 0} payload=${payloadForLog(payload)}"
        )
    }

//    fun setDataId(dataIdValue:String?) {
//        dataId = dataIdValue
//    }
//    fun getDataId():String?{
//        return dataId
//    }
    private fun mqttClientId():String{
        return deviceInfoRepository.currentRemoteControllerSn() ?: UUID.randomUUID().toString()
    }

    fun createNotification(context: Context): NotificationCompat.Builder {
        val channelId = NOTIFICATION_CHANNEL_ID
        val channelName = NOTIFICATION_CHANNEL_NAME
        val appName = context.getString(R.string.app_name_label)
        val notificationText = "$appName is running"

        // 创建通知渠道
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val notificationManager = context.getSystemService(NotificationManager::class.java)
                val channelClass = NotificationChannel::class.java
                val channelConstructor = channelClass.getConstructor(String::class.java, CharSequence::class.java, Int::class.javaPrimitiveType)
                val channel = channelConstructor.newInstance(channelId, channelName, NotificationManager.IMPORTANCE_DEFAULT)
                channel.setSound(null, null)
                channel.description = "Zk static channel"
                notificationManager.createNotificationChannel(channel)
            } catch (e: Exception) {
                AppLog.e("createNo", "Error creating NotificationChannel: ${e.message}")
            }
        }

        // 创建通知
        val builder = NotificationCompat.Builder(context, channelId)
            .setContentTitle(appName)
            .setContentText(notificationText)
            .setSmallIcon(R.drawable.uav_icon_v3) // 设置通知图标
            .setPriority(NotificationCompat.PRIORITY_DEFAULT) // 设置通知优先级
            .setAutoCancel(false) // 设置点击通知后是否自动取消

        return builder
    }

    fun resetMqttClient() {
        try {
            if (mqttClient != null && mqttClient!!.isConnected) return
            if (mqttClient == null) {
                initMqttClient()
            } else {
                reconnectMqtt({})
            }
        } catch (e:Exception) {
            AppLog.e("mqttManager", "resetMqttClient error", e)
        }
    }

    private fun initMqttClient() {
        manualClose = false
        synchronized(connectLock) {
            isConnecting = false
            pendingConnectActions.clear()
            subscribedTopics.clear()
        }
        // 地址
        val mqttAddr = ConfigConstant.mqttBaseUrl
        // 账号
        val mqttUsername = ConfigConstant.mqttLoginAccount
        // 密码
        val mqttPassword = ConfigConstant.mqttLoginPassword

        // clientId
        val clientId = "AD_"+mqttClientId()
        currentClientId = clientId

        AppLog.i(TAG, "mqtt config init: ${mqttConfigForLog(clientId)}")
        if (mqttAddr == "") {
            AppLog.w(TAG, "mqtt config is empty, skip init: ${mqttConfigForLog(clientId)}")
            return
        }

        mqttConnectOptions = MqttConnectOptions()
        mqttConnectOptions!!.userName = mqttUsername
        mqttConnectOptions!!.password = mqttPassword.toCharArray()

//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
//            val foregroundNotification = createNotification(context)
//
//            mqttClient = MqttAndroidClient(context, mqttAddr, clientId).apply{
//                setForegroundService(foregroundNotification.build())
//            }
//        } else {
            mqttClient = MqttAndroidClient(context, mqttAddr, clientId)
//        }

        mqttClient!!.setCallback(object : MqttCallback {
            override fun connectionLost(cause: Throwable?) {
                AppLog.i(TAG, "connection lost")
                _mqttConnectState.value = false
                synchronized(connectLock) {
                    isConnecting = false
                    subscribedTopics.clear()
                }
                // 重连
                if (!manualClose) {
                    scope.safeLaunch("MqttManager/connectionLostReconnect") {
                        delay(reconnectMilliSecond*reconnectTime)
                        reconnectMqtt({})
                    }
                }
            }

            @Throws(java.lang.Exception::class)
            override fun messageArrived(topic: String, message: MqttMessage) {
//               AppLog.d(TAG, "topic: $topic   message $message ${message.payload.toString(Charsets.UTF_8)}")
                logMqttReceive(topic, message)
                val result = inboundMessageChannel.trySend(InboundMqttMessage(topic, message))
                if (result.isFailure) {
                    AppLog.e(TAG, "mqtt inbound queue is full, message rejected topic=$topic qos=${message.qos}")
                }
            }

            override fun deliveryComplete(token: IMqttDeliveryToken) {
//                AppLog.i(TAG, "msg delivered")
            }
        })

        reconnectMqtt({})
    }

    /**
     * 需要订阅的topic信息
     */
    fun subTopicArray():Array<String> {
        return (dataTopicArray().toList() + deviceReplyTopicArray().toList())
            .distinct()
            .toTypedArray()
    }

    private fun dataTopicArray(): Array<String> {
        // Legacy dataId topics (dsub/config and uav/product commands) are intentionally
        // disabled during the zk protocol migration. Keep their constants and handlers for
        // the future migration, but do not receive or execute them.
        return emptyArray()
    }

    private fun deviceReplyTopicArray(): Array<String> {
        val gatewaySn = deviceInfoRepository.currentRemoteControllerSn()?.takeIf { it.isNotBlank() } ?: return emptyArray()
        return arrayOf(
            THING_PRODUCT_REQUESTS_REPLY_TOPIC.replace("{gatewaySn}", gatewaySn),
            SYS_PRODUCT_STATUS_REPLY_TOPIC.replace("{gatewaySn}", gatewaySn),
            THING_PRODUCT_PROPERTY_SET_TOPIC.replace("{gatewaySn}", gatewaySn),
            THING_PRODUCT_CONTROL_REQUESTS_TOPIC.replace("{gatewaySn}", gatewaySn)
        )
    }

    fun unSubscribeTopic() {
        val topics = dataTopicArray()
        if (topics.isEmpty() || mqttClient == null) {
            AppLog.i(TAG, "no data topic to execute unsubscribed")
            return
        }
        try {
            val doUnSub = fun() {
                AppLog.i(TAG, "mqtt unsubscribe data topics attempt topics=${topics.joinToString(",")}")
                // 订阅配置类数据
                mqttClient!!.unsubscribe(
                    topics, null, object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken) {
                        synchronized(connectLock) {
                            subscribedTopics.removeAll(topics.toSet())
                        }
                        AppLog.i(TAG, "mqtt unsubscribe data topics succeed topics=${topics.joinToString(",")}")
                    }

                    override fun onFailure(asyncActionToken: IMqttToken, exception: Throwable) {
                        AppLog.e(TAG, "mqtt unsubscribe data topics failed topics=${topics.joinToString(",")}", exception)
                    }
                })
            }

            if (!mqttClient!!.isConnected) {
                // 重新连接，传入处理函数
                reconnectMqtt(doUnSub)
//                mqttClient!!.connect(mqttConnectOptions!!)
            } else {
                doUnSub()
            }

        } catch (e: MqttException) {
            e.printStackTrace()
        }
    }

    fun resubscribeDeviceReplyTopic() {
        val topics = deviceReplyTopicArray()
        if (topics.isEmpty() || mqttClient == null) {
            AppLog.i(TAG, "no device reply topic to execute resubscribed")
            return
        }
        try {
            val doSub = fun() { subscribeTopicsIfNeeded(topics, force = true) }

            if (!mqttClient!!.isConnected) {
                reconnectMqtt(doSub)
            } else {
                doSub()
            }
        } catch (e: MqttException) {
            e.printStackTrace()
        }
    }

    fun subscribeTopic() {
        val topics = subTopicArray()
        if (topics.isEmpty() || mqttClient == null) {
            AppLog.i(TAG, "no compare dataId to execute subscribed")
            return
        }
        try {
            val doSub = fun() { subscribeTopicsIfNeeded(topics) }

            if (!mqttClient!!.isConnected) {
                reconnectMqtt(doSub)
//                mqttClient!!.connect(mqttConnectOptions!!,null, )
            } else {
                doSub()
            }

        } catch (e: MqttException) {
            e.printStackTrace()
        }
    }


    fun reconnectMqtt(otherHandler:() -> Unit) {
        if (mqttClient == null) {
            // disconnect() 之后允许同一进程重新进入 App 时重新创建客户端。
            initMqttClient()
            return
        }
        if (mqttConnectOptions == null) {
            AppLog.w(TAG, "mqtt connect options is null, skip reconnect: ${mqttConfigForLog()}")
            return
        }
        if (mqttClient!!.isConnected) {
            _mqttConnectState.value = true
            otherHandler()
            return
        }
        synchronized(connectLock) {
            if (isConnecting) {
                if (otherHandler !== EMPTY_CONNECT_ACTION) {
                    pendingConnectActions.add(otherHandler)
                }
                AppLog.i(TAG, "mqtt connect already in progress, queuedActionCount=${pendingConnectActions.size}")
                return
            }
            isConnecting = true
            if (otherHandler !== EMPTY_CONNECT_ACTION) {
                pendingConnectActions.add(otherHandler)
            }
        }
        if (!mqttClient!!.isConnected) {
            try {
                AppLog.i(TAG, "mqtt connecting: ${mqttConfigForLog()}")
                mqttClient!!.connect(mqttConnectOptions!!, null, object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken) {
                        scope.safeLaunch("MqttManager/reconnectSuccess") {
                            val connected = waitUntilClientConnected()
                            synchronized(connectLock) {
                                isConnecting = false
                            }
                            if (!connected) {
                                AppLog.w(TAG, "connect callback succeed but client did not become connected: ${mqttConfigForLog()}")
                                _mqttConnectState.value = false
                                scheduleReconnect()
                                return@safeLaunch
                            }
                            AppLog.i(TAG, "connect succeed: ${mqttConfigForLog()}")
                            reconnectTime = 1
                            _mqttConnectState.value = true
                            subscribeTopicsIfNeeded(subTopicArray())
                            val actions = synchronized(connectLock) {
                                pendingConnectActions.toList().also { pendingConnectActions.clear() }
                            }
                            actions.forEach { action ->
                                safeRun("MqttManager/pendingConnectAction") {
                                    action()
                                }
                            }
                        }
                    }

                    override fun onFailure(asyncActionToken: IMqttToken, exception: Throwable) {
                        AppLog.e(TAG, "connect failed: ${mqttConfigForLog()}", exception)
                        _mqttConnectState.value = false
                        synchronized(connectLock) {
                            isConnecting = false
                        }
                        scope.safeLaunch("MqttManager/reconnectFailure") {
                            scheduleReconnect()
                        }
                    }
                })
            } catch (e : Exception) {
                synchronized(connectLock) {
                    isConnecting = false
                }
                AppLog.e("mqtt", "mqtt connect error $e", e);
            }
        }
    }

    private suspend fun waitUntilClientConnected(timeoutMillis: Long = 3000L): Boolean {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < timeoutMillis) {
            if (mqttClient?.isConnected == true) {
                return true
            }
            delay(100L)
        }
        return mqttClient?.isConnected == true
    }

    private suspend fun scheduleReconnect() {
        if (manualClose) return
        if (!reconnectScheduled.compareAndSet(false, true)) return
        reconnectTime++
        val delayMillis = reconnectMilliSecond * reconnectTime
        try {
            delay(delayMillis)
            if (manualClose) return
            if (reconnectTime > 60) {
                reconnectTime = 1
            }
            AppLog.e(TAG, "connect retry after $delayMillis millisecond")
            reconnectMqtt(EMPTY_CONNECT_ACTION)
        } finally {
            reconnectScheduled.set(false)
        }
    }

    fun disconnect() {
        manualClose = true
        if (mqttClient == null) {
            return
        }
        try {
            if (mqttClient!!.isConnected) {
                mqttClient!!.disconnect()
            }
            _mqttConnectState.value = false
            synchronized(connectLock) {
                isConnecting = false
                pendingConnectActions.clear()
                subscribedTopics.clear()
            }
            mqttClient = null
        } catch (e:Exception) {
            AppLog.e(TAG, e.toString())
            e.printStackTrace()
        }
    }

    /**
     * 关闭应用进程前释放所有 MQTT 资源。
     *
     * App 进入后台时不能调用此方法；后台发送依赖这个单例继续存活。
     * 只有前台服务收到任务移除/销毁时才调用，确保所有 zk Topic 共用
     * 与旧 data/{dataId} 链路一致的进程退出语义。
     */
    fun shutdownForAppExit() {
        manualClose = true
        disconnect()
        messageListeners.clear()
        AppLog.i(TAG, "mqtt shutdown for app exit")
    }

    private fun subscribeTopicsIfNeeded(topics: Array<String>, force: Boolean = false) {
        val client = mqttClient ?: return
        if (topics.isEmpty()) {
            AppLog.i(TAG, "no topic to subscribe")
            return
        }
        if (!client.isConnected) {
            AppLog.w(TAG, "skip mqtt subscribe because client not connected topics=${topics.joinToString(",")}")
            _mqttConnectState.value = false
            return
        }
        val targetTopics = synchronized(connectLock) {
            if (force) {
                subscribedTopics.removeAll(topics.toSet())
                topics.toList()
            } else {
                topics.filter { !subscribedTopics.contains(it) }
            }
        }
        if (targetTopics.isEmpty()) {
            AppLog.i(TAG, "mqtt subscribe skipped, topics already subscribed=${topics.joinToString(",")}")
            return
        }
        val topicArray = targetTopics.toTypedArray()
        AppLog.i(TAG, "mqtt subscribe attempt force=$force topics=${topicArray.joinToString(",")}")
        client.subscribe(topicArray, topicArray.map { topic -> subscribeQos(topic) }.toIntArray(), null, object : IMqttActionListener {
            override fun onSuccess(asyncActionToken: IMqttToken) {
                synchronized(connectLock) {
                    subscribedTopics.addAll(topicArray)
                }
                AppLog.i(TAG, "mqtt subscribe succeed force=$force topics=${topicArray.joinToString(",")}")
            }

            override fun onFailure(asyncActionToken: IMqttToken, exception: Throwable) {
                AppLog.e(TAG, "mqtt subscribe failed force=$force topics=${topicArray.joinToString(",")}", exception)
            }
        })
    }

    fun publishMessage(topic:String, payload: String) {
        if (mqttClient == null || mqttClient?.isConnected != true) {
            logMqttSend("dropped_not_connected", topic, payload)
            return
        }
        try {
            val doPub = fun() {
                val message = MqttMessage()
                message.payload = payload.toByteArray()
                message.qos = publishQos(topic)
                logMqttSend("attempt_async", topic, payload, message.qos)
                mqttClient!!.publish(topic, message, null, object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken) {
                       logMqttSend("success_async", topic, payload, message.qos)
                    }

                    override fun onFailure(asyncActionToken: IMqttToken, exception: Throwable) {
                       AppLog.e(TAG, "mqtt send failed_async topic=$topic payload=${payloadForLog(payload)}", exception)
                    }
                })
            }

            if (!mqttClient!!.isConnected) {
                reconnectMqtt(doPub)
//                mqttClient!!.connect(mqttConnectOptions!!)
            } else {
                doPub()
            }

        } catch (e: MqttException) {
            AppLog.e(TAG, "mqtt send exception topic=$topic payload=${payloadForLog(payload)}", e)
            e.printStackTrace()
        }
    }

    fun requestDeviceBindingInfo(gatewaySn: String): Boolean {
        return syncThingProductRequest(
            gatewaySn,
            METHOD_GET_DEVICE_BINDING_INFO,
            mapOf(
                "devices" to listOf(
                    mapOf("sn" to gatewaySn)
                )
            )
        )
    }

    fun requestDeviceBindOrganizationInfo(
        gatewaySn: String,
        organizationId: String,
        deviceBindCode: String
    ): Boolean {
        return syncThingProductRequest(
            gatewaySn,
            METHOD_GET_DEVICE_ORGANIZATION_INFO,
            mapOf(
                "device_binding_code" to deviceBindCode,
                "organization_id" to organizationId
            )
        )
    }

    fun bindDeviceToOrganization(
        gatewaySn: String,
        organizationId: String,
        deviceBindCode: String,
        deviceName: String,
        deviceModelKey: String,
        deviceTypeName: String
    ): Boolean {
        return syncThingProductRequest(
            gatewaySn,
            METHOD_BIND_DEVICE_TO_ORGANIZATION,
            mapOf(
                "bind_devices" to listOf(
                    mapOf(
                        "device_binding_code" to deviceBindCode,
                        "device_callsign" to deviceName,
                        "device_model_key" to deviceModelKey,
                        "device_type_name" to deviceTypeName,
                        "organization_id" to organizationId,
                        "sn" to gatewaySn
                    )
                )
            )
        )
    }

    private fun syncThingProductRequest(gatewaySn: String, methodStr: String, data: Any, tid: String? = null): Boolean {
        if (gatewaySn.isBlank()) return false
        val topic = THING_PRODUCT_REQUESTS_TOPIC.replace("{gatewaySn}", gatewaySn)
        val payload = generateUavProductPayload(data, methodStr, tid)
        return publicMessageSync(topic, payload)
    }

    fun requestLiveStreamUrl(gatewaySn: String, tid: String, data: Any): Boolean =
        syncThingProductRequest(gatewaySn, METHOD_LIVE_STREAM_URL_GET, data, tid)

    fun reportLiveStreamResult(gatewaySn: String, method: String, tid: String?, data: Any): Boolean {
        if (gatewaySn.isBlank()) return false
        return publicMessageSync(
            THING_PRODUCT_EVENTS_TOPIC.replace("{sn}", gatewaySn),
            generateUavProductPayload(data, method, tid)
        )
    }

    fun requestMediaUploadCredential(gatewaySn: String, tid: String, data: Any): Boolean {
        if (gatewaySn.isBlank()) return false
        val topic = THING_PRODUCT_REQUESTS_TOPIC.replace("{gatewaySn}", gatewaySn)
        val payload = generateUavProductPayload(data, METHOD_STORAGE_CONFIG_GET, tid)
        return publicMessageSync(topic, payload)
    }

    /**
     * server_config_get 使用独立 Topic，且必须先订阅回复 Topic，再发布 QoS 1、非 retained 请求。
     */
    fun requestServerConfig(gatewaySn: String, tid: String, clientVersion: String?): Boolean {
        if (gatewaySn.isBlank() || tid.isBlank()) return false
        val replyTopic = THING_PRODUCT_CONFIG_REQUESTS_REPLY_TOPIC.replace("{gatewaySn}", gatewaySn)
        if (!subscribeTopicSync(replyTopic)) return false
        val requestData = buildMap<String, String> {
            clientVersion?.takeIf { it.isNotBlank() }?.let { put("clientVersion", it) }
        }
        val payload = GsonSingleton.gson.toJson(
            UavProductMqttPayload(
                tid = tid,
                bid = tid,
                method = METHOD_SERVER_CONFIG_GET,
                data = requestData
            )
        )
        return publicMessageSync(
            THING_PRODUCT_CONFIG_REQUESTS_TOPIC.replace("{gatewaySn}", gatewaySn),
            payload
        )
    }

    fun requestDeviceAccessToken(gatewaySn: String, tid: String, clientVersion: String?): Boolean {
        if (gatewaySn.isBlank() || tid.isBlank()) return false
        val replyTopic = THING_PRODUCT_AUTH_REQUESTS_REPLY_TOPIC.replace("{gatewaySn}", gatewaySn)
        if (!subscribeTopicSync(replyTopic)) return false
        val requestData = buildMap<String, String> {
            clientVersion?.takeIf { it.isNotBlank() }?.let { put("clientVersion", it) }
        }
        val payload = GsonSingleton.gson.toJson(
            UavProductMqttPayload(tid = tid, bid = tid, method = METHOD_DEVICE_ACCESS_TOKEN_GET, data = requestData)
        )
        return publicMessageSync(
            THING_PRODUCT_AUTH_REQUESTS_TOPIC.replace("{gatewaySn}", gatewaySn),
            payload
        )
    }

    fun reportMediaUploadResult(gatewaySn: String, data: Any): Boolean {
        if (gatewaySn.isBlank()) return false
        val topic = THING_PRODUCT_EVENTS_TOPIC.replace("{sn}", gatewaySn)
        val payload = generateUavProductPayload(data, METHOD_FILE_UPLOAD_CALLBACK)
        return publicMessageSync(topic, payload)
    }

    fun reportPsdkUiResourceUploadResult(gatewaySn: String, data: Any): Boolean {
        if (gatewaySn.isBlank()) return false
        val topic = THING_PRODUCT_EVENTS_TOPIC.replace("{sn}", gatewaySn)
        val payload = generateUavProductPayload(data, METHOD_PSDK_UI_RESOURCE_UPLOAD_RESULT)
        return publicMessageSync(topic, payload)
    }

    fun syncUpdateTopo(gatewaySn: String, data: Any): Boolean {
        if (gatewaySn.isBlank()) return false
        val topic = SYS_PRODUCT_STATUS_TOPIC.replace("{gatewaySn}", gatewaySn)
        val payload = generateUavProductPayload(data, METHOD_UPDATE_TOPO)
        return publicMessageSync(topic, payload)
    }

    fun syncThingProductOsd(sn: String, data: Any): Boolean {
        if (sn.isBlank()) return false
        val topic = THING_PRODUCT_OSD_TOPIC.replace("{sn}", sn)
        val payload = generateUavProductPayload(data, null)
        return publicMessageSync(topic, payload)
    }

    fun syncThingProductState(sn: String, data: Any): Boolean {
        if (sn.isBlank()) return false
        val topic = THING_PRODUCT_STATE_TOPIC.replace("{sn}", sn)
        val payload = generateUavProductPayload(data, null)
        return publicMessageSync(topic, payload)
    }

    /**
     * 同步尝试将 MQTT 消息写入客户端发送队列；不等待网络或 Broker 回执。
     *
     * MQTT QoS 0 的完成状态仅表示客户端接受消息，等待其网络完成会在断网或
     * 重连期间阻塞调用线程最多 5 秒，不能用于 OSD、重试和 UI 发起的请求链路。
     */
    fun publicMessageSync(topic:String, payload:String): Boolean{
        val client = mqttClient
        if (client == null || !client.isConnected) {
            logMqttSend("dropped_not_connected_sync", topic, payload)
            return false
        }
        try {
            val message = MqttMessage()
            message.payload = payload.toByteArray()
            message.qos = publishQos(topic)
            message.isRetained = false
            logMqttSend("attempt_sync", topic, payload, message.qos)
            client.publish(topic, message)
            logMqttSend("queued_sync", topic, payload, message.qos)
            return true

        } catch (e:MqttException) {
            AppLog.e(TAG, "mqtt send failed_sync topic=$topic payload=${payloadForLog(payload)}", e)
            return false
        }
    }

    private fun subscribeQos(topic: String): Int {
        // OSD is uplink only. All enabled downlink control/reply topics use QoS 1.
        return if (topic.startsWith("zk/") && !topic.contains("/osd")) 1 else 0
    }

    private fun subscribeTopicSync(topic: String): Boolean {
        val client = mqttClient ?: return false
        if (!client.isConnected) return false
        synchronized(connectLock) {
            if (subscribedTopics.contains(topic)) return true
        }
        return try {
            val token = client.subscribe(topic, 1)
            token.waitForCompletion(5_000L)
            if (!token.isComplete) return false
            synchronized(connectLock) { subscribedTopics.add(topic) }
            AppLog.i(TAG, "mqtt subscribe succeed before config request topic=$topic")
            true
        } catch (error: MqttException) {
            AppLog.e(TAG, "mqtt subscribe failed before config request topic=$topic", error)
            false
        }
    }

    private fun publishQos(topic: String): Int {
        // All uplink messages deliberately use QoS 0. A completed QoS 0 token means the
        // client accepted the message for sending; it is not a broker-delivery guarantee.
        // Immediate local failures (not connected / publish exception) still return false
        // and are persisted by the caller for the existing retry scheduler.
        return 0
    }

    private data class InboundMqttMessage(
        val topic: String,
        val message: MqttMessage
    )

    fun syncPubDataMsg(payload: String, dataIdStr:String?):Boolean {
        val gatewaySn = currentGatewaySn() ?: return false
        val topic = thingProductEventsTopic(gatewaySn)
        val eventPayload = generateThingProductEventPayload(
            gatewaySn,
            METHOD_CUSTOM_DATA_TRANSMISSION_FROM_PSDK,
            payload
        )
        return publicMessageSync(topic, eventPayload)
    }

    fun currentThingProductEventsTopic(): String? {
        return currentGatewaySn()?.let { thingProductEventsTopic(it) }
    }

    fun syncImDataMsg(payload: String, dataIdStr:String?):Boolean {
        val dataIdV = legacyDataId(dataIdStr) ?: return false
        return publicMessageSync(PUB_IMDATA_TOPIC_PREFIX+dataIdV, payload)
    }

    fun syncSDataMsg(payload: String, dataIdStr:String?):Boolean {
        val dataIdV = legacyDataId(dataIdStr) ?: return false
        return publicMessageSync(PUB_SDATA_TOPIC_PREFIX+dataIdV, payload)
    }

    /**
     * 组合不同的topic
     */
    fun pubDataMsg(payload: String) {
        val gatewaySn = currentGatewaySn()
        if (gatewaySn == null) {
           AppLog.d(TAG, "no gateway sn to publish psdk custom data")
            return
        }
        publishMessage(
            thingProductEventsTopic(gatewaySn),
            generateThingProductEventPayload(
                gatewaySn,
                METHOD_CUSTOM_DATA_TRANSMISSION_FROM_PSDK,
                payload
            )
        )
    }
    /**
     * 发送视频状态消息（是否开始录像、结束录像）
     */
    fun pubVideoRecordStateMsg(ch4Record:Ch4PayloadJsonDTO?,recordState:Boolean) {
        try {
            val dataIdV = legacyDataId()
            if (dataIdV == null) {
               AppLog.d(TAG, "no compare dataId to publish message")
                return
            }
            if (ch4Record == null) {
               AppLog.d(TAG, "no compare ch4Record to publish message")
                return
            }
            // 解析version   orderBy
//            val baseList = ch4Record.base.split(",")
            val videoRecordState = MqttVideoRecordStateDTO(
                ch4Record.baseList.get(0), ch4Record.baseList.get(1).toInt(), if (recordState) 1 else 2,
                System.currentTimeMillis()
            )
            publishMessage(PUB_VIDEO_TOPIC_PREFIX+dataIdV, GsonSingleton.gson.toJson(videoRecordState))
        } catch( e:Exception) {
            CrashReport.postCatchedException(e)
            AppLog.e(TAG, "pubVideoRecordStateMsg error $ch4Record $recordState", e)
        }
    }

    fun pubPayloadCameraMsg(obj:Any) {
        try {
            val dataIdV = legacyDataId()
            if (dataIdV == null) {
               AppLog.d(TAG, "no compare dataId to publish message")
                return
            }
            publishMessage(PUB_PAYLOAD_TOPIC_PREFIX+"camera/"+dataIdV, GsonSingleton.gson.toJson(obj))

        } catch (e:Exception) {
            CrashReport.postCatchedException(e)
            AppLog.e(TAG, "pubPayloadCameraMsg error $obj", e)

        }
    }

    suspend fun syncDataState(dataDTO: Any, dataIdStr: String?=null, methodStr: String):Boolean{
        val dataIdV = legacyDataId(dataIdStr) ?: return false
        var payload:String = generateUavProductPayload(dataDTO, methodStr)
        val topic:String = UAV_PRODUCT_EVENT_TOPIC.replace("{dataId}",dataIdV)
        return publicMessageSync(topic, payload)
    }

    /**
     * 飞行状态同步
     */
    suspend fun syncFlightState(flightStateDTO: FlightStateDTO,dataIdStr:String?, syncType:String):Boolean {
            val dataIdV = legacyDataId(dataIdStr)
            if (dataIdV == null) {
                return true
            }
            var payload:String = generateUavProductPayload(flightStateDTO, null)
            val topic:String;
            if (syncType == "osd") {
                topic = UAV_PRODUCT_OSD_TOPIC.replace("{dataId}",dataIdV)
            } else {
                topic = UAV_PRODUCT_STATE_TOPIC.replace("{dataId}",dataIdV)
            }
            val result = publicMessageSync(topic, payload)
            if (!result) {
                messageRetryService?.saveMessageRetry(
                    MessageRetryDO(
                        dataId = dataIdV,
                        mqttMessage = payload,
                        messageType = "mqtt",
                        mqttType = "data",
                        handleState = 2,
                        mqttTopic = topic
                    )
                )
            }
            return result
    }

    private fun generateUavProductPayload(payload: Any, methodStr:String?, tId: String?=null):String {


        var payload = if(tId.isNullOrBlank()) {UavProductMqttPayload(data = payload, method = methodStr)} else {
            UavProductMqttPayload(data = payload, method = methodStr, tid = tId)
        }

        try {
            return GsonSingleton.gson.toJson(payload);
        } catch (e:Exception) {
            CrashReport.postCatchedException(e)
            return "";
        }
    }

    fun currentGatewaySn(): String? {
        return deviceInfoRepository.currentRemoteControllerSn()?.takeIf { it.isNotBlank() }
    }

    private fun legacyDataId(dataIdStr: String? = null): String? {
        return dataIdStr?.takeIf { it.isNotBlank() }
            ?: currentGatewaySn()
    }

    private fun thingProductEventsTopic(sn: String): String {
        return THING_PRODUCT_EVENTS_TOPIC.replace("{sn}", sn)
    }

    private fun generateThingProductEventPayload(gatewaySn: String, methodStr: String, payload: String): String {
        val data = try {
            JsonParser.parseString(payload)
        } catch (e: Exception) {
            CrashReport.postCatchedException(e)
            mapOf("value" to payload)
        }
        return try {
            GsonSingleton.gson.toJson(
                mapOf(
                    "bid" to UUID.randomUUID().toString(),
                    "data" to data,
                    "gateway" to gatewaySn,
                    "method" to methodStr,
                    "tid" to UUID.randomUUID().toString(),
                    "timestamp" to System.currentTimeMillis()
                )
            )
        } catch (e: Exception) {
            CrashReport.postCatchedException(e)
            ""
        }
    }

    /**
     * 消息回复
     */
    suspend fun serviceReply(data:Any, methodStr: String,tId:String?=null,dataIdStr:String?=null,replyType:String = "services"):Boolean {
        val dataIdV = legacyDataId(dataIdStr) ?: return false
        var payload:String = generateUavProductPayload(data, methodStr,tId)
        val topic:String;
        if (replyType == "services") {
            topic = UAV_PRODUCT_SERVICES_REPLY_TOPIC.replace("{dataId}",dataIdV)
        } else if (replyType == "drc") {
            topic = UAV_PRODUCT_DRC_UP_TOPIC.replace("{dataId}",dataIdV)
        } else {
            return false
        }
        val result = publicMessageSync(topic, payload)
        if (!result) {
            messageRetryService?.saveMessageRetry(
                MessageRetryDO(
                    dataId = dataIdV,
                    mqttMessage = payload,
                    messageType = "mqtt",
                    mqttType = "data",
                    handleState = 2,
                    mqttTopic = topic
                )
            )
        }
        return result
    }

    fun syncStreamingState(data:StreamingStateDTO, methodStr: String,tId:String?=null,dataIdStr:String?=null) {
        val dataIdV = legacyDataId(dataIdStr) ?: return
        var payload:String = generateUavProductPayload(data, methodStr,tId)
        val topic:String = UAV_PRODUCT_EVENT_TOPIC.replace("{dataId}", dataIdV)

        publishMessage(topic, payload)
    }


    /**
     * 发送通用产品信息消息（uav/proudct/{dataId}/event）
     */
    fun syncProductEvent(data:Any, methodStr:String, tId:String?=null,dataIdStr:String?=null) {
        val dataIdV = legacyDataId(dataIdStr) ?: return
        var payload:String = generateUavProductPayload(data, methodStr,tId)
        val topic:String = UAV_PRODUCT_EVENT_TOPIC.replace("{dataId}", dataIdV)

        publishMessage(topic, payload)
    }

    /**
     * 甲烷配置消息同步服务器
     */
    suspend fun syncMethaneConfig(data:MethaneAdjustRuleDTO, methodStr: String,tId:String?=null,dataIdStr:String?=null):Boolean {
        val dataIdV = legacyDataId(dataIdStr) ?: return false
        var payload:String = generateUavProductPayload(data, methodStr,tId)
        val topic:String = UAV_PRODUCT_EVENT_TOPIC.replace("{dataId}", dataIdV)

        val result = publicMessageSync(topic, payload)
        if (!result) {
            messageRetryService?.saveMessageRetry(
                MessageRetryDO(
                    dataId = dataIdV,
                    mqttMessage = payload,
                    messageType = "mqtt",
                    mqttType = "data",
                    handleState = 2,
                    mqttTopic = topic
                )
            )
        }
        return result
    }


    /**
     * 甲烷配置消息同步服务器
     */
    fun syncSensitivityMsg(configSyncData: ConfigSyncToServerDTO, tId:String?=null, dataIdStr:String?=null):Boolean {
        val dataIdV = legacyDataId(dataIdStr) ?: return false
        var payload:String = GsonSingleton.gson.toJson(configSyncData)
        val topic:String = PUB_CONFIG_SYNC_PREFIX.replace("{dataId}", dataIdV)

        return publicMessageSync(topic, payload)
    }

}
