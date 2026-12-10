package com.kingfisheruav.uavbase.models.dto

import com.google.gson.JsonObject
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.utils.AppLog
import com.tencent.bugly.crashreport.CrashReport

//data class PayloadDataCh4DTO(
//    val base: String, // 基础信息字段
//    var ch4: List<Float>, // 甲烷数值
//    var cd: List<Float>, // 光强数值
//    var file: List<String>,
//    var time: Long? = 0L,
//
//    // 扩展字段，默认值（从base字段解析，逗号分隔）
//    // 是否告警数据
//    var isAlarm: Boolean = false,
//    var dataId:String? = null,
//    var version:String?=null,
//    var orderId:String?=null,
//    var lat:String?=null,
//    var lon:String?=null,
//    var alt:String?=null,
//    var gpsAlt:String?=null,
//    var yaw:String?=null,
//    var pitch:String?=null,
//    var roll:String?=null,
//    var gimbalYaw:String?=null,
//    var nedX:String?=null,
//    var nedY:String?=null,
//    var nedZ:String?=null,
//
//    // 甲烷测距，单位分米(json字段解析)
//    var dc:Int?=null,
//    // 错误码
//    var err:Int?=null,
//    // snr值
//    var snr:Int?=null,
//    // 温度值
//    var temp:Int?=null,
//    // VER
//    var ver:Int?=null,
//
//    // 扩展字段：姿态数据字符串
//    var attitude:String?=null,
//    // 飞机-偏航角,9999无效
//    var uavYaw:Float?=null,
//    // 飞机-俯仰角,9999无效
//    var uavPitch:Float?=null,
//    // 飞机-横滚角,9999无效
//    var uavRoll:Float?=null,
//    // 负载-偏航角,9999无效
//    var gimbalYaw2:Float?=null,
//    // 负载-俯仰角,9999无效
//    var gimbalPitch:Float?=null,
//    // 负载-横滚角,9999无效
//    var gimbalRoll:Float?=null,
//
//    var realLat:String?=null,
//    var realLon:String?=null,
//
//    // 原始psdk版本号
//    var sourceVersion:String?= null,
//)

/**
 * 甲烷负载消息映射对象 1对1
 */
data class Ch4PayloadJsonDTO(
    // 基础信息字符串:按顺序字段依次是：	版本号,数据流水号,经度,纬度,相对起飞点高度,无人机角度,云台角度,RTK高度,GPS高度,RTK数量,GPS数量,俯仰角度,横滚角度,NED_X,NED_Y,NED_Z
    var base:String="",

    // 甲烷数据数组
    var ch4:MutableList<Double> = mutableListOf(),
    // 光强数据数组
    var cd:MutableList<Int> = mutableListOf(),
    // 测距距离：单位分米
    var dc: Int? = null,
    // （可选）大甲烷设备的温度值，摄氏度
    var temp:Double?=null,
    // （可选）大甲烷设备的snr
    var snr:Int? = null,
    // （可选）大甲烷设备的错误码
    var err:Int?=null,
    // （可选）大甲烷设备的版本号值
    var ver:Int?=null,
    // (可选)只有在遥控器转发psdk消息时才会有这个属性，标识psdk中的版本号
    var sourceVersion:String?=null,
    // (可选)用于标识是否是重新发送的消息，云平台后续处理使用；0或者空标识正常消息，1标识重试消息
    var rt:Int?=null,
    // 姿态数据字符串：无人机、甲烷设备云台姿态数据，依次为：无人机偏航角度,无人机俯仰角度,无人机横滚角度,云台偏航角度,云台俯仰角度,云台横滚角度；
    // 注：偏航、俯仰角度都按照北东地坐标系定义值； 必须需要的值：云台偏航角度、云台俯仰角度
    // 小甲烷的姿态（方向角度一定是和飞机的方向一致）
    var attitude:String?=null,

    // 增加字段：20250401 风速 风向
    var windSpeed:Double? = 0.0,
    // 风向默认0  对应WindDirection.WINDLESS.value()
    var windDirection: Int? = 0,

    // 增加字段：20250623 是否开启扫摆模式; 1 是， 0 否
    var sw:Int? = 0,

    // 20251204 增加字段：记录的解析创建时间
    var t:Long? = null,

    // 不序列化的字段
    // base逗号分割按顺序字段依次是：	版本号,数据流水号,经度,纬度,相对起飞点高度,无人机角度,云台角度,RTK高度,GPS高度,RTK数量,GPS数量,俯仰角度,横滚角度,NED_X,NED_Y,NED_Z
    @Transient
    var baseList:MutableList<String> = mutableListOf(),

    // 无人机/负载姿态数据，数组，逗号分割
    @Transient
    var attitudeList:MutableList<Double> = mutableListOf(),

    /**
     * app本地使用字段（不进行json序列化)
     */
    // 记录关联文件
    @Transient
    var fileList: List<String>? = null,
    // 记录时间
    @Transient
    var recordTimestamp: Long? = 0L,
    // 真实监测坐标：纬度
    @Transient
    var realLat:Double?=null,
    // 真实监测坐标：精度
    @Transient
    var realLon:Double?=null,
    // 清洗后的甲烷数据
    @Transient
    var cleanCh4:MutableList<Double> = mutableListOf(),
    // 清洗后的光强数据
    @Transient
    var cleanCd:MutableList<Int> = mutableListOf(),
    // 是否告警数据
    @Transient
    var isAlarm: Boolean = false,
    // 地图绘制使用的坐标-纬度
    @Transient
    var mapLat:Double?=null,
    // 地图绘制使用的坐标-经度
    @Transient
    var mapLon:Double?=null,

    // 灵敏度等级：0高，1常规
    var sl:Int?=null,
    // Keep the wire/default value of sw for existing consumers; the window shows only reported values.
    @Transient var reportedScan: Int? = null,
) {
    @Transient var deviceFrameTime: Long? = null
    @Transient var alarmSampleIndex: Int? = null
    @Transient var alarmPositionSource: String? = null

    // 增加伴生对象 companion object
    companion object {
        const val UNAVAILABLE_POSITION = "unavailable"

        fun parseFromJson(payloadString: String?, allowSingleChannel: Boolean = false): Ch4PayloadJsonDTO? {
            try {
                val json = GsonSingleton.gson.fromJson(payloadString, JsonObject::class.java)
                val payload = GsonSingleton.gson.fromJson(json, Ch4PayloadJsonDTO::class.java)
                payload.reportedScan = payload.sw.takeIf { json.has("sw") && (it == 0 || it == 1) }
                // 定义时间
                payload.deviceFrameTime = payload.t
                payload.recordTimestamp = System.currentTimeMillis() / 1000 * 1000
                payload.t = payload.recordTimestamp
                payload.initialize()
                // 判断如果接收的数据：光强和甲烷浓度不匹配，则返回null
                if (payload.ch4.size != payload.cd.size &&
                    !(allowSingleChannel && (payload.ch4.isEmpty() || payload.cd.isEmpty()))) {
                    AppLog.d("PayloadDataCh4DTO", "parse msg error $payload")
                    return null
                }

                return payload
            } catch (e:Exception){
                CrashReport.postCatchedException(e)
                println("Exception occurred: $e") // Prints the exception message
                return null
            }
        }
    }

    // 版本号
    fun getVersion():String? {
        return this.baseList.getOrNull(0)
    }

    // 数据索引
    fun getOrderId():String? {
        return this.baseList.getOrNull(1)
    }

    // 纬度
    fun getLat():String? {
        return this.baseList.getOrNull(3)
    }

    // 经度
    fun getLon():String? {
        return this.baseList.getOrNull(2)
    }

    fun initialize(): Ch4PayloadJsonDTO{
        //base数组转换
        this.baseList = this.base.split(",").toMutableList()
        // 定义地图绘制坐标数据
        this.mapLat = this.baseList.getOrNull(3)?.toDoubleOrNull()
        this.mapLon = this.baseList.getOrNull(2)?.toDoubleOrNull()
        //姿态数组转换(此处应该用不上，因为姿态数据是后续拼装进来的；功能保留)
        this.attitude?.let {
            this.attitudeList = it.split(",").map { it.toDouble()}.toMutableList()
        }
        return this
    }

    fun formatToJson():String {
        this.base = baseList.joinToString(",")
        if (attitudeList.isNotEmpty()) {
            this.attitude = attitudeList.joinToString(",")
        }
        try {
            return GsonSingleton.gson.toJson(this)
        } catch (e:Exception) {
            CrashReport.postCatchedException(e)
            return "";
        }
    }
}

fun main() {
    val sourceString = "{\"base\":\"56,618,113.9777556,22.5922146,0.00,310.3,0,0.000,53.0,0,28,0,0,0,0,0\"," +
            "\"ch4\":[0.0],\"cd\":[0],\"dc\":0,\"temp\":0,\"snr\":0,\"ver\":0,\"err\":0," +
            "\"attitude\":\"310.3,-3.0,-0.5,310.3,-118.5,-63.5\",\"sw\":1,\"windSpeed\":0.1,\"windDirection\":2}"
    val payloadDTO = Ch4PayloadJsonDTO.parseFromJson(sourceString)

    println("from json ${sourceString}")
    println("json obj ${payloadDTO}")

    payloadDTO?.let{
        it.baseList.set(2,"111")
        it.attitudeList.set(3, 333.0)
    }

    val formatJsonStr = payloadDTO?.formatToJson()
    println("serialize ${formatJsonStr}")
}
