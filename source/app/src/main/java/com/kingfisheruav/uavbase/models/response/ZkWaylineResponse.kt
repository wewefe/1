package com.kingfisheruav.uavbase.models.response

data class ZkWaylineEnvelope<T>(val data: T? = null, val message: String? = null)

data class ZkWaylinePage(val dataList: List<ZkWaylineDetail> = emptyList(), val total: Long = 0)

data class ZkWaylineDetail(
    val routeCode: String,
    val routeName: String,
    val remark: String? = null,
    val flightTime: String? = null,
    val flightMileage: String? = null,
    val routeMd5: String? = null,
    val kmlInfo: String? = null,
    val updateTime: String? = null
)
