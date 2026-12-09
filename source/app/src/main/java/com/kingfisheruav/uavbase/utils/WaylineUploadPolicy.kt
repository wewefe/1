package com.kingfisheruav.uavbase.utils

fun shouldUploadOriginalWayline(waylineType: String?, waylineCount: Int): Boolean {
    if (waylineCount > 1) {
        return true
    }
    return when (waylineType) {
        "mapping2d", "mapping3d", "mappingStrip", "targetdetection" -> true
        else -> false
    }
}
