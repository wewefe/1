package com.kingfisheruav.uavbase.utils

import androidx.annotation.StringRes
import com.kingfisheruav.uavbase.R
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.CameraKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.ProductKey
import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.keyvalue.value.camera.CameraType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.wpmz.value.mission.WaylineDroneInfo
import dji.v5.manager.KeyManager

@StringRes
fun waylineBlockReason(connected: Boolean, aircraft: ProductType?, planned: WaylineDroneInfo?, camera: CameraType?): Int? =
    nativeWaylineBlockReason(connected, aircraft?.name, planned?.droneType?.name, planned?.droneSubType, camera?.name)

@StringRes
internal fun nativeWaylineBlockReason(connected: Boolean, aircraft: String?, planned: String?, subtype: Int? = null, camera: String? = null): Int? = when {
    !connected -> R.string.waylineErrNoUav
    aircraft == null || aircraft == "UNKNOWN" || aircraft == "UNRECOGNIZED" -> R.string.wpAircraftUnknown
    aircraft == "DJI_MINI_3_PRO" -> R.string.wpMiniPreviewOnly
    planned == "EA230" && aircraft != "DJI_MATRICE_4D_SERIES" -> R.string.wpM4dMismatch
    planned == "EA230" && ((subtype == 0 && camera == "M4TD") || (subtype == 1 && camera == "M4D")) -> R.string.wpM4dVariantMismatch
    else -> null
}

/** Check live SDK values immediately before handing a native mission to the aircraft. */
fun currentWaylineBlockReason(planned: WaylineDroneInfo?): Int? {
    val keys = KeyManager.getInstance()
    return waylineBlockReason(
        keys.getValue(KeyTools.createKey(FlightControllerKey.KeyConnection)) == true,
        keys.getValue(KeyTools.createKey(ProductKey.KeyProductType)),
        planned,
        keys.getValue(KeyTools.createKey(CameraKey.KeyCameraType, ComponentIndexType.LEFT_OR_MAIN))
    )
}
