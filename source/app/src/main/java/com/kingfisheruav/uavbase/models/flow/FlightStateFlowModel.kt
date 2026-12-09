//package com.kingfisheruav.uavbase.models.flow
//
//import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
//import com.kingfisheruav.uavbase.models.dto.FlightStateDTO
//import com.kingfisheruav.uavbase.models.dto.FlightTmpStateDTO
//import com.kingfisheruav.uavbase.models.dto.MissionStateDTO
//import com.kingfisheruav.uavbase.utils.AppLog
//import dji.sdk.keyvalue.key.DJIKey
//import dji.v5.common.callback.CommonCallbacks.KeyListener
//import dji.v5.manager.KeyManager
//import dji.v5.manager.aircraft.rtk.RTKCenter
//import dji.v5.manager.aircraft.rtk.RTKLocationInfoListener
//import dji.v5.manager.aircraft.rtk.RTKSystemStateListener
//import dji.v5.manager.aircraft.virtualstick.VirtualStickManager
//import dji.v5.manager.aircraft.virtualstick.VirtualStickStateListener
//import dji.v5.manager.aircraft.waypoint3.WaylineExecutingInfoListener
//import dji.v5.manager.aircraft.waypoint3.WaypointMissionExecuteStateListener
//import dji.v5.manager.aircraft.waypoint3.WaypointMissionManager
//import dji.v5.manager.datacenter.livestream.LiveStreamManager
//import dji.v5.manager.datacenter.livestream.LiveStreamStatusListener
//import dji.v5.ux.util.SharedPreferencesManager
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.GlobalScope
//import kotlinx.coroutines.delay
//import kotlinx.coroutines.launch
//import java.util.Calendar
//import java.util.Collections
//import java.util.Locale
//import java.util.concurrent.ConcurrentLinkedDeque
//import java.util.concurrent.atomic.AtomicLong
//import kotlin.random.Random
//
///**
// * 飞行数据管理类-使用flow监听管理
// */
//class FlightStateFlowModel {
//
//    companion object {
//        /**
//         * 飞行数据列表最大数据量（最大100条）
//         */
//        val FLIGHT_STATE_LIST_LIMIT = 100
//
//        fun hasChange(sourceState:FlightTmpStateDTO?, flightState:FlightTmpStateDTO):Boolean {
//            var hasChange = false
//            if (sourceState == null) {
//                hasChange = true
//            } else {
//                // 时间间隔小于50ms
//                if (flightState.recordTime - sourceState.recordTime < 50 ) {
//                    hasChange = false
//                } else if ( sourceState.lon != flightState.lon || sourceState.lat != flightState.lat
//                    || sourceState.gimbalRoll - flightState.gimbalRoll > 0.1
//                    || sourceState.gimbalPitch - flightState.gimbalPitch > 0.1
//                    || sourceState.gimbalYaw - flightState.gimbalYaw > 0.1
//                    || sourceState.gimbalHeadingYaw - flightState.gimbalHeadingYaw > 0.1
//                    || sourceState.alt - flightState.alt > 0.001
//                ) {
//                    hasChange = true
//                }
//            }
//            return hasChange
//        }
//    }
//    /**
//     * 当前生效的版本号（如果飞机失去连接则置空）
//     */
//    private val SHARE_FLIGHT_STATE_CURRENT_KEY = "flight_state_current_version_key"
//
//    /**
//     * 当前版本的orderId
//     */
//    private val SHARE_FLIGHT_STATE_CURRENT_ORDER = "flight_state_current_version_order"
//
//
//
//    /**
//     * 版本号在共享数据中的自增key
//     */
//    private val SHARED_FLIGHT_STATE_KEY = "flight_state_version"
//
//    /**
//     * 存储过去几秒的临时飞行数据记录队列 LinkList, 最多100条；超出每次移除第一条。
//     */
//    val flightTmpStateList = ConcurrentLinkedDeque<FlightTmpStateDTO>()
//    // 增加节流显示参数
////    // 上次添加时间（毫秒时间戳）
////    private val lastAddTime = AtomicLong(0)
////    // 每秒最多20条，每条间隔50ms
////    private val MIN_INTERVAL_MS = 50L
////    private var lastFlightTmpState:FlightTmpStateDTO? = null
//
//    /**
//     * 飞行数据对象
//     */
//    val flightStateDTO:FlightStateDTO = FlightStateDTO("");
//
//    /**
//     * 航线进度监听
//     */
//    val missionStateDTO:MissionStateDTO = MissionStateDTO()
//
//    /**
//     * 甲烷数据对象(负载传递消息时，解析后的数据放入这里)
//     */
//    var payloadCh4Record: Ch4PayloadJsonDTO? = null
//
//    /**
//     * 对于当前flowModel的大疆key监听器
//     */
//    val keyListeners = Collections.synchronizedMap(mutableMapOf<DJIKey<*>, KeyListener<*>>());
//
//    //rtk状态监听器
//    var rtkSystemStateListener:RTKSystemStateListener? = null
//
//    //rtk位置监听器
//    var rtkLocationListener:RTKLocationInfoListener? = null
//
//    // 直播状态监听器
//    var liveStreamListener: LiveStreamStatusListener? =null
//
//    // 虚拟摇杆监听器
//    var virtualStickStateListener:VirtualStickStateListener?=null
//
//    // 航线状态监听器
//    var missionStateListener:WaypointMissionExecuteStateListener?=null
//
//    // 航线进度监听器
//    var waylineExecutingInfoListener:WaylineExecutingInfoListener?=null
//
//
//    fun addFlightTmpStateList(flightState:FlightTmpStateDTO) {
////        val now = flightState.recordTime
////        val last = lastAddTime.get()
////        AppLog.d("FlightStateFlwoModel", "addFlightTmpStateList: ${now-last} ${now - last < MIN_INTERVAL_MS}")
////        if (now - last < MIN_INTERVAL_MS) return
////
////        if (!lastAddTime.compareAndSet(last, now)) {
////            return  // 有别的线程更新了，跳过
////        }
//
////        if (!hasChange(flightState)) {
////            return
////        }
//
//        flightTmpStateList.addLast(flightState)
//        while(flightTmpStateList.size > FLIGHT_STATE_LIST_LIMIT) {
//            flightTmpStateList.removeFirst()
//        }
//    }
//
//
//
//    fun addRtkSystemStateListener(rtkSystemStateListener:RTKSystemStateListener) {
//        this.rtkSystemStateListener = rtkSystemStateListener
//        RTKCenter.getInstance().addRTKSystemStateListener(rtkSystemStateListener)
//    }
//
//    fun rmRtkSystemStateListener() {
//        if (rtkSystemStateListener != null) {
//            RTKCenter.getInstance().removeRTKSystemStateListener(rtkSystemStateListener)
//            rtkSystemStateListener = null
//        }
//    }
//
//
//    fun addRtkLocationListener(rtkLocationListener:RTKLocationInfoListener) {
//        this.rtkLocationListener = rtkLocationListener
//        RTKCenter.getInstance().addRTKLocationInfoListener(rtkLocationListener)
//    }
//
//    fun rmRtkLocationListener() {
//        if (rtkLocationListener != null) {
//            RTKCenter.getInstance().removeRTKLocationInfoListener(rtkLocationListener)
//            rtkLocationListener = null
//        }
//    }
//
//    fun addListener(liveStreamListener:LiveStreamStatusListener) {
//        this.liveStreamListener = liveStreamListener
//        LiveStreamManager.getInstance().addLiveStreamStatusListener(liveStreamListener)
//    }
//
//    fun rmLiveStreamListener() {
//        if (liveStreamListener != null) {
//            LiveStreamManager.getInstance().removeLiveStreamStatusListener(liveStreamListener)
//            liveStreamListener = null
//        }
//    }
//
//    fun addListener(virtualStickStateListener:VirtualStickStateListener) {
//        this.virtualStickStateListener = virtualStickStateListener
//        VirtualStickManager.getInstance().setVirtualStickStateListener(virtualStickStateListener)
//    }
//
//    fun rmVirtualListener() {
//        if (virtualStickStateListener != null) {
//            VirtualStickManager.getInstance().removeVirtualStickStateListener(virtualStickStateListener)
//            virtualStickStateListener = null
//        }
//    }
//
//    fun addListener(missionStateListener: WaypointMissionExecuteStateListener) {
//        this.missionStateListener = missionStateListener
//        GlobalScope.launch(Dispatchers.IO) {
//            delay(2000)
//        WaypointMissionManager.getInstance().addWaypointMissionExecuteStateListener(missionStateListener)
//        }
//
//    }
//
//    fun rmMissionListener() {
//        if (missionStateListener != null) {
//            WaypointMissionManager.getInstance().removeWaypointMissionExecuteStateListener(missionStateListener)
//            missionStateListener = null
//        }
//    }
//
//    fun addListener(waylineExecutingInfoListener: WaylineExecutingInfoListener) {
//        this.waylineExecutingInfoListener = waylineExecutingInfoListener
//        GlobalScope.launch(Dispatchers.IO) {
//            delay(2000)
//            WaypointMissionManager.getInstance().addWaylineExecutingInfoListener(waylineExecutingInfoListener)
//        }
//    }
//
//    fun rmWaylineExecutionListener() {
//        if (waylineExecutingInfoListener != null) {
//            WaypointMissionManager.getInstance().removeWaylineExecutingInfoListener(waylineExecutingInfoListener)
//            waylineExecutingInfoListener = null
//        }
//    }
//
//    fun <T> addKeyListener(key:DJIKey<T>,keyListener: KeyListener<T>) {
//        if (keyListeners.containsKey(key))  {
//            removeKeyListener(key);
//        }
//        keyListeners.put(key, keyListener)
//        KeyManager.getInstance().listen(key, this, keyListener)
//    }
//    fun <T> removeKeyListener(key:DJIKey<T>) {
////        keyListeners.remove(key)
//        KeyManager.getInstance().cancelListen(key, this)
//    }
//
//
//    fun resetData() {
//        // 重置相关数据
//        flightStateDTO.lat = 0.0
//        flightStateDTO.lon = 0.0
//        flightStateDTO.alt = 0.0
//        flightStateDTO.havePositionInfo = false
//        flightStateDTO.takeOffAlt = 0.0
//    }
//
//    fun initVersion() {
//        var currentVersion = SharedPreferencesManager.getStringData(SHARE_FLIGHT_STATE_CURRENT_KEY)
//        var currentOrder = SharedPreferencesManager.getIntData(SHARE_FLIGHT_STATE_CURRENT_ORDER,1)
//        if (!currentVersion.isNullOrBlank()) {
//            flightStateDTO.version = currentVersion
//            flightStateDTO.orderId = currentOrder
//            return
//        }
//        // 从共享数据中心查询版本号数据，如果查询到则+1；没有则初始化为1
//        val sharedVersion = SharedPreferencesManager.getIntData(SHARED_FLIGHT_STATE_KEY, 1)
//        initVersion(sharedVersion+1)
//        SharedPreferencesManager.setIntData(SHARED_FLIGHT_STATE_KEY, sharedVersion+1)
//    }
//
//    fun clearVersion() {
//        flightStateDTO.version = ""
//        SharedPreferencesManager.removeKey(SHARE_FLIGHT_STATE_CURRENT_KEY)
//        SharedPreferencesManager.removeKey(SHARE_FLIGHT_STATE_CURRENT_ORDER)
//
//    }
//
//    /**
//     * 版本号
//     */
//    fun initVersion(versionIndex:Int) {
//        // 组合版本号  当前时间日期+四位以内versionIndex值
//        val calendar = Calendar.getInstance()
//        val year = calendar.get(Calendar.YEAR)
//        val month = calendar.get(Calendar.MONTH) + 1
//        val day = calendar.get(Calendar.DAY_OF_MONTH)
//        val random = Random.nextInt(1000, 10000)
//        flightStateDTO.version = "$year$month$day$random${String.format(Locale.US,"%04d",versionIndex)}"
//        SharedPreferencesManager.setStringData(SHARE_FLIGHT_STATE_CURRENT_KEY, flightStateDTO.version)
//        flightStateDTO.orderId = 0
//    }
//
//    private fun orderIdIncrement() {
//        flightStateDTO.orderId++
//        SharedPreferencesManager.setIntData(SHARE_FLIGHT_STATE_CURRENT_ORDER,flightStateDTO.orderId)
//    }
//
//    /**
//     * 注销监听器
//     */
//    fun destroyListener() {
//        synchronized(keyListeners) {
//                val iterator = keyListeners.iterator()
//                while (iterator.hasNext()) {
//                    val entry = iterator.next()
//                    removeKeyListener(entry.key)
//                    iterator.remove()
//                }
//            }
//            rmRtkSystemStateListener()
//            rmRtkLocationListener()
//            rmLiveStreamListener()
//            rmVirtualListener()
//            rmMissionListener()
//            rmWaylineExecutionListener()
//    }
//
////    fun startListenDataToFlow(): Flow<FlightStateDTO> = callbackFlow {
////        val interval = 1000L
////
////        val sendDataJob = launch {
////            while(true) {
////                if (flightStateDTO.version.isNotBlank()) {
////                    orderIdIncrement()
////                    trySend(GsonSingleton.gson.fromJson(GsonSingleton.gson.toJson(flightStateDTO), FlightStateDTO::class.java))
////                    delay(interval)
////                } else {
////                    delay(interval)
////                }
////
////            }
////        }
////
////        awaitClose {
////            synchronized(keyListeners) {
////                val iterator = keyListeners.iterator()
////                while (iterator.hasNext()) {
////                    val entry = iterator.next()
////                    removeKeyListener(entry.key)
////                    iterator.remove()
////                }
////            }
//////            keyListeners.iterator().forEach{
//////                removeKeyListener(it.key)
//////            }
////            rmRtkSystemStateListener()
////            rmRtkLocationListener()
////            rmLiveStreamListener()
////            rmVirtualListener()
////            rmMissionListener()
////            rmWaylineExecutionListener()
////            sendDataJob.cancel()
////        }
////    }
//
//}