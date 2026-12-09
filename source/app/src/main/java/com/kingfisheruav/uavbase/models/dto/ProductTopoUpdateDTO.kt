package com.kingfisheruav.uavbase.models.dto

import com.google.gson.annotations.SerializedName

data class ProductTopoUpdateDTO(
    val tid: String,
    val bid: String,
    val method: String = "update_topo",
    val timestamp: Long,
    val data: ProductTopoDeviceDTO,
)

data class ProductTopoDeviceDTO(
    val sn: String? = null,
    val domain: String,
    val type: Int,
    @SerializedName("device_type_name")
    val deviceTypeName: String,
    @SerializedName("sub_type")
    val subType: Int,
    @SerializedName("device_secret")
    val deviceSecret: String,
    val nonce: String,
    @SerializedName("thing_version")
    val thingVersion: String,
    @SerializedName("sub_devices")
    val subDevices: List<ProductTopoDeviceDTO> = emptyList(),
    val index: String? = null,
)
