package com.kingfisheruav.uavbase.services

import android.content.Context
import androidx.room.withTransaction
import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.db.entity.MessageRetryOverviewDO
import com.kingfisheruav.uavbase.db.entity.OffsetDataConverters
import com.kingfisheruav.uavbase.models.request.MediaSyncRequest
import com.kingfisheruav.uavbase.repository.PipelineRepository
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.RequestFactory
import com.kingfisheruav.uavbase.utils.RetrofitClient
import dji.sdk.keyvalue.value.mop.PipelineState
import dji.sdk.keyvalue.value.mop.TransmissionControlType
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.error.IDJIError
import dji.v5.manager.datacenter.media.MediaFile
import dji.v5.manager.datacenter.media.MediaFileDownloadListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import javax.inject.Inject

class MessageRetryService @Inject constructor(private val uavDatabase: UavDatabase,
                                              private val pipelineRepository: PipelineRepository,
                                              private val photoReceipts: PhotoReceiptStore) {

    internal val photoClearGeneration get() = photoReceipts.generation

    @Volatile
    private var pendingSyncClearVersion = 0L

    /**
     * 保存飞行记录媒体文件关系数据
     */
    suspend fun saveMessageRetry(messageRetryDO: MessageRetryDO):Int {
//        AppLog.i("MessageRetryService", "saveMessageRetry ... $messageRetryDO")
        return uavDatabase.messageRetryDao().saveData(messageRetryDO).toInt()
    }

    suspend fun updateMessageRetryOffset(messageRetryDO: MessageRetryDO) {
        OffsetDataConverters().fromOffsetData(messageRetryDO.offsetData)?.let{
            uavDatabase.messageRetryDao().updateOffset(messageRetryDO.id!!, it)
        }
    }

    suspend fun updateMessageRetryFinishIndex(messageRetryDO: MessageRetryDO, fileIndex:Int) {
        var finishFileIndexList = messageRetryDO.finishFileIndexList?.let{
            it + ","+fileIndex
        } ?: fileIndex.toString()

        uavDatabase.messageRetryDao().updateFinishFileIndex(messageRetryDO.id!!, finishFileIndexList)
    }



    suspend fun updateFileNameList(id:Int, fileNameList:String) {
        AppLog.d("MessageRetryService", "updateFileNameList $id $fileNameList")
        uavDatabase.messageRetryDao().updateFileNameList(id, fileNameList)
    }

    suspend fun updateGeneratedMedia(messageRetryDO: MessageRetryDO) {
        val id = messageRetryDO.id ?: return
        uavDatabase.messageRetryDao().updateGeneratedMedia(
            id,
            messageRetryDO.fileIndexList,
            messageRetryDO.fileNameList,
            messageRetryDO.handleState
        )
    }

    suspend fun updateMediaPullState(messageRetryDO: MessageRetryDO, pullState: String?, localFilePath: String?) {
        val id = messageRetryDO.id ?: return
        messageRetryDO.mediaPullState = pullState
        messageRetryDO.localFilePath = localFilePath
        uavDatabase.messageRetryDao().updateMediaPullState(id, pullState, localFilePath)
    }

    suspend fun updateMediaUploadState(messageRetryDO: MessageRetryDO, uploadState: String?, cloudObjectKey: String?) {
        val id = messageRetryDO.id ?: return
        messageRetryDO.mediaUploadState = uploadState
        messageRetryDO.cloudObjectKey = cloudObjectKey
        uavDatabase.messageRetryDao().updateMediaUploadState(id, uploadState, cloudObjectKey)
    }

    suspend fun updateHandleState(messageRetryDO: MessageRetryDO, handleState: Int) {
        val id = messageRetryDO.id ?: return
        messageRetryDO.handleState = handleState
        uavDatabase.messageRetryDao().updateHandleState(id, handleState)
    }

    /**
     * 查询dataId = null or dataId = "" or dataId = :dataId
     */
    suspend fun waitSyncData(dataId: String?): List<MessageRetryDO> {
//        if (dataId == null) {
//            return mutableListOf()
//        }
        var searchDataId = dataId ?: ""

        return uavDatabase.messageRetryDao().waitHandleData(searchDataId, listOf(0, 2))
    }

    suspend fun waitSyncAllData(): List<MessageRetryDO> {
        return uavDatabase.messageRetryDao().waitHandleAllData(listOf(0, 2))
    }

    suspend fun waitSyncMediaData(): List<MessageRetryDO> {
        return uavDatabase.messageRetryDao().waitHandleMediaData(listOf(0, 2))
    }

    suspend fun waitSyncMqttData(dataId: String?): List<MessageRetryDO> {
//        if (dataId == null) {
//            return mutableListOf()
//        }
        var searchDataId = dataId ?: ""

        return uavDatabase.messageRetryDao().waitHandleMqttData(searchDataId, listOf(0, 2))
    }

    suspend fun waitSyncAllMqttData(): List<MessageRetryDO> {
        return uavDatabase.messageRetryDao().waitHandleAllMqttData(listOf(0, 2))
    }

    suspend fun syncOverviewData(startTime: Long): List<MessageRetryOverviewDO> {
        return uavDatabase.messageRetryDao().syncOverviewData(startTime)
    }

    suspend fun rangeOverviewData(startTime: Long) = photoReceipts.rangeOverview(startTime)

    suspend fun delete(messageRetryDO: MessageRetryDO) {
        uavDatabase.messageRetryDao().deleteOne(messageRetryDO.id)
    }

    suspend fun clearAll() {
        uavDatabase.withTransaction {
            photoReceipts.cancelPending()
            uavDatabase.photoGenerationDao().deleteAll()
            uavDatabase.messageRetryDao().deleteAll()
        }
    }

    suspend fun pendingSyncDataForClear(): List<MessageRetryDO> {
        return uavDatabase.messageRetryDao().pendingSyncDataForClear()
    }

    suspend fun clearPendingSyncData(): Int {
        pendingSyncClearVersion++
        return uavDatabase.withTransaction {
            photoReceipts.cancelPending()
            uavDatabase.messageRetryDao().deletePendingSyncData()
        }
    }

    fun markPendingSyncDataClearRequested() {
        pendingSyncClearVersion++
    }

    fun currentPendingSyncClearVersion(): Long {
        return pendingSyncClearVersion
    }


    suspend fun incrementRetryNum(messageRetryDO: MessageRetryDO) {
        uavDatabase.messageRetryDao().incrementRetryNum(messageRetryDO.id)
    }

    /**
     * 分块上传文件，分块大小：2000000 byte (≈2MB)
     */
    suspend fun syncMediaFile(
        messageRetryDO: MessageRetryDO,
        mediaFile: MediaFile,
        context: Context,
        syncCurrentFileProgress: (mediaName:String, mediaSize:Long, currentSize:Long, progressType:String) -> Unit
    ): Boolean {
        /**
         * 分块上传单个文件
         * 1. 查询当前文件已上传字节偏移量；
         * {如果偏移量== 文件大小，表示已上传完成；则直接返回成功； }
         * 2. 按字节偏移量拉取负载中的文件数据，分块保存到临时目录并写入队列；
         * {
         *      拉取的数据如果为空，则返回false；并重置偏移量，等待下次从头开始拉取文件；
         * }
         * 3. 消费队列数据，上传文件到服务端；
         * {
         *     接口返回成功：
         *              continue:表示继续上传
         *              finish:表示上传完成
         *     接口返回失败：
         *              退出当前上传队列，返回false；重置偏移量，等待下次从头开始拉取文件上传
         * }
         *
         * 拉取进度更新说明：
         * 1. 拉取负载时实时更新拉取到的字节数量汇总，并展示实时拉取进度；
         * 推送进度更新说明：
         * 1. 上传接口返回成功，更新当前偏移量到进度中；
         *
         * 错误处理说明：
         *
         * 文件偏移量更新说明：
         *     上传接口返回成功，更新当前文件偏移量；
         *
         *     重置偏移量的情况：
         *          拉取文件返回的数据为空；
         *          上传接口返回错误；
         *
         */
        // 临时文件目录
        val externalFilesDir = context.getExternalFilesDir(null)
        val mediaTmpDir = File(externalFilesDir, "/mediaTmp")
        if (!mediaTmpDir.exists()) {
            mediaTmpDir.mkdirs()
        }
        // 文件同步状态：默认false,全部上传完成表示成功
        var syncStatus = false
        try {
            // 上传偏移量
            var pushOffset:Long = 0
            // 文件上传分块大小限制：2MB
            val chunkSize = 2000000
            // 上传前清空临时目录下的文件
            mediaTmpDir.listFiles()?.forEach {
               AppLog.d("MessageRetryService", "deleteMediaFile $it")
                it.delete()
            }
            // 上传前停止所有的从负载拉取文件的任务
            mediaFile.stopPullOriginalMediaFileFromCamera(object:CompletionCallback{
                override fun onSuccess() {}
                override fun onFailure(p0: IDJIError) {}

            })

            // 获得数据库中记录的上传文件偏移量
            pushOffset = messageRetryDO.offsetData?.getOrDefault(mediaFile.fileName, 0L) ?: 0L

            // 数据库文件标记偏移量更新，并写入数据库
            if (messageRetryDO.offsetData == null) {
                messageRetryDO.offsetData = mutableMapOf()
            }
           AppLog.d("MessageRetryService:${mediaFile.fileName}", "start handle file sync, startOffset ${pushOffset} fileSize: ${mediaFile.fileSize}")

            // 如果偏移量==文件大小，表示已上传完成；发送100% push消息
            if (pushOffset == mediaFile.fileSize) {
               AppLog.d("MessageRetryService:${mediaFile.fileName}", "file uploaded, startOffset ${pushOffset} fileSize: ${mediaFile.fileSize}")
                syncCurrentFileProgress(mediaFile.fileName, mediaFile.fileSize, pushOffset, "finish")
                return true
            }
            // 开始执行上传
            var resultStatus = runBlocking {
                // 文件拉取、上传队列
                val queue = Channel<MutableMap<String, String>>(capacity = 10000) // 定义一个容量为100的队列
                val doneSignal = CompletableDeferred<Unit>() // 定义一个信号，用于通知消费者生产者已经完成
                val resultSignal = CompletableDeferred<Boolean>()
                var shouldContinue = true
                // 拉取文件大小
                var currentPullSize:Long = 0
                // 单分块文件大小，对应每一个分块文件的大小
                var partFileSize = 0
                // 总分块文件数量-用于分块文件编码
                var partFileNum = 0
                // 单个分片文件名称
                var partFileName = mediaFile.fileName+"."+partFileNum
                // 分片文件
                var op = withContext(Dispatchers.IO) {
                    FileOutputStream(File(mediaTmpDir, partFileName))
                }
               AppLog.d("MessageRetryService:${mediaFile.fileName}", "start handle part file ${partFileName}")
                val startPullOffset = pushOffset
                mediaFile.pullOriginalMediaFileFromCamera(
                    startPullOffset,
                    object : MediaFileDownloadListener {
                        override fun onStart() {
                            // 初始拉取文件总字节数=0
                            currentPullSize = 0
                        }

                        override fun onProgress(total: Long, current: Long) {
//                            currentPullSize = current
//                            syncCurrentFileProgress(mediaFile.fileName, mediaFile.fileSize, currentPullSize, "pull")
                        }

                        override fun onRealtimeDataUpdate(data: ByteArray?, position: Long) {
                            if (!shouldContinue) {
                                doneSignal.complete(Unit)
                                return
                            }

                            val pullDataSize = data?.size ?: 0
                            // 单文件字节汇总
                            partFileSize += pullDataSize
                            // 拉取文件字节汇总
                            currentPullSize += pullDataSize
                            // 同步设置拉取文件进度
//                            syncCurrentFileProgress(mediaFile.fileName, mediaFile.fileSize-startPullOffset, currentPullSize, "pull")
                            //拉取字节写入分片文件
                            op.write(data)
                           AppLog.d("MessageRetryService:${mediaFile.fileName}", "handle part file ${partFileName} partSize:${partFileSize} fullPullSize:${currentPullSize}")

                            // 判断当前分片文件大小是否达到分片大小限制，达到后重新定义新的分片文件、编号累加
                            if (partFileSize > chunkSize) {
                               AppLog.d("MessageRetryService:${mediaFile.fileName}", "handle part file finish ${partFileName} partSize:${partFileSize} fullPullSize:${currentPullSize}")

                                // 开始下一个分片，发送消息到队列；关闭前一个文件流
                                val message = mutableMapOf(
                                    "partFile" to partFileName.toString(),
                                    "partFileSize" to partFileSize.toString()
                                )
                                partFileSize = 0
                                partFileNum++
                                op.close()
                                partFileName = mediaFile.fileName+"."+partFileNum
                               AppLog.d("MessageRetryService:${mediaFile.fileName}", "start handle part file ${partFileName}")
                                op = FileOutputStream(File(mediaTmpDir, partFileName))
                                launch {
                                    queue.send(
                                        message
                                    )
                                }
                            }
                        }

                        override fun onFinish() {
                            if (!shouldContinue) {
                                doneSignal.complete(Unit)
                                op.close()
                                return
                            }
                            // 关闭最后一个文件的流
                            op.close()
                            // 如果分片文件字节不为空，则写入消息。
                            if (partFileSize > 0 ) {
                               AppLog.d("MessageRetryService:${mediaFile.fileName}", "handle part file finish ${partFileName} partSize:${partFileSize} fullPullSize:${currentPullSize}")

                                launch {
                                    queue.send(mutableMapOf("partFile" to partFileName, "partFileSize" to partFileSize.toString()))
                                }
                            }
                            // 发送完成信号
                            doneSignal.complete(Unit)
                            // 增加判断，如果拉取的文件是空的。则重置文件上传偏移量0
                            if (currentPullSize != mediaFile.fileSize-startPullOffset) {
                                messageRetryDO.offsetData!!.put(mediaFile.fileName, 0)
                                launch(Dispatchers.IO) {
                                    updateMessageRetryOffset(messageRetryDO)
                                }
                                syncCurrentFileProgress(mediaFile.fileName, mediaFile.fileSize, 0, "pullFailure")
                            }
                        }

                        override fun onFailure(error: IDJIError?) {
                            doneSignal.complete(Unit)
                            shouldContinue = false
                            op.close()
                            resultSignal.complete(false)
                        }
                    })
                // 消费队列数据，执行文件上传；状态更新到数据库
                val queueConsumerJob = launch(Dispatchers.IO) {
                   AppLog.d("MessageRetryService:${mediaFile.fileName}", "start handle queue to push partFileNum:${partFileNum}")

                    queue.consumeEach{ partFileMap ->
                        if (!shouldContinue) return@consumeEach
                        // 读取队列中的文件路径、文件大小
                        val onePartFileName = partFileMap.get("partFile")!!
                        val onePartFileSize = partFileMap.get("partFileSize")!!.toInt()
                       AppLog.d("MessageRetryService:${mediaFile.fileName}",
                            "handle queue to push partFile:${onePartFileName} partSize:${onePartFileSize} " +
                                    "pushOffset:${pushOffset} allFileSize:${mediaFile.fileSize}")
                        // 文件对象
                        val oneFileObj = File(mediaTmpDir, onePartFileName)
                        //组合文件上传接口的formdata
                        val mediaRequestFormBuilder =
                            RequestFactory.toFormData(MediaSyncRequest.init(messageRetryDO, mediaFile, pushOffset))
                        mediaRequestFormBuilder.addFormDataPart(
                            "syncFile", mediaFile.fileName, oneFileObj.readBytes().toRequestBody("application/octet-stream".toMediaType())
                        )

                        // 请求文件上传接口
                        val apiResult = withContext(Dispatchers.IO) {
                            RetrofitClient.getMediaApi().mediaSync(mediaRequestFormBuilder.build());
                        }
                        // 请求后删除本地文件，释放空间
                        oneFileObj.delete()
                        // 判断请求，如果请求失败则重置当前文件的偏移量 = 0；不再向下执行
                       AppLog.d("MessageRetryService:${mediaFile.fileName}",
                            "handle queue to push  apiResult:${apiResult} partFile:${onePartFileName} partSize:${onePartFileSize} ")
                        // 请求成功则更新上传索引
                        pushOffset += onePartFileSize
                        if (!apiResult.isSuccess) {
                            shouldContinue = false
                           AppLog.d("MessageRetryService:${mediaFile.fileName}",
                                "handle queue to push api failure to reset pushOffset=0 partFile:${onePartFileName} partSize:${onePartFileSize} ")
                            if (apiResult.code == "504") {
                                // 重置上传进度，重新上传
                                messageRetryDO.offsetData!!.put(mediaFile.fileName, 0)
                                updateMessageRetryOffset(messageRetryDO)
                            }
                            syncCurrentFileProgress(mediaFile.fileName, mediaFile.fileSize, pushOffset, "pushFailure")
                            resultSignal.complete(false)
                            return@consumeEach
                        }


                        messageRetryDO.offsetData!!.put(mediaFile.fileName, pushOffset)
                        updateMessageRetryOffset(messageRetryDO)
                        syncCurrentFileProgress(mediaFile.fileName, mediaFile.fileSize, pushOffset, "push")
                       AppLog.d("MessageRetryService:${mediaFile.fileName}",
                            "handle queue to push update pushOffset:${pushOffset} partFile:${onePartFileName} partSize:${onePartFileSize} ")
//                        if (offset == mediaFile.fileSize) {
                        // 如果接口返回数据=finish,表示上传完成
                        if (apiResult.data == "finish") {
                            shouldContinue = false
                            syncStatus = true
                            syncCurrentFileProgress(mediaFile.fileName, mediaFile.fileSize, mediaFile.fileSize, "finish")
                            updateMessageRetryFinishIndex(messageRetryDO, mediaFile.fileIndex)
                            resultSignal.complete(true)
                            return@consumeEach
                        }
                    }
                }
                val closerJob = launch{
                    doneSignal.await()
                   AppLog.d("MessageRetryService:${mediaFile.fileName}","close queue")
                    queue.close()
                }
               AppLog.d("MessageRetryService:${mediaFile.fileName}","queueConsumerJob join")
                queueConsumerJob.join()
               AppLog.d("MessageRetryService:${mediaFile.fileName}","closerJob join")
                closerJob.join()

                resultSignal.await()
            }
           AppLog.d("MessageRetryService:${mediaFile.fileName}","syncStatus:${resultStatus}")
            return resultStatus
        } catch (e: Exception) {
            AppLog.e("MessageRetryService:${mediaFile.fileName}","sync error:", e)

            return false
        } finally {
//            currentFile.delete()
        }

    }

    /**
     * with mop
     * 分块上传文件，单次拉取500KB
     * 每次完整拉取照片后，再上传
     */
    suspend fun syncMediaFileWithMop(
        messageRetryDO: MessageRetryDO,
        fileName: String,
        context: Context,
        syncCurrentFileProgress: (mediaName:String, mediaSize:Long, currentSize:Long, progressType:String) -> Unit
    ): Boolean {
        /**
         * 分块上传单个文件
         * 1. 查询当前文件已上传字节偏移量；
         * {如果偏移量== 文件大小，表示已上传完成；则直接返回成功； }
         * 2. 按字节偏移量拉取负载中的文件数据，分块保存到临时目录并写入队列；
         * {
         *      拉取的数据如果为空，则返回false；并重置偏移量，等待下次从头开始拉取文件；
         * }
         * 3. 消费队列数据，上传文件到服务端；
         * {
         *     接口返回成功：
         *              continue:表示继续上传
         *              finish:表示上传完成
         *     接口返回失败：
         *              退出当前上传队列，返回false；重置偏移量，等待下次从头开始拉取文件上传
         * }
         *
         * 拉取进度更新说明：
         * 1. 拉取负载时实时更新拉取到的字节数量汇总，并展示实时拉取进度；
         * 推送进度更新说明：
         * 1. 上传接口返回成功，更新当前偏移量到进度中；
         *
         * 错误处理说明：
         *
         * 文件偏移量更新说明：
         *     上传接口返回成功，更新当前文件偏移量；
         *
         *     重置偏移量的情况：
         *          拉取文件返回的数据为空；
         *          上传接口返回错误；
         *
         */
        // 临时文件目录
        val externalFilesDir = context.getExternalFilesDir(null)
        val mediaTmpDir = File(externalFilesDir, "/mediaTmp")
        if (!mediaTmpDir.exists()) {
            mediaTmpDir.mkdirs()
        }
        // 文件同步状态：默认false,全部上传完成表示成功
        var syncStatus = false
        try {
            // 上传前清空临时目录下的文件
            mediaTmpDir.listFiles()?.forEach {
               AppLog.d("syncMediaFileWithMop", "deleteMediaFile $it")
                it.delete()
            }

            // 数据库文件标记偏移量更新，并写入数据库
            if (messageRetryDO.offsetData == null) {
                messageRetryDO.offsetData = mutableMapOf()
            }
           AppLog.d("syncMediaFileWithMop", "file: ${fileName} start handle file sync,")

            return runBlocking {
                syncCurrentFileProgress(fileName,0,0, "pull")

                // 开始拉取文件
                val fileData = pullFileFromMop(fileName)
                if (fileData == null || fileData.isEmpty()) {
                    syncCurrentFileProgress(fileName,0,0, "pullFailure")

                    return@runBlocking false
                }
                val fileSize = fileData!!.size.toLong()

                // 开始上传文件
                //组合文件上传接口的formdata
                val mediaRequestFormBuilder =
                    RequestFactory.toFormData(MediaSyncRequest.init(messageRetryDO, fileName, fileSize, 0))
                mediaRequestFormBuilder.addFormDataPart(
                    "syncFile", fileName, fileData.toRequestBody("application/octet-stream".toMediaType())
                )

                // 请求文件上传接口
                val apiResult = withContext(Dispatchers.IO) {
                    RetrofitClient.getMediaApi().mediaSync(mediaRequestFormBuilder.build());
                }
                // 判断请求，如果请求失败则重置当前文件的偏移量 = 0；不再向下执行
               AppLog.d("syncMediaFileWithMop",
                    "handle queue to push  apiResult:${apiResult} partFile:${fileName} partSize:${fileSize} ")
                // 请求成功则更新上传索引
                if (!apiResult.isSuccess) {
                   AppLog.d("syncMediaFileWithMop",
                        "handle queue to push api failure to reset pushOffset=0 partFile:${fileName} partSize:${fileSize} ")
                    if (apiResult.code == "504") {
                        // 重置上传进度，重新上传
                        messageRetryDO.offsetData!!.put(fileName, 0)
                        updateMessageRetryOffset(messageRetryDO)
                    }
                    syncCurrentFileProgress(fileName, fileSize, fileSize, "pushFailure")
                    return@runBlocking false
                }


                messageRetryDO.offsetData!!.put(fileName, fileSize)
                updateMessageRetryOffset(messageRetryDO)
                syncCurrentFileProgress(fileName,fileSize,fileSize, "push")
               AppLog.d("syncMediaFileWithMop",
                    "handle queue to push update pushOffset:${fileSize} partFile:${fileName} partSize:${fileSize} ")
//                        if (offset == mediaFile.fileSize) {
                // 如果接口返回数据=finish,表示上传完成
                if (apiResult.data == "finish") {
                    syncCurrentFileProgress(fileName,fileSize,fileSize, "finish")
                    return@runBlocking true
                }
                return@runBlocking false
            }
        } catch (e: Exception) {
            AppLog.e("syncMediaFileWithMop","${fileName} sync error:", e)

            return false
        } finally {
        }

    }

    suspend fun pipelinIsUnreliable():Boolean {
        return pipelineRepository.getValidPipeline()?.let{
            it.pipelineState == PipelineState.CONNECTED && it.transmissionControlType == TransmissionControlType.UNRELIABLE
        } ?: false
    }

    /**
     * 拉取文件字节流（重试3次）
     */
    @OptIn(ExperimentalStdlibApi::class)
    suspend fun pullFileFromMop(fileName:String, shouldCancel: () -> Boolean = { false }):ByteArray? {
        // 获得mop锁
        var hasLockMop = false
        try {
            hasLockMop = pipelineRepository.lockMop()
            if (!hasLockMop) {
                return null
            }
            repeat(3) {
                if (shouldCancel()) {
                    AppLog.i("MessageRetryService", "cancel pull mop file because aircraft is flying $fileName")
                    return null
                }
                delay(100L)
                try {
                    if (shouldCancel()) {
                        AppLog.i("MessageRetryService", "cancel pull mop file before request $fileName")
                        return null
                    }
                    // 发送拉取文件请求
                    var sendData = ByteBuffer.allocate(4 + fileName.length)
                        .put(ConstantUtil.PAYLOAD_MOP_MSG_CONTROL_HEAD)
                        .putShort(0.toShort())
                        .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE)
                        .put(fileName.toByteArray(Charset.defaultCharset())).array()
                    val result = pipelineRepository.writeData(sendData)
                    AppLog.i(
                        "MessageRetryService",
                        "send ${sendData.size} $fileName ${sendData.joinToString(" ") { "%02x".format(it.toInt() and
                                0XFF) }} " +
                                "result $result"
                    )
                    // 读取文件
                    // The start response is only 5 bytes. Use a small receive buffer here to
                    // avoid the M400 MOP timeout caused by the previous 1 MB buffer.
                    val pipelineResult = pipelineRepository.readData(1024)
                    if (shouldCancel()) {
                        AppLog.i("MessageRetryService", "cancel pull mop file after request $fileName")
                        return null
                    }
                    AppLog.i(
                        "MessageRetryService",
                        "pipeline partResultResult ${pipelineResult?.size}"
                    )
                    if (pipelineResult == null) {
                        // 跳过当前循环
                        return@repeat
                    }
                    AppLog.i(
                        "MessageRetryService",
                        "pipeline result msg ${
                            pipelineResult.joinToString(" ") {
                                "%02x".format(it.toInt() and 0xFF)
                            }
                        }"
                    )
                    // 负载返回文件不存在
                    if (pipelineResult.get(0) != ConstantUtil.PAYLOAD_MOP_MSG_CONTROL_RESP_HEAD
                        || pipelineResult.get(4) != ConstantUtil.PAYLOAD_MSG_ACK
                    ) {
                        return@repeat
                    }

                    // 如果成功，则循环发送拉取文件请求（按序号拉取)
                    var partSort = 1
                    val baos = ByteArrayOutputStream() // 用于在内存中合并文件流
                    while (true) {
                        if (shouldCancel()) {
                            AppLog.i("MessageRetryService", "cancel pull mop file part=$partSort $fileName")
                            return null
                        }
                        // 开始拉取
                        var sendData = ByteBuffer.allocate(4)
                            .put(ConstantUtil.PAYLOAD_MOP_MSG_FILE_HEAD)
                            .putShort(partSort.toShort())
                            .put(ConstantUtil.PAYLOAD_MSG_CONTROL_HEAD).array()
                        var resultData = pipelineRepository.writeData(sendData)
                        AppLog.i(
                            "MessageRetryService",
                            "$partSort send ${sendData.size} ${
                                sendData.joinToString(" ") {
                                    "%02x".format(it.toInt() and 0XFF)
                                }
                            } result $resultData"
                        )
                        // 判断响应
                        // A payload part is currently 512004 bytes including its protocol header.
                        val partResult = pipelineRepository.readData(600 * 1024)
                        if (shouldCancel()) {
                            AppLog.i("MessageRetryService", "cancel pull mop file after part=$partSort $fileName")
                            return null
                        }
                        AppLog.i(
                            "MessageRetryService",
                            "$partSort pipeline partResultResult ${partResult?.size}"
                        )

                        if (partResult != null) {
                            AppLog.i(
                                "MessageRetryService",
                                "$partSort pipeline result msg ${
                                    partResult.joinToString(" ") {
                                        "%02x".format(it.toInt() and 0xFF)
                                    }
                                }"
                            )

                        }
                        if (partResult != null && partResult.get(0) == ConstantUtil.PAYLOAD_MOP_MSG_FILE_RESP_HEAD
                        ) {
                            // 表示成功,生成文件流
                            baos.write(partResult.copyOfRange(4, partResult.size))
                        } else if (partResult != null && partResult.get(0) == ConstantUtil.PAYLOAD_MOP_MSG_FILE_END_RESP_HEAD) {

                            // 判断如果接收到的数据长度是5,且最后一位是00.表示失败
                            if (partResult.size == 5 && partResult.get(4) == ConstantUtil.PAYLOAD_MSG_NULL)  {
                                return@repeat
                            }

                            //表示文件接收完成，验证文件md5码
//                        val endMd5 =
//                            partResult.copyOfRange(4, 9).toString(
//                                Charset.defaultCharset()
//                            );
                            // 获取合并后的完整文件数据
                            val mergedData = baos.toByteArray()

                            // 取索引1,2的byte，转换为int 比较文件大小
                            val resultSize = ByteBuffer.wrap(partResult.copyOfRange(4,8)).order(ByteOrder.BIG_ENDIAN).int
                            if (resultSize == mergedData.size) {
                                return mergedData
                            } else {
                                return@repeat
                            }

//                        // 计算MD5
//                        val md = MessageDigest.getInstance("MD5")
//                        val md5Bytes = md.digest(mergedData)
//
//                        val md5Str = md5Bytes.toHexString()
//                        val checkResult = md5Str == endMd5
//                        if (!checkResult) {
//                            return@repeat
//                        }
//                        return mergedData
                        } else {
                            return@repeat
                        }
                        partSort++
                    }

                    return null
                } catch (e: Exception) {
                    AppLog.e("MessageRetryService", e.message ?: "", e)
                }
            }
        } finally{
            if (hasLockMop) {
                pipelineRepository.unlockMop()
            }
        }

        return null
    }
}
