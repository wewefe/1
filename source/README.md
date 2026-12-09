# 项目说明

## 分支
release/2.10.1

## 项目
甲烷V2 - 新甲烷项目 - 对接新云平台-设备注册

## 对应服务端分支：
新云平台


## 说明
本app用于对接新云平台数据传输，通过设备注册码注册到云平台后，获得配置信息后建立mqtt通信链路。
定期上传：遥控器  飞机的osd信息，状态信息、监测数据信息等。

功能点备注：上云   查询上云信息  拓扑更新 遥控器osd  飞机osd  事件消息  状态消息

## MQTT Topic 与消息格式

### 通用说明

除 `imdata/{dataId}`、`sdata/{dataId}`、`videostate/{dataId}`、`payload/camera/{dataId}` 这类业务数据 topic 外，新云平台设备消息统一使用以下 envelope：

```json
{
  "tid": "uuid",
  "bid": "uuid",
  "method": "method_name_or_null",
  "data": {},
  "timestamp": 1783500714850
}
```

字段说明：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `tid` | String | 消息事务 id；回复消息可复用请求 `tid` |
| `bid` | String | 消息批次 id |
| `method` | String? | 方法名；OSD/state 类消息通常为 `null` |
| `data` | Object | 业务数据 |
| `timestamp` | Long | 设备端生成消息时间，单位毫秒 |

### 订阅 Topic

| Topic | 方向 | 说明 |
| --- | --- | --- |
| `dsub/{dataId}` | down | 旧平台通用下行订阅 |
| `config/methane/{dataId}` | down | 甲烷参数配置下行 |
| `config/{dataId}` | down | 通用配置下行 |
| `uav/product/{dataId}/services` | down | 无人机/负载控制服务下行 |
| `uav/product/{dataId}/drc/down` | down | 飞行控制下行 |
| `zk/thing/product/{gatewaySn}/requests_reply` | down | 新云平台设备请求回复 |
| `zk/sys/product/{gatewaySn}/status_reply` | down | 新云平台拓扑状态回复 |
| `zk/thing/product/{gatewaySn}/property/set` | down | 新云平台属性设置 |

### 发布 Topic

| Topic | 方向 | method | 说明 |
| --- | --- | --- | --- |
| `zk/thing/product/{gatewaySn}/requests` | up | `app_bind_status` | 查询设备绑定状态 |
| `zk/thing/product/{gatewaySn}/requests` | up | `app_organization_get` | 查询组织绑定信息 |
| `zk/thing/product/{gatewaySn}/requests` | up | `app_organization_bind` | 绑定设备到组织 |
| `zk/sys/product/{gatewaySn}/status` | up | `update_topo` | 上报设备拓扑 |
| `zk/thing/product/{sn}/osd` | up | `null` | 上报指定设备 OSD；`sn` 可为遥控器、飞机或负载拓扑 SN |
| `zk/thing/product/{sn}/state` | up | `null` | 上报指定设备状态 |
| `zk/thing/product/{rcSn}/events` | up | `custom_data_transmission_from_psdk` | 甲烷监测主数据上传 |
| `uav/product/{dataId}/services_reply` | up | 对应请求 method | 旧平台服务回复 |
| `uav/product/{dataId}/drc/up` | up | 对应请求 method | 旧平台飞控回复 |
| `uav/product/{dataId}/events` | up | 事件 method | 航线、直播、设备初始化等事件 |
| `uav/product/{dataId}/osd` | up | `null` | 旧平台飞行状态 OSD |
| `uav/product/{dataId}/state` | up | `null` | 旧平台飞行状态 state |
| `data/{dataId}` | up | 无 envelope | 历史旧 topic；甲烷主数据已迁移到 `zk/thing/product/{rcSn}/events` |
| `imdata/{dataId}` | up | 无 envelope | 图片/媒体补发原始 payload |
| `sdata/{dataId}` | up | 无 envelope | 甲烷姿态补充数据原始 payload |
| `videostate/{dataId}` | up | 无 envelope | 视频录像状态 |
| `payload/camera/{dataId}` | up | 无 envelope | 负载相机消息 |

### 设备绑定请求

查询绑定状态 `app_bind_status`：

Topic: `zk/thing/product/{gatewaySn}/requests`

```json
{
  "method": "app_bind_status",
  "data": {
    "devices": [
      {
        "sn": "RC_SN"
      }
    ]
  }
}
```

查询组织信息 `app_organization_get`：

```json
{
  "method": "app_organization_get",
  "data": {
    "device_binding_code": "绑定码",
    "organization_id": "组织ID"
  }
}
```

绑定组织 `app_organization_bind`：

```json
{
  "method": "app_organization_bind",
  "data": {
    "bind_devices": [
      {
        "device_binding_code": "绑定码",
        "device_callsign": "设备名称",
        "device_model_key": "2-xx-0",
        "device_type_name": "遥控器类型",
        "organization_id": "组织ID",
        "sn": "RC_SN"
      }
    ]
  }
}
```

### update_topo

Topic: `zk/sys/product/{gatewaySn}/status`

`method`: `update_topo`

`gatewaySn` 为遥控器 SN。拓扑结构以遥控器为根设备，飞机作为遥控器子设备，负载作为飞机子设备。

```json
{
  "method": "update_topo",
  "data": {
    "sn": "RC_SN",
    "domain": "2",
    "type": 0,
    "sub_type": 0,
    "device_secret": "",
    "nonce": "",
    "thing_version": "1.0",
    "device_model_key": "2-0-0",
    "device_type_name": "DJI_RC_PLUS_2",
    "firmware_version": "xx.xx.xxxx",
    "control_mode": "A",
    "remote_controller_type": "DJI_RC_PLUS_2",
    "sub_devices": [
      {
        "sn": "RC_AIRCRAFT_SN",
        "domain": "0",
        "type": 131,
        "sub_type": 0,
        "index": "A",
        "device_secret": "",
        "nonce": "",
        "thing_version": "1.0",
        "device_model_key": "0-131-0",
        "device_type_name": "M4D",
        "product_type": "M4D",
        "firmware_version": "14.03.0915",
        "product_firmware_version": "14.03.0915",
        "flight_controller_firmware_version": "01.00.00.118",
        "sub_devices": [
          {
            "sn": "RC_AIRCRAFT_SN_PAYLOAD_SN",
            "domain": "1",
            "type": 65535,
            "sub_type": 0,
            "index": "0",
            "device_secret": "",
            "nonce": "",
            "thing_version": "1.0",
            "device_model_key": "1-65535-0",
            "firmware_version": "payload_firmware",
            "device_name": "payload_name",
            "device_type_name": "payload_name",
            "payload_index_name": "Left",
            "payload_type": "camera"
          }
        ]
      }
    ]
  }
}
```

拓扑字段说明：

| 字段 | 说明 |
| --- | --- |
| `domain` | 设备域；`2` 遥控器，`0` 飞机，`1` 负载 |
| `type` | DJI 类型枚举值；未知时为 `0`，PSDK 负载为 `65535` |
| `sub_type` | 子类型，当前固定 `0` |
| `index` | 子设备挂载位；飞机为 `A`，负载常见为 `0/1/2/7` |
| `device_model_key` | `{domain}-{type}-{sub_type}` |
| `sn` | 拓扑 SN；飞机为 `RC_{aircraftRawSn}`，负载为 `{aircraftTopoSn}_{payloadSn}` |

### 遥控器 OSD

Topic: `zk/thing/product/{rcSn}/osd`

`method`: `null`

发送周期：约 2 秒。

```json
{
  "data": {
    "sn": "RC_SN",
    "timestamp": 1783500714850,
    "device_model_key": "2-0-0",
    "device_type_name": "DJI_RC_PLUS_2",
    "control_mode": "A",
    "uavConnection": true,
    "rc_battery": {
      "percent": 80,
      "second_percent": 100
    },
    "firmware_version": "xx.xx.xxxx",
    "remote_controller_type": "DJI_RC_PLUS_2"
  }
}
```

字段说明：

| 字段 | 说明 |
| --- | --- |
| `sn` | 遥控器 SN |
| `timestamp` | OSD 数据生成时间，毫秒 |
| `device_model_key` | 遥控器拓扑模型 key |
| `control_mode` | 双控通道，`A` 或 `B` |
| `uavConnection` | 飞机连接状态 |
| `rc_battery.percent` | 遥控器主电池电量百分比 |
| `rc_battery.second_percent` | 遥控器副电池电量百分比 |

### 飞机 OSD

Topic: `zk/thing/product/{aircraftTopoSn}/osd`

`method`: `null`

发送周期：约 2 秒。`aircraftTopoSn` 为拓扑中的飞机 SN，格式为 `RC_{aircraftRawSn}`。

```json
{
  "data": {
    "sn": "RC_AIRCRAFT_SN",
    "raw_sn": "AIRCRAFT_SN",
    "timestamp": 1783500714850,
    "device_model_key": "0-131-0",
    "device_type_name": "M4D",
    "position": {
      "longitude": 123.202569,
      "latitude": 41.288395,
      "height": 57.094734,
      "have_position_info": true
    },
    "attitude": {
      "yaw": -4.2,
      "roll": -1.3,
      "pitch": -13.6
    },
    "velocity": {
      "x": 14.1,
      "y": -1.0,
      "z": -5.9
    },
    "gps": {
      "count": 15,
      "state": true
    },
    "rtk": {
      "state": "working",
      "count": 0,
      "position_status": true
    },
    "battery": [
      {
        "index": 0,
        "connection": true,
        "percent": 69,
        "voltage": 3889
      },
      {
        "index": 1,
        "connection": false,
        "percent": 0,
        "voltage": 0
      }
    ],
    "gimbal": {
      "yaw": -74.7,
      "roll": 0.0,
      "pitch": 0.0,
      "heading_yaw": 0.0
    },
    "wind": {
      "speed": 0.0,
      "direction": 0
    },
    "payload_sns": [
      "RC_AIRCRAFT_SN_PAYLOAD_SN"
    ],
    "firmware_version": "14.03.0915",
    "product_firmware_version": "14.03.0915",
    "flight_controller_firmware_version": "01.00.00.118",
    "uav_state": "flying",
    "uav_warning_state": "none",
    "attitude_detail": {
      "reference_time": "osd_timestamp",
      "samples": [
        {
          "mi": 184,
          "lon": 123.202569,
          "lat": 41.288395,
          "alt": 57.09,
          "uy": -4.2,
          "ur": -1.3,
          "up": -13.6,
          "gy": -74.7,
          "gr": 0.0,
          "gp": 0.0,
          "ghy": 0.0
        }
      ]
    }
  }
}
```

字段说明：

| 字段 | 说明 |
| --- | --- |
| `raw_sn` | DJI 飞控原始 SN |
| `position` | 飞机当前位置；经纬度和相对高度 |
| `attitude` | 当前飞机姿态 |
| `velocity` | 当前飞机速度，北东地坐标 |
| `gps` | GPS 卫星数量和可用状态 |
| `rtk.state` | `disabled`、`disConnected`、`error`、`working` |
| `battery` | 固定两个电池槽位；`connection` 表示该槽位是否订阅到真实数据 |
| `gimbal` | 当前云台姿态 |
| `payload_sns` | 当前飞机拓扑下的负载 SN 列表 |
| `uav_state` | `notFly`、`flying`、`goHome`、`landing` 等 |
| `uav_warning_state` | `none`、`lowBattery`、`seriousLowBattery` 等 |
| `attitude_detail` | 起飞后才包含；上一次飞机 OSD 到本次 OSD 之间的高频姿态采样 |

`attitude_detail.samples` 采样规则：

| 字段 | 说明 |
| --- | --- |
| `mi` | 当前 OSD `data.timestamp` 往前偏移的毫秒数；采样时间 = `data.timestamp - mi` |
| `lon` | 采样时飞机经度 |
| `lat` | 采样时飞机纬度 |
| `alt` | 采样时飞机相对高度 |
| `uy` | UAV yaw |
| `ur` | UAV roll |
| `up` | UAV pitch |
| `gy` | gimbal yaw |
| `gr` | gimbal roll |
| `gp` | gimbal pitch |
| `ghy` | gimbal heading yaw |

采样频率限制为 `100ms` 一条，即最多 `1s 10条`。飞机 OSD 周期约 2 秒，因此飞行中每包通常最多约 20 条明细样本。

### 甲烷监测主数据

Topic: `zk/thing/product/{rcSn}/events`

`method`: `custom_data_transmission_from_psdk`

该消息由 PSDK 负载上报甲烷监测数据后转发到云平台。旧 topic 为 `data/{dataId}`，当前已迁移到新云平台设备事件 topic。`gateway` 和 topic 中的 `{rcSn}` 都使用遥控器 SN。

```json
{
  "bid": "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
  "data": {
    "attitude": "351.0,0.0,0.0,351.0,12.3,45.6",
    "base": "20267862260009,3092,123.202393,41.289887,29.32,-9.00,-74.70,29.22,29.22,0,15,0.00,0.00,0.00,0.00,0.00",
    "cd": [
      13
    ],
    "ch4": [
      7.0
    ],
    "dc": 0,
    "err": 0,
    "sl": 1,
    "snr": 0,
    "sourceVersion": "32",
    "sw": 1,
    "t": 1783503764000,
    "temp": 0.0,
    "ver": 0,
    "windDirection": 0,
    "windSpeed": 0.0
  },
  "gateway": "RC_SN",
  "method": "custom_data_transmission_from_psdk",
  "tid": "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
  "timestamp": 1783503764000
}
```

说明：

| 字段 | 说明 |
| --- | --- |
| `data` | 原 `data/{dataId}` topic 发送的甲烷 JSON 对象，作为对象传输，不作为字符串转义 |
| `gateway` | 遥控器 SN |
| `method` | 固定 `custom_data_transmission_from_psdk` |
| `timestamp` | App 转发到 MQTT 时生成的毫秒时间 |
| `data.t` | 甲烷记录自身时间，来自负载数据处理链路 |

### state 与 event

`zk/thing/product/{sn}/state` 使用通用 envelope，`method` 为 `null`，`data` 为对应设备状态对象。

`uav/product/{dataId}/events` 使用通用 envelope，`method` 为事件类型。当前常见 method：

| method | 说明 |
| --- | --- |
| `flighttask_progress` | 航线任务进度 |
| `flight_status` | 飞行状态 |
| `sync_streaming_state` | 直播状态同步 |
| `sync_device_init` | 负载/设备初始化同步 |
| `sync_waypoint_record` | 航点记录同步 |
| `sync_filter_rule` | 甲烷过滤规则同步 |

### services 与 drc

下行控制 topic：

| Topic | 说明 |
| --- | --- |
| `uav/product/{dataId}/services` | 航线、飞行、负载、直播、媒体等控制 |
| `uav/product/{dataId}/drc/down` | 飞行控制下行 |

上行回复 topic：

| Topic | 说明 |
| --- | --- |
| `uav/product/{dataId}/services_reply` | services 控制回复 |
| `uav/product/{dataId}/drc/up` | drc 控制回复 |

常见下行 method：

| 分类 | method |
| --- | --- |
| 航线控制 | `flighttask_execute`、`flighttask_pause`、`flighttask_recovery`、`flighttask_undo` |
| 返航 | `return_home`、`return_home_cancel` |
| 飞行控制 | `takeoff`、`takeoff_stop`、`landing`、`landing_stop`、`landing_confirm`、`fly_to_point`、`fly_to_point_stop`、`hold_control`、`free_control`、`pull_uav_cfg`、`drone_control` |
| 负载控制 | `gimbal_control`、`gimbal_reset`、`camera_lens_switch`、`camera_zoom`、`camera_take_photo`、`camera_recording_start`、`camera_recording_stop`、`camera_change_mode` |
| 直播控制 | `live_start_push`、`live_stop_push`、`live_set_quality`、`live_set_camera` |
| 媒体同步 | `ask_media_state`、`start_media_sync`、`stop_media_sync` |

回复 `data` 使用：

```json
{
  "result": 0,
  "output": {}
}
```

`result` 为 `0` 表示成功，非 `0` 表示失败或业务异常。
