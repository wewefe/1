package com.kingfisheruav.uavbase.utils

import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.keyvalue.value.remotecontroller.RcFirmwareType
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType

/**
 * 首页飞行器卡片使用的机型简称。
 *
 * 集中维护这套映射，避免飞行器标题和内置相机的兼容名称出现不一致。
 */
fun resolveAircraftShortName(
    productType: ProductType,
    rcType: RemoteControllerType?,
    rcFirmwareType: RcFirmwareType? = null,
): String = when (rcType) {
    RemoteControllerType.M300_RTK_RC -> "M300_RTK"
    RemoteControllerType.DJI_RC_PRO -> when (productType) {
        ProductType.DJI_MAVIC_3_ENTERPRISE_SERIES -> "M3E"
        else -> "M3D"
    }
    RemoteControllerType.DJI_RC_PLUS_2 -> when (productType) {
        ProductType.DJI_MATRICE_400 -> "Matrice 400"
        ProductType.DJI_MATRICE_4D_SERIES -> "M4D"
        else -> "M4D"
    }
    else -> when (rcFirmwareType) {
        RcFirmwareType.M300_RTK -> "M300_RTK"
        RcFirmwareType.M350_RTK -> "M350_RTK"
        RcFirmwareType.M30_SERIES -> "M30"
        RcFirmwareType.MAVIC_3 -> "M3"
        else -> ""
    }
}
