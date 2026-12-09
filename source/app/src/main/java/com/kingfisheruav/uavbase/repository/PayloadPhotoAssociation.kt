package com.kingfisheruav.uavbase.repository

import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.db.entity.PhotoGenerationReceipt
import com.kingfisheruav.uavbase.models.dto.PayloadMediaMsgContentDTO
import com.kingfisheruav.uavbase.services.PayloadService
import com.kingfisheruav.uavbase.services.PhotoReceiptStore
import com.kingfisheruav.uavbase.utils.AppLog
import kotlinx.coroutines.delay

/** Resolves an already durable file notice without ever making a ground sample an upload task. */
internal class PayloadPhotoAssociation(
    private val store: PhotoReceiptStore,
    private val history: PayloadService,
    private val sameSource: (PhotoGenerationReceipt) -> Boolean,
    private val staticOrigin: (String?, String) -> String?,
    private val concentration: (LocalMetharenDO) -> Float,
    private val onQueued: () -> Unit,
    private val report: suspend (LocalMetharenDO, PayloadMediaMsgContentDTO) -> Unit,
    private val wait: suspend (Long) -> Unit = { delay(it) },
    private val missingVersion: (PhotoGenerationReceipt) -> String? = { null }
) {
    suspend fun process(receipt: PhotoGenerationReceipt) {
        val sample = findSample(receipt)
        if (sample == null || !sameSource(receipt)) {
            store.receipts.finishLocal(receipt.key)
            AppLog.i("MediaRepository", "photo local only: missing history or source port=${receipt.port} order=${receipt.order}")
            return
        }
        val positive = concentration(sample) > 0
        if (sample.packetVersionKey != null) {
            store.associate(receipt.key, null) {
                if (positive) attach(receipt, sample)
            }
            return
        }
        // A later flight may reuse the same order. A delayed flight photo may legitimately
        // arrive on the ground, but its flight sample must already date from before the notice.
        if (!receipt.flyingAtReceipt && sample.createTime.time > receipt.receivedAt) {
            store.receipts.finishLocal(receipt.key)
            return
        }
        val alarm = if (positive) sample else {
            wait(3_000)
            history.getHistoryData(sample.dataId, sample.versionKey, (sample.orderId.toLong() + 1).toString())
                ?.takeIf { it.packetVersionKey == null && it.sourceFile.isNullOrEmpty() && concentration(it) > 0 }
        }
        if (!sameSource(receipt)) {
            store.receipts.finishLocal(receipt.key)
            return
        }
        val target = alarm ?: sample
        val task = MessageRetryDO(
            dataId = receipt.gateway.orEmpty(), version = receipt.version ?: target.versionKey, messageType = "photo",
            startOrderId = target.orderId.toString(), startLat = target.lat?.toString(), startLon = target.lon?.toString(),
            recordingStartTime = 0, recordStartTime = receipt.receivedAt, handleState = 0, payloadIndex = receipt.port,
            fileNameList = receipt.fileName, fileIndexList = "", mediaPullState = MessageRetryDO.MEDIA_PULL_WAIT,
            mediaUploadState = MessageRetryDO.MEDIA_UPLOAD_WAIT
        )
        val linked = store.associate(receipt.key, task, eligible = {
            sameSource(receipt) && history.getHistoryData(target.dataId, target.versionKey, target.orderId.toString()) != null
        }) { if (alarm != null) attach(receipt, alarm) }
        if (linked) {
            onQueued()
            AppLog.i("MediaRepository", "photo linked port=${receipt.port} order=${receipt.order}")
            if (alarm != null) report(alarm, PayloadMediaMsgContentDTO(
                receipt.fileName, alarm.orderId.toString(), receipt.version, receipt.receivedAt,
                receipt.gateway.orEmpty(), receipt.sourceVersion, alarm.versionKey, receipt.key
            ))
        }
    }

    private suspend fun findSample(receipt: PhotoGenerationReceipt): LocalMetharenDO? {
        var version = receipt.version
        do {
            if (sameSource(receipt)) {
                if (version == null) version = missingVersion(receipt)?.also { store.receipts.fillVersion(receipt.key, it) }
                val segment = receipt.staticVersion ?: staticOrigin(version, receipt.order)
                val sample = if (segment != null) history.getHistoryData(receipt.gateway, segment, receipt.order)
                    else history.getMediaHistoryData(version, receipt.order, receipt.sourceVersion)
                if (sample != null) return sample
            }
            if (store.receipts.reserveRetry(receipt.key, System.currentTimeMillis()) == 0) return null
            wait(1_000)
        } while (true)
    }

    private suspend fun attach(receipt: PhotoGenerationReceipt, sample: LocalMetharenDO) {
        // Re-read inside the receipt transaction; two photos can belong to one sample.
        val current = history.getHistoryData(sample.dataId, sample.versionKey, sample.orderId.toString()) ?: return
        val files = current.sourceFile.orEmpty()
        if (receipt.fileName !in files) history.updateHistoryData(current, files + receipt.fileName, receipt.port)
    }
}
