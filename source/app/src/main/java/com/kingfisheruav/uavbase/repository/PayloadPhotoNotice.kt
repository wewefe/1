package com.kingfisheruav.uavbase.repository

import com.kingfisheruav.uavbase.db.entity.PhotoGenerationReceipt
import com.kingfisheruav.uavbase.utils.ConstantUtil

internal data class PayloadPhotoFile(val name: String, val index: String?, val order: String) {
    companion object {
        fun parse(frame: String): PayloadPhotoFile? {
            val prefix = ConstantUtil.PAYLOAD_MSG_PREFIX_NEW_MDEIA
            if (!frame.startsWith(prefix)) return null
            val parts = frame.removePrefix(prefix).split(',')
            val name = parts.first()
            val order = parts.getOrNull(2)?.trim() ?: return null
            if (!name.endsWith(".jpg") || order.toIntOrNull() == null) return null
            return PayloadPhotoFile(name, parts[1].trim().ifEmpty { null }, order)
        }
    }
}

internal data class PayloadPhotoNotice(val receipt: PhotoGenerationReceipt, val binding: String, val clearGeneration: Long)
