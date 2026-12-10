package com.kingfisheruav.uavbase.utils

import android.content.Context
import android.graphics.Color
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import com.kingfisheruav.uavbase.services.MsdkRepository.Companion.SENSITIVITY_CACHE_KEY
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.v5.manager.aircraft.payload.PayloadIndexType
import dji.v5.ux.util.SharedPreferencesManager

object ConstantUtil {
    /**
     * 默认分页单页数量
     */
    val DEFAUT_PAGE_SIZE:Int = 20

    /**
     * 用于判断payload消息前缀： 拍照录像完毕后
     */
    val PAYLOAD_MSG_PREFIX_NEW_MDEIA = "newMediaFile,"

    val PAYLOAD_MSG_PREFIX_PAYLOAD_VERSION = "psdk:"

    /**
     * SharedPreferencesManager 用户登录名
     */
    val SHARED_LOGIN_USERNAME = "share_input_un"


    /**
     * SharedPreferencesManager 用户登录密码
     */
    val SHARED_LOGIN_USERPWD = "share_input_up"

    // SharedPreferencesManager 地图类型key
    val SPM_MAP_TYPE = "current_map_type_key"

    // 负载相机聚焦框x轴偏移量
    val CAMERA_FOCUS_OFFSET_X = "camera_focus_offset_x_key"
    // 卒仔相机聚焦框y轴偏移量
    val CAMERA_FOCUS_OFFSET_Y = "camera_focus_offset_y_key"

//    // 告警拍照距离 key
//    val SHARED_ALARM_PHOTO_DISTANCE_INTERVAL = "share_alarm_photo_distance_interval"
    // 甲烷扫描范围
    val SHARED_METHANE_SCAN_RANGE = "share_methane_scan_range"
    const val SHOW_METHANE_WINDOW_SETTINGS = "show_methane_window_settings"
    const val SHOW_METHANE_WINDOW_SCAN = "show_methane_window_scan"
    const val SHOW_METHANE_WINDOW_SENSITIVITY = "show_methane_window_sensitivity"
    const val SHOW_FLOW_RATE = "show_methane_flow_rate"

    // 甲烷记录原始版本、缓存key
    val SHARED_KEY_RECORD_SOURCE_VERSION = "shared_key_record_source_version"


    /**
     * 基础服务配置地址 SharedPreferencesManager
     *
     */
    val SPM_BASIC_SERVER_URI_KEY = "basic_server_uri_key"

    /**
     * 基础服务配置区域 SharedPreferencesManager
     */
    val SPM_BASIC_SERVER_TYPE_KEY = "basic_server_type_key"

    /** 云端下发的 HTTP 服务主地址。 */
    val SPM_CLOUD_API_BASE_URL_KEY = "cloud_api_base_url_key"

    /** 云端下发的 HTTP 路径前缀。 */
    val SPM_CLOUD_API_PREFIX_KEY = "cloud_api_prefix_key"

    /** 最近一次成功获取云端 HTTP 配置的时间。 */
    val SPM_CLOUD_API_CONFIG_UPDATED_AT_KEY = "cloud_api_config_updated_at_key"
    val SPM_CLOUD_TENANT_CODE_KEY = "cloud_tenant_code_key"
    val SPM_CLOUD_WORKSPACE_ID_KEY = "cloud_workspace_id_key"

    /**
     * 设备绑定组织ID缓存
     */
    val SPM_DEVICE_BIND_ORG_ID_KEY = "device_bind_org_id_key"

    /**
     * 设备绑定码缓存
     */
    val SPM_DEVICE_BIND_CODE_KEY = "device_bind_code_key"

    /**
     * 设备名称缓存
     */
    val SPM_DEVICE_BIND_DEVICE_NAME_KEY = "device_bind_device_name_key"

    /**
     * 是否允许在应用启动时查询设备绑定状态。仅在用户成功绑定后开启，默认关闭。
     */
    val SPM_DEVICE_BIND_STATUS_QUERY_ENABLED_KEY = "device_bind_status_query_enabled_key"

    /**
     * 服务器香港(配置域名)
     */
    val SERVER_ADDR_HK = "https://it.kingfisheruav.com:9203"

    /**
     * 甲烷负载-v2-程序工程编号：projectKey
     */
    val PROJECT_KEY_CH4_V2 = "ch4PayloadV2"

    /**
     * 工程程序临时保存目录
     */
    val PROJECT_PACKAGE_DIR = "projectPackage"

    /**
     * 日志文件临时保存目录
     *
     */
    val DEVICE_LOG_DIR = "deviceLog"

    /**
     * 通道发送数据每秒限制：20KB
     */
    val PIPELINE_PAYLOAD_TRANS_SIZE_LIMIT = 20000
//    val PIPELINE_PAYLOAD_TRANS_SIZE_LIMIT = 30720


    /**
     * 通道传递数据发送数据限制大小，4KB  (网络响应开销，需要考虑；使用1K数据传输有点慢)
     * 修改为1500B以下，  修改为1200B
     */
    val PIPELINE_PAYLOAD_TRANS_SIZE_PER = 4096



    /**
     * M300负载传递数据，单次数据量：97b  留1字节给头标识，2字节给编号
     */
    val PAYLOAD_TRANS_SIZE_PER = 97

    /**
     * M350负载传递数据，单次数据量:252, 留1字节给头标识，2字节给编号
     */
    val PAYLOAD_TRANS_SIZE_PER_OTHER = 252

    /**
     * 发送给负载消息，控制字节：标识文件开始发送的消息头
     */
    val PAYLOAD_MSG_CONTROL_HEAD = 0x01.toByte()
    /**
     * 发送给负载消息，控制字节：标识文件发送内容的消息头
     */
    val PAYLOAD_MSG_FILE_CONTENT_HEAD = 0x02.toByte()
    /**
     * 发送给负载消息，控制字节：标识文件发送内容结束的消息头
     */
    val PAYLOAD_MSG_FILE_CONTENT_END_HEAD = 0x04.toByte()

    /**
     * 发送给负载消息，控制字节：标识发送版本升级命令
     */
    val PAYLOAD_MSG_CONTROL_UPGRADE_HEAD = 0x05.toByte()

    /**
     * 负载响应ack：表示传递成功
     */
    val PAYLOAD_MSG_ACK =  0x06.toByte()

    /**
     * 负载响应空，表示传递失败
     */
    val PAYLOAD_MSG_NULL =  0x00.toByte()

    /**
     * 发送给负载消息，mop控制字节：标识文件开始发送的消息头 (拉取文件消息)
     */
    val PAYLOAD_MOP_MSG_CONTROL_HEAD = 0x11.toByte()

    /**
     * 发送给负载消息，mop控制字节：标识文件开始发送的消息头 (拉取文件消息) 响应
     */
    val PAYLOAD_MOP_MSG_CONTROL_RESP_HEAD = 0x21.toByte()

    /**
     * 发送给负载消息，mop控制字节：标识文件流的消息头（文件传输消息)
     */
    val PAYLOAD_MOP_MSG_FILE_HEAD = 0x12.toByte()

    /**
     * 发送给负载消息，mop控制字节：标识文件流的消息头（文件传输消息) 响应
     */
    val PAYLOAD_MOP_MSG_FILE_RESP_HEAD = 0x22.toByte()

    /**
     * 发送给负载消息，mop控制字节：标识文件开始发送的消息头（文件传输结束消息)
     */
    val PAYLOAD_MOP_MSG_FILE_END_HEAD = 0x14.toByte()
    /**
     * 发送给负载消息，mop控制字节：标识文件开始发送的消息头（文件传输结束消息) 响应
     */
    val PAYLOAD_MOP_MSG_FILE_END_RESP_HEAD = 0x24.toByte()


    /**
     * 负载消息类型，第4位控制字节值：负载升级
     */
    val PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE = 0x01.toByte()

    /**
     * 负载消息类型，第4位控制字节值：媒体文件下载
     */
    val PAYLOAD_MSG_CONTROL_TYPE_MEDIA_DOWN = 0x02.toByte()

    /**
     * 发送直播状态变化的mqtt消息
     */
    val MQTT_METHOD_SYNC_STREAMING_STATE = "sync_streaming_state"

    /**
     * 发送设备初始化消息（记录保险生效时间）
     */
    val MQTT_METHOD_SYNC_DEVICE_INIT = "sync_device_init"

    /**
     * 发送航线同步信息
     */
    val MQTT_METHOD_SYNC_WAYPOINT_RECORD = "sync_waypoint_record"


    /**
     * 甲烷爆炸下限LEL=5%VOL,即50000ppm.m
     */
    val CH4_ALARM_BASE_LINE = 25000.0f

    // 初始颜色
    val CH4_START_ALARM_DEFAULT_COLOR = Color.parseColor("#00ffffff")
    // 最低阈值
    val CH4_MINIMUM_ALARM_DEFAULT_THRESHOLD = 100.0f
    // 低于轻度告警阈值的色值
    val CH4_SLIGHT_ALARM_DEFAULT_COLOR = Color.parseColor("#ffadd8e6")
    /**
     * 甲烷轻度告警默认阈值：10%LEL，向上包含
     */
    val CH4_MILD_ALARM_DEFAULT_THRESHOLD = 5000.0f
    // 轻度告警色值
    val CH4_MILD_ALARM_DEFAULT_COLOR = Color.parseColor("#ffffff00")

    /**
     * 甲烷一级告警默认阈值： 20%LEL, 向上包含
     */
    val CH4_LEVEL1_ALARM_DEFAULT_THRESHOLD = 10000.0f
    // 一级告警色值
    val CH4_LEVEL1_ALARM_DEFAULT_COLOR = Color.parseColor("#ffffa500")

    /**
     * 甲烷二级告警默认阈值：50%LEL, 向上包含
     */
    val CH4_LEVEL2_ALARM_DEFAULT_THRESHOLD = 25000.0f

    // 一级告警色值
    val CH4_LEVEL2_ALARM_DEFAULT_COLOR = Color.parseColor("#ffff0000")


    // 地图配置字段属性
    // 显示数据图块
    val MAP_CONF_SHOW_DATA_BLOCK = "showDataBlock"
    // 显示飞行航线
    val MAP_CONF_SHOW_FLIGHT_LINE = "showFlightLine"
    // 显示热力图
    val MAP_CONF_SHOW_HEATMAP = "showHeatmap"

    // 共享存储key：是否使用实际位置
    val USE_REAL_POSITION_KEY = "useRealPositionKey"


//    // 过滤规则-光强过滤值
//    val SHR_FILTER_RULE_CD_VALUE_KEY = "cdFilterValue_key"
//    // 过滤规则-甲烷样本数量
//    val SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY = "ch4FilterNum_key"
    // 过滤规则-甲烷过滤值
    val SHR_FILTER_RULE_CH4_VALUE_KEY = "ch4FilterLeftValue_key"

    // 默认图块范围10米宽度；
    val DEFAULT_DATA_BLOCK_RANGE = 10

    // 甲烷负载的通道ID
    val CH4_PAYLOAD_PIPELINE_ID = 49152

    // HeatMap Color Config
    val HEATMAP_COLOR_CONFIG = "heatmapColorConfig"

    // 负载版本号标识，此标识的版本号通过负载回传拍照信息+orderId关联：此标识对照版本号的第三个版本
    val PAOLOAD_VERSION_WITH_RECEIVE_MEDIA = "09"

    // 遥控器固件类型 share key
    val RC_FIRMWARE_TYPE_KEY = "rcFirmwareTypeKey"

    /**
     * 消息通道常量
     */
    val NOTIFICATION_CHANNEL_ID = "ZK60001"
    val NOTIFICATION_CHANNEL_NAME = "Ch4 Assistant Channel"

    /**
     * 负载索引 2 云台位置索引
     */
    fun payloadIndexToComponentIndex(payloadIndexType: PayloadIndexType): ComponentIndexType {
        return when(payloadIndexType) {
            PayloadIndexType.LEFT_OR_MAIN -> ComponentIndexType.LEFT_OR_MAIN
            PayloadIndexType.RIGHT -> ComponentIndexType.RIGHT
            PayloadIndexType.UP -> ComponentIndexType.UP
            PayloadIndexType.PORT_1 -> ComponentIndexType.PORT_1
            PayloadIndexType.PORT_2 -> ComponentIndexType.PORT_2
            PayloadIndexType.PORT_3 -> ComponentIndexType.PORT_3
            PayloadIndexType.PORT_4 -> ComponentIndexType.PORT_4
            PayloadIndexType.PORT_5 -> ComponentIndexType.PORT_5
            PayloadIndexType.PORT_6 -> ComponentIndexType.PORT_6

            else -> ComponentIndexType.UNKNOWN
        }
    }

    /**
     * 云台位置 2 负载位置
     */
    fun componentIndexToPayloadIndex(componentIndexType: ComponentIndexType): PayloadIndexType {
        return when(componentIndexType) {
            ComponentIndexType.LEFT_OR_MAIN -> PayloadIndexType.LEFT_OR_MAIN
            ComponentIndexType.RIGHT -> PayloadIndexType.RIGHT
            ComponentIndexType.UP -> PayloadIndexType.UP
            ComponentIndexType.PORT_1 -> PayloadIndexType.PORT_1
            ComponentIndexType.PORT_2 -> PayloadIndexType.PORT_2
            ComponentIndexType.PORT_3 -> PayloadIndexType.PORT_3
            ComponentIndexType.PORT_4 -> PayloadIndexType.PORT_4
            ComponentIndexType.PORT_5 -> PayloadIndexType.PORT_5
            ComponentIndexType.PORT_6 -> PayloadIndexType.PORT_6
            else -> PayloadIndexType.UNKNOWN
        }
    }
    /**
     * 云台位置名称
     */
    fun componentName(componentIndexType: ComponentIndexType, context:Context):String{
        return when (componentIndexType) {
            ComponentIndexType.LEFT_OR_MAIN -> context.getString(R.string.mainPagePayloadIndex1)
            ComponentIndexType.RIGHT -> context.getString(R.string.mainPagePayloadIndex2)
            ComponentIndexType.UP -> context.getString(R.string.mainPagePayloadIndex3)
            ComponentIndexType.UP_TYPE_C -> context.getString(R.string.mainPagePayloadIndex4)
            ComponentIndexType.PORT_1 -> context.getString(R.string.mainPagePayloadIndex1)
            ComponentIndexType.PORT_2 -> context.getString(R.string.mainPagePayloadIndex2)
            ComponentIndexType.PORT_3 -> context.getString(R.string.mainPagePayloadIndex3)
            ComponentIndexType.PORT_4 -> context.getString(R.string.mainPagePayloadIndex4)
            else -> context.getString(R.string.mainPagePayloadIndexOther)
        }
    }

    /**
     * 当前灵敏度配置
     */
    fun sensitivity():Int{
        // 获得灵敏度（默认低灵敏度）
        return SharedPreferencesManager.getIntData(SENSITIVITY_CACHE_KEY, 1)
    }

    /**
     * 获得当前灵敏度详情过滤规则（对应过滤规则配置对象）
     */
    fun sensitivityDetails(tagetSensitivity:Int?=null): MethaneAdjustRuleDTO {
        // 获得灵敏度（默认低灵敏度）
        val sensitivityLevel = tagetSensitivity ?: sensitivity()

        val sensitivityLevelMap = mapOf(0 to MethaneAdjustRuleDTO(limitHz = 3),
//            1 to MethaneAdjustRuleDTO(validRangeLeft = 200),
            1 to MethaneAdjustRuleDTO(validRangeLeft = 200, limitHz = 3))

        return sensitivityLevelMap[sensitivityLevel] ?: sensitivityLevelMap[1]!!
    }

    /**
     * 当前生效的版本号（如果飞机失去连接则置空）
     */
    val SHARE_FLIGHT_STATE_CURRENT_KEY = "flight_state_current_version_key"

    /**
     * 当前版本的orderId
     */
    val SHARE_FLIGHT_STATE_CURRENT_ORDER = "flight_state_current_version_order"



    /**
     * 版本号在共享数据中的自增key
     */
    val SHARED_FLIGHT_STATE_KEY = "flight_state_version"

//    /**
//     * 最新飞行数据对象
//     */
//    val latestFlightState: FlightStateFlowModel = FlightStateFlowModel()
}
