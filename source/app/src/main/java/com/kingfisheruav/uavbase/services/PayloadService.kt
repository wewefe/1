package com.kingfisheruav.uavbase.services

//import com.kingfisheruav.uavbase.models.dto.PayloadDataCh4DTO
import androidx.room.withTransaction
import com.kingfisheruav.uavbase.utils.MethaneCaptureMode
import com.kingfisheruav.uavbase.db.DateConverter
import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.LocalMetharenHistoryDO
import com.kingfisheruav.uavbase.db.entity.MethaneHistoryAttitudeDO
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import com.kingfisheruav.uavbase.models.dto.mqtt.SupplementedMsgDTO
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.utils.ConstantUtil
import dji.sdk.keyvalue.value.common.ComponentIndexType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Date
import javax.inject.Inject

class PayloadService @Inject constructor(private val uavDatabase: UavDatabase) {

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())

    val localDataId = "device"


    /**
     * 清除历史数据
     */
    suspend fun cleanHistory(history: LocalMetharenHistoryDO?) {
        uavDatabase.withTransaction {
            if (history == null) {
                // 清除全部
                uavDatabase.payloadDao().cleanHistory()
                uavDatabase.payloadDao().cleanHistoryInfo()
            } else {
                // 只清除当前历史记录
                uavDatabase.payloadDao().deleteHistory(history.dataId, history.versionKey!!)
                uavDatabase.payloadDao().deleteHistoryInfo(history.dataId, history.versionKey!!)
            }
        }
    }

//    /**
//     * 更新汇总表的灵敏度数据  作废
//     */
//    suspend fun updateHistorySensitivity(versionKey:String, sensitivityLevel:Int, sensitivityDetail:String) {
//        val historyDO = uavDatabase.payloadDao().selectHistory(localDataId, versionKey)
//        if (historyDO == null) {
//            return;
//        }
//        uavDatabase.payloadDao().updateSensitivity(historyDO.historyId!!, sensitivityLevel, sensitivityDetail)
//
//    }


//    /**
//     * 版本号对应灵敏度过滤规则map（缓存）
//     */
//    private val versionSensitivityDetailMap = mutableMapOf<String, MethaneAdjustRuleDTO>()


//    suspend fun versionSensitivityDetailMapClean() {
//        versionSensitivityDetailMap.clear()
//    }

//    /**
//     * 获得版本号对应的默认灵敏度 过滤规则
//     */
//    suspend fun currentVersionSensitivity(versionKey:String?): MethaneAdjustRuleDTO {
//        if (versionKey == null) {
//            return ConstantUtil.sensitivityDetails(1)
//        }
//
//        var resultDTO = versionSensitivityDetailMap[versionKey]
//        if (resultDTO != null) {
//            return resultDTO
//        }
//        // 查询数据库
//        val historyDO = uavDatabase.payloadDao().selectHistory(localDataId, versionKey)
//        var sensitivityLevel:Int? = null
//        var sensitivityDetail: MethaneAdjustRuleDTO? = null
//        try {
//            sensitivityLevel = historyDO?.sensitivityLevel
//            sensitivityDetail = historyDO?.sensitivityDetail?.let{ GsonSingleton.gson.fromJson(it,
//                MethaneAdjustRuleDTO::class.java) }
//        } catch (e: Exception) {
//        }
//        if (sensitivityLevel == null) {
//            sensitivityLevel = 2
//        }
//        if (sensitivityDetail == null) {
//            sensitivityDetail = ConstantUtil.sensitivityDetails(sensitivityLevel)
//        }
//        versionSensitivityDetailMap.put(versionKey, sensitivityDetail)
//        return sensitivityDetail!!
//    }


    /**
     * 保存负载数据到数据库
     */
    suspend fun savePayloadDataToDB(sample: LocalMetharenDO, mode: MethaneCaptureMode) {
        uavDatabase.withTransaction {
            uavDatabase.payloadDao().save(sample)
            saveMethaneHistory(sample, mode)
        }
    }

    private suspend fun saveMethaneHistory(localMetharenDO: LocalMetharenDO, mode: MethaneCaptureMode) {
        // 查询是否有版本号，不存在则创建；存在则更新
        val historyDO = uavDatabase.payloadDao().selectHistory(localDataId, localMetharenDO.versionKey)
        if (historyDO == null) {
            val sensitivityLevel = ConstantUtil.sensitivity()
            val sensitivityDetail = GsonSingleton.gson.toJson(ConstantUtil.sensitivityDetails(sensitivityLevel))
            val insertDO = LocalMetharenHistoryDO(dataId = localDataId,
                versionKey = localMetharenDO.versionKey,
                lastOrderId = localMetharenDO.orderId,
                createTime = localMetharenDO.createTime,
                updateTime = localMetharenDO.createTime,
                alarmNum = if(localMetharenDO.isAlarm) 1 else 0,
                totalNum = 1,
                sourceVersion = localMetharenDO.sourceVersion,
                captureMode = mode,
                // 增加保存灵敏度数据
                sensitivityLevel = sensitivityLevel,
                sensitivityDetail = sensitivityDetail
                )
            uavDatabase.payloadDao().saveHistory(insertDO)
        } else {
            uavDatabase.payloadDao().appendHistorySample(
                historyDO.historyId!!, localMetharenDO.orderId, localMetharenDO.createTime.time,
                if (localMetharenDO.isAlarm) 1 else 0
            )
        }
    }

    fun observeHistory(limit: Int) = uavDatabase.payloadDao().observeHistory(localDataId, limit)

    suspend fun getMediaHistoryData(versionKey: String?, orderId: String, sourceVersion: String? = null): LocalMetharenDO? {
        if (versionKey == null) return null
        val dao = uavDatabase.payloadDao()
        val matches = dao.mediaHistoryCandidates(localDataId, versionKey, orderId)
        if (matches.isNotEmpty() || sourceVersion.isNullOrBlank()) return matches.singleOrNull()
        // A landing can rotate the wire version before the photo arrives. Only use an unambiguous match.
        return dao.sourceMediaCandidates(localDataId, sourceVersion, orderId).singleOrNull()
    }

    suspend fun getHistoryData(dataId:String?, versionKey: String?, orderId:String?):LocalMetharenDO? {
        return uavDatabase.payloadDao().selectHistoryData(localDataId, versionKey, orderId)
    }

    suspend fun updateHistoryData(historyData: LocalMetharenDO, fileList: List<String>, payloadIndex: String) {


        val id = historyData.historyInfoId ?: return
        uavDatabase.withTransaction {
            val dao = uavDatabase.payloadDao()
            dao.updateHistoryData(id, DateConverter().fromStringList(fileList), payloadIndex)
            dao.selectHistory(localDataId, historyData.versionKey)?.let { history ->
                dao.updateHistoryPictureNum(history.historyId!!, (history.pictureNum ?: 0) + 1)
            }
        }
    }

    suspend fun historyList(dataId:String?, pageNum:Int, pageSize:Int):List<LocalMetharenHistoryDO> {
        return uavDatabase.payloadDao().historyList(localDataId, pageSize, (pageNum-1)*pageSize)
    }

    suspend fun historyInfoList(dataId: String?, versionKey:String, isAlarm:Boolean?,pageNum: Int, pageSize: Int): List<LocalMetharenDO> {
        return uavDatabase.payloadDao().historyInfoList(localDataId, versionKey, isAlarm, pageSize, (pageNum-1)*pageSize)
    }

    fun parseToLocalMethaneV2(payloadDataCh4: Ch4PayloadJsonDTO, staticVersion: String? = null):LocalMetharenDO {
        val packetVersion = payloadDataCh4.baseList.getOrElse(0) { "0" }
        val localMetharenDO = LocalMetharenDO(
            dataId = localDataId,
            versionKey = staticVersion ?: packetVersion,
            packetVersionKey = if (staticVersion != null) packetVersion else null,
            alarmSampleIndex = payloadDataCh4.alarmSampleIndex,
            alarmPositionSource = payloadDataCh4.alarmPositionSource,
            orderId = payloadDataCh4.baseList.getOrElse(1, { "0" }).toInt(),
            createTime = Date(payloadDataCh4.recordTimestamp!!),
            dc = payloadDataCh4.dc,
            err = payloadDataCh4.err,
            ver = payloadDataCh4.ver,
            snr = payloadDataCh4.snr,
            temp = payloadDataCh4.temp?.toInt(),
            sourceBase = payloadDataCh4.baseList.joinToString(","),
            sourceCd = payloadDataCh4.cd.map { it.toFloat() },
            sourceCh4 = payloadDataCh4.ch4.map { it.toFloat() },
            sourceFile = payloadDataCh4.fileList,
            isAlarm = payloadDataCh4.isAlarm,
            sourceAttitude = payloadDataCh4.attitudeList.joinToString(","),
        )
        localMetharenDO.uavYaw = payloadDataCh4.attitudeList.getOrNull(0)?.toFloat()
        localMetharenDO.uavPitch = payloadDataCh4.attitudeList.getOrNull(1)?.toFloat()
        localMetharenDO.uavRoll = payloadDataCh4.attitudeList.getOrNull(2)?.toFloat()
        localMetharenDO.gimbalYaw2 = payloadDataCh4.attitudeList.getOrNull(3)?.toFloat()
        localMetharenDO.gimbalPitch = payloadDataCh4.attitudeList.getOrNull(4)?.toFloat()
        localMetharenDO.gimbalRoll = payloadDataCh4.attitudeList.getOrNull(5)?.toFloat()
        localMetharenDO.windSpeed = payloadDataCh4.windSpeed
        localMetharenDO.windDirection = payloadDataCh4.windDirection
        payloadDataCh4.sl?.let{
            localMetharenDO.sensitivityLevel = it
        }
        payloadDataCh4.sourceVersion?.let{
            localMetharenDO.sourceVersion = it
        }
        if (payloadDataCh4.alarmPositionSource != Ch4PayloadJsonDTO.UNAVAILABLE_POSITION) {
            localMetharenDO.lat = payloadDataCh4.baseList.getOrNull(3)?.toDouble()
            localMetharenDO.lon = payloadDataCh4.baseList.getOrNull(2)?.toDouble()
        }
        payloadDataCh4.baseList.getOrNull(4)?.let{
            localMetharenDO.alt = it.toDouble()
        }
        payloadDataCh4.baseList.getOrNull(8)?.let{
            localMetharenDO.gpsAlt = it.toDouble()
        }
        payloadDataCh4.baseList.getOrNull(5)?.let{
            localMetharenDO.yaw = it.toDouble()
        }
        payloadDataCh4.baseList.getOrNull(6)?.let{
            localMetharenDO.gimbalYaw = it.toDouble()
        }
        payloadDataCh4.baseList.getOrNull(11)?.let{
            localMetharenDO.pitch = it.toDouble()
        }
        payloadDataCh4.baseList.getOrNull(12)?.let{
            localMetharenDO.roll = it.toDouble()
        }
        payloadDataCh4.baseList.getOrNull(13)?.let{
            localMetharenDO.nedX = it.toDouble()
        }
        payloadDataCh4.baseList.getOrNull(14)?.let{
            localMetharenDO.nedY = it.toDouble()
        }
        payloadDataCh4.baseList.getOrNull(15)?.let{
            localMetharenDO.nedZ = it.toDouble()
        }
        // 增加接收是否摇摆状态 1是，0否
        localMetharenDO.swing = payloadDataCh4.sw ?: 0
        loadCh4FromDTOV2(localMetharenDO, payloadDataCh4)
        return localMetharenDO
    }

    fun loadCh4FromDTOV2(localMethaneDO:LocalMetharenDO,payloadDataCh4: Ch4PayloadJsonDTO) {
        var maxCh4:Float? = null
        var maxCh4Index:Int?=null
        payloadDataCh4.ch4.forEachIndexed { index, fl ->
            if (maxCh4 == null || maxCh4!! < fl) {
                maxCh4 = fl.toFloat()
                maxCh4Index = index
            }
        }

        var cdVal = payloadDataCh4.cd.getOrNull(maxCh4Index ?: 0);
        if (cdVal == null) {
            cdVal = 0
        }

        localMethaneDO.ch4 = maxCh4
        localMethaneDO.cd = cdVal.toFloat()
    }

    fun loadCh4FromDTOV2WithClean(localMethaneDO:LocalMetharenDO,payloadDataCh4: Ch4PayloadJsonDTO) {
        var maxCh4:Float? = null
        var maxCh4Index:Int?=null

        var cdVal:Int? = null
        if (!payloadDataCh4.cleanCh4.isNullOrEmpty() && !payloadDataCh4.cleanCd.isNullOrEmpty()) {
            payloadDataCh4.cleanCh4.forEachIndexed { index, fl ->
                if (maxCh4 == null || maxCh4!! < fl) {
                    maxCh4 = fl.toFloat()
                    maxCh4Index = index
                }
            }

            cdVal = payloadDataCh4.cleanCd.getOrNull(maxCh4Index ?: 0);
            if (cdVal == null) {
                cdVal = 0
            }
        } else {
            payloadDataCh4.ch4.forEachIndexed { index, fl ->
                if (maxCh4 == null || maxCh4!! < fl) {
                    maxCh4 = fl.toFloat()
                    maxCh4Index = index
                }
            }

            cdVal = payloadDataCh4.cd.getOrNull(maxCh4Index ?: 0);
            if (cdVal == null) {
                cdVal = 0
            }
        }


        localMethaneDO.ch4 = maxCh4
        localMethaneDO.cd = cdVal.toFloat()
    }

    /**
     * 数据库对象转换为DTO对象
     */
    fun transToDTO(localMethaneDO:LocalMetharenDO):Ch4PayloadJsonDTO {
        return Ch4PayloadJsonDTO(base=localMethaneDO.sourceBase!!,
            recordTimestamp = localMethaneDO.createTime.time,
            cd = localMethaneDO.sourceCd!!.map{it.toInt()}.toMutableList(),
            ch4 = localMethaneDO.sourceCh4!!.map{it.toDouble()}.toMutableList(),
            attitude = localMethaneDO.sourceAttitude?.takeIf { it.isNotBlank() }, sourceVersion = localMethaneDO.sourceVersion,
            fileList = localMethaneDO.sourceFile,
            dc = localMethaneDO.dc, err = localMethaneDO.err, snr = localMethaneDO.snr,
            temp = localMethaneDO.temp?.toDouble(), ver =localMethaneDO.ver, windSpeed = localMethaneDO.windSpeed,
            windDirection = localMethaneDO.windDirection).initialize().also {
                it.alarmSampleIndex = localMethaneDO.alarmSampleIndex
                it.alarmPositionSource = localMethaneDO.alarmPositionSource
                if (it.alarmPositionSource == Ch4PayloadJsonDTO.UNAVAILABLE_POSITION) {
                    it.mapLat = null
                    it.mapLon = null
                }
            }
    }

//    // 作废
//    fun parseToLocalMethane(payloadDataCh4: PayloadDataCh4DTO):LocalMetharenDO {
//        val localMetharenDO = LocalMetharenDO(dataId = localDataId,
//            versionKey = payloadDataCh4.version?:"",
//            orderId = payloadDataCh4.orderId?.toInt() ?: 0,
//            createTime = Date(),
//            dc = payloadDataCh4.dc,
//            err = payloadDataCh4.err,
//            ver = payloadDataCh4.ver,
//            snr = payloadDataCh4.snr,
//            temp = payloadDataCh4.temp,
//            sourceBase = payloadDataCh4.base,
//            sourceCd = payloadDataCh4.cd,
//            sourceCh4 = payloadDataCh4.ch4,
//            sourceFile = payloadDataCh4.file,
//            isAlarm = payloadDataCh4.isAlarm,
//            sourceAttitude = payloadDataCh4.attitude,
//            )
//        localMetharenDO.uavYaw = payloadDataCh4.uavYaw
//        localMetharenDO.uavPitch = payloadDataCh4.uavPitch
//        localMetharenDO.uavRoll = payloadDataCh4.uavRoll
//        localMetharenDO.gimbalYaw2 = payloadDataCh4.gimbalYaw2
//        localMetharenDO.gimbalPitch = payloadDataCh4.gimbalPitch
//        localMetharenDO.gimbalRoll = payloadDataCh4.gimbalRoll
//        payloadDataCh4.sourceVersion?.let{
//            localMetharenDO.sourceVersion = it
//        }
//        payloadDataCh4.lat?.let{
//            localMetharenDO.lat = it.toDouble()
//        }
//        payloadDataCh4.lon?.let{
//            localMetharenDO.lon = it.toDouble()
//        }
//        payloadDataCh4.alt?.let{
//            localMetharenDO.alt = it.toDouble()
//        }
//        payloadDataCh4.gpsAlt?.let{
//            localMetharenDO.gpsAlt = it.toDouble()
//        }
//        payloadDataCh4.yaw?.let{
//            localMetharenDO.yaw = it.toDouble()
//        }
//        payloadDataCh4.gimbalYaw?.let{
//            localMetharenDO.gimbalYaw = it.toDouble()
//        }
//        payloadDataCh4.pitch?.let{
//            localMetharenDO.pitch = it.toDouble()
//        }
//        payloadDataCh4.roll?.let{
//            localMetharenDO.roll = it.toDouble()
//        }
//        payloadDataCh4.nedX?.let{
//            localMetharenDO.nedX = it.toDouble()
//        }
//        payloadDataCh4.nedY?.let{
//            localMetharenDO.nedY = it.toDouble()
//        }
//        payloadDataCh4.nedZ?.let{
//            localMetharenDO.nedZ = it.toDouble()
//        }
//
//        loadCh4FromDTO(localMetharenDO, payloadDataCh4)
//        return localMetharenDO
//    }
//
//    // 作废
//    fun loadCh4FromDTO(localMethaneDO:LocalMetharenDO,payloadDataCh4: PayloadDataCh4DTO) {
//        var maxCh4:Float? = null
//        var maxCh4Index:Int?=null
//        payloadDataCh4.ch4.forEachIndexed { index, fl ->
//            if (maxCh4 == null || maxCh4!! < fl) {
//                maxCh4 = fl
//                maxCh4Index = index
//            }
//        }
//
//        var cdVal = payloadDataCh4.cd.getOrNull(maxCh4Index ?: 0);
//        if (cdVal == null) {
//            cdVal = payloadDataCh4.cd.first()
//        }
//
//        localMethaneDO.ch4 = maxCh4
//        localMethaneDO.cd = cdVal
//    }

    fun handlePictureSync(dataId:String?, versionKey: String?, orderId: String?, fileIndexList:String?,
                          fileNameList:String?, componentIndexType: ComponentIndexType) {
        if (versionKey == null || orderId == null) {
            return
        }
        serviceScope.launch {
            val sourceData = getHistoryData(localDataId, versionKey, orderId)
            if (sourceData == null) {
                return@launch
            }
            // 此处保存的可能是filename  可能是fileIndex, 后续使用需要判断字段类型：如果是int则是fileIndex, 否则就是文件名
            val fileList = mutableListOf<String>()
            if (!fileIndexList.isNullOrBlank()) {
              fileList.addAll(fileIndexList.split(","))
            } else if (!fileNameList.isNullOrBlank()) {
                fileList.addAll(fileNameList.split(","))
            }
            // 更新数据库
            updateHistoryData(sourceData, fileList, componentIndexType.name)
//            // 如果文件名不为空，则去媒体库查询媒体
//            if (fileNameList?.isNotEmpty() == true) {
//                val fileNameListAr = fileNameList.split(",")
//                MediaManager.getInstance().setMediaFileDataSource(MediaFileListDataSource.Builder().setIndexType(componentIndexType).build())
//                MediaManager.getInstance()
//                    .pullMediaFileListFromCamera(
//                        PullMediaFileListParam.Builder().filter(MediaFileFilter.ALL).build()!!,
//                        object : CompletionCallback {
//                            override fun onSuccess() {
//                                var fileIndexList: MutableList<String> = mutableListOf()
//                                MediaManager.getInstance().mediaFileListData.data.forEach { oneFile ->
//                                    if (fileNameListAr.contains(oneFile.fileName) &&
//                                        !fileIndexList.contains(oneFile.fileIndex.toString())
//                                    ) {
//                                        fileIndexList.add(oneFile.fileIndex.toString())
//                                    }
//                                }
//                                if (fileIndexList.isNotEmpty()) {
//                                    // 保存数据
//                                    GlobalScope.launch{
//                                        updateHistoryData(sourceData, fileIndexList, componentIndexType)
//                                    }
//                                }
//                            }
//
//                            override fun onFailure(p0: IDJIError) {
//                            }
//                        })
//            }
//            if (fileIndexList?.isNotBlank() == true) {
//                GlobalScope.launch {
//                    updateHistoryData(sourceData, fileIndexList.split(","),componentIndexType)
//                }
//            }
        }
    }
    // 更新历史记录的告警数量
    suspend fun updateHistoryAlarmNum(history: LocalMetharenHistoryDO) {
        uavDatabase.payloadDao().updateHistoryAlarm(history.historyId!!, history.alarmNum!!)
    }
    // 更新历史记录详情的告警状态
    suspend fun updateHistoryInfoAlarm(localMethaneDO: LocalMetharenDO) {
        uavDatabase.payloadDao().updateHistoryInfoAlarm(localMethaneDO.historyInfoId!!, localMethaneDO.isAlarm)
    }

    // 保存历史记录关联的飞行姿态数据
    suspend fun saveHistoryDataAttitude(supplementedMsg: SupplementedMsgDTO, payloadRecord:Ch4PayloadJsonDTO, dataId:String?, staticVersion: String? = null) {
        val methaneHistoryAttitudeDO = MethaneHistoryAttitudeDO(
            dataId = localDataId,
            versionKey = staticVersion ?: supplementedMsg.bv,
            orderId = supplementedMsg.bo,
            createTime = Date(),
            recordTime = supplementedMsg.t,
            sourceVersion = supplementedMsg.sv,
            attitudes = supplementedMsg.d
        )
        uavDatabase.methaneHistoryAttitudeDao().saveData(methaneHistoryAttitudeDO)
    }

    suspend fun attitudeList(version:String, pageNum:Int, pageSize:Int):List<MethaneHistoryAttitudeDO> {
        return uavDatabase.methaneHistoryAttitudeDao().attitudeList(localDataId, version, pageSize, (pageNum-1)*pageSize)

    }
}