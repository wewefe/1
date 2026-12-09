package com.kingfisheruav.uavbase.repository

import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConstantUtil
import dji.sdk.keyvalue.value.mop.PipelineDeviceType
import dji.sdk.keyvalue.value.mop.PipelineState
import dji.sdk.keyvalue.value.mop.TransmissionControlType
import dji.v5.manager.mop.DataResult
import dji.v5.manager.mop.Pipeline
import dji.v5.manager.mop.PipelineConnectionListener
import dji.v5.manager.mop.PipelineManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 通道管理仓库
 */
@Singleton
class PipelineRepository @Inject constructor(
    private val flightRepository: FlightRepository
) {
    private val TAG = this::class.simpleName

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)


    /**
     * mop锁定状态，锁定时无法进行其他操作
     */
    private val _mopPullFillLock = MutableStateFlow<Long?>(null)



    /**
     * 初始化的mop通道：使用时判断是否为空，是否已连接
     */
    private var _pipeline: Pipeline? = null

    init {
        scope.launch(Dispatchers.IO) {
            flightRepository.flightControllerConnection.collect{ state ->
                if (!state) {
                    closePipeline()
                }
            }
        }
    }

    /**
     * 执行锁定mop通道，false标识锁定失败， true标识锁定成功
     */
    fun lockMop():Boolean{
        // 判断是否可以lock
        val lockTime = _mopPullFillLock.value ?: 0
        val nowTime = System.currentTimeMillis()
        // 锁定时间超过30秒则可以重新获得锁
        if (nowTime - lockTime > 30000) {
            _mopPullFillLock.value = nowTime
            return true;
        } else {
            return false;
        }
    }

    fun unlockMop() {
        _mopPullFillLock.value = null
    }

    /**
     * 获得有效的pipeline
     */
    suspend fun getValidPipeline(): Pipeline? = withContext(Dispatchers.IO){
        if (_pipeline != null && _pipeline?.pipelineState == PipelineState.CONNECTED) {
            return@withContext _pipeline;
        }
        var pipelineResult = PipelineManager.getInstance().pipelines.get(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID)
        if (pipelineResult != null && pipelineResult.pipelineState == PipelineState.CONNECTED) {
            _pipeline = pipelineResult
            return@withContext _pipeline
        }

        val listenerObj= object: PipelineConnectionListener {
            override fun onPipelineConnectionUpdate(pipelineMap: MutableMap<Int, Pipeline>?) {
                AppLog.i("pipelineManager", "pipelineMap $pipelineMap")
                var pipeline = pipelineMap?.get(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID)
                if (pipeline != null && pipeline.pipelineState == PipelineState.CONNECTED) {
                    _pipeline = pipeline
                }
            }
        }
        PipelineManager.getInstance().addPipelineConnectionListener(listenerObj)
        // 建立通道（同时发送不可靠/可靠连接）
        // 不可靠连接
        val unreliableConnect = PipelineManager.getInstance().connectPipeline(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID,
            PipelineDeviceType.PAYLOAD, TransmissionControlType.UNRELIABLE)
        AppLog.d("PipelineConnect", "pipeline unreliable connect result $unreliableConnect")
        // 可靠连接
        if (unreliableConnect != null) {
            val stableConnect = PipelineManager.getInstance().connectPipeline(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID,
                PipelineDeviceType.PAYLOAD, TransmissionControlType.STABLE)
           AppLog.d("PipelineConnect", "pipeline stable connect result $stableConnect")
        }


        // 等待连接建立（可能是可靠/不可靠连接）
        // 循环等待连接建立（最长 10 秒）
        var elapsedTime = 0L
        val timeout = 3000L
        val interval = 200L
        while ((_pipeline == null || _pipeline?.pipelineState != PipelineState.CONNECTED) && elapsedTime < timeout) {
            delay(interval)
            elapsedTime += interval
        }
        PipelineManager.getInstance().removePipelineConnectionListener(listenerObj)
        return@withContext _pipeline?.takeIf { it.pipelineState == PipelineState.CONNECTED }
    }

    /**
     * 关闭通道
     */
    fun closePipeline() {
        _pipeline?.let { PipelineManager.getInstance().disconnectPipeline(it.id, it.pipelineDeviceType, it.transmissionControlType) }
    }

    /**
     * 写数据（返回pipeline 数据对象）
     */
    suspend fun writeData(sendData: ByteArray):DataResult?{
        // 获得通道，如果通道不可用则返回null
        val pipeline = getValidPipeline()
        if (pipeline?.pipelineState != PipelineState.CONNECTED) {
            return null
        }
        var resultData: DataResult = pipeline.writeData(sendData)
       AppLog.d(TAG, "writeData length ${sendData.size} result $resultData")
        return resultData
    }

    /**
     * 读数据（返回数据流）
     */
    suspend fun readData(bufferSize: Int = 1124000):ByteArray?{
        // 读取数据缓冲区
        val readDataBuffer = ByteArray(bufferSize)
        // 获得通道，如果通过不可用则返回null
        val pipeline = getValidPipeline()
        if (pipeline?.pipelineState != PipelineState.CONNECTED) {
            return null
        }
        repeat(3) {
            readDataBuffer.fill(0)

            val readStartNs = System.nanoTime()
            val result = pipeline.readData(readDataBuffer)
            val elapsedMs = (System.nanoTime() - readStartNs) / 1_000_000
           AppLog.d(TAG, "readData bufferSize=$bufferSize elapsedMs=$elapsedMs thread=${Thread.currentThread().name} result=$result")
            if (result.length > 0) {
               AppLog.d(TAG, "readData length ${result.length} result $result")
                return readDataBuffer.copyOfRange(0, result.length)
            }
            delay(100)
        }
       AppLog.d(TAG, "readData length -1 result null")
        return null
    }
}
