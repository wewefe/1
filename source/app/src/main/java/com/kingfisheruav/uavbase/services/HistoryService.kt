package com.kingfisheruav.uavbase.services

import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.models.dto.HistoryRecordDTO
import com.kingfisheruav.uavbase.models.dto.HistoryRecordInfoDTO
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.utils.RequestFactory
import com.kingfisheruav.uavbase.utils.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * 历史数据处理service
 */
class HistoryService @Inject constructor(private val uavDatabase: UavDatabase) {


    /**
     * 加载更多数据
     */
    suspend fun loadHistoryList(pageNum:Int, pageSize:Int): ApiCommonResponse<List<HistoryRecordDTO>?> {
        // 组合请求数据
        val historyRequest = RequestFactory.ch4HistoryRequest(pageNum, pageSize)
        if (historyRequest == null) {
            return ApiCommonResponse(false, null, errorMsg = "请求数据为空")
        }
        // 请求后端
        var historyRes =  withContext(Dispatchers.IO) {
            try {
                RetrofitClient.getHistoryApi().historyList(historyRequest)
            } catch (e: Exception) {
                // 处理异常情况
                ApiCommonResponse(false, null, errorMsg = if (e.message == null) "发生异常" else e.message!!)
            }
        }
        if (historyRes.isSuccess) {
            return ApiCommonResponse(true, historyRes.data, message = if (historyRes.message == null) "" else historyRes.message)
        } else {
            return ApiCommonResponse(false, null, errorMsg = historyRes.errorMsg)
        }
    }

    /**
     * 加载详情的详细历史数据
     */
    suspend fun loadHistoryDataList(version:String, pageNum: Int, pageSize: Int) : ApiCommonResponse<List<HistoryRecordInfoDTO>?>{
        // 组合请求数据
        val requestObj = RequestFactory.ch4HistoryDataRequest(version, pageNum, pageSize)
        if (requestObj == null) {
            return ApiCommonResponse(false, null, errorMsg = "请求数据为空")
        }
        // 请求后端
        var res =  withContext(Dispatchers.IO) {
            try {
                RetrofitClient.getHistoryApi().historyDataList(requestObj)
            } catch (e: Exception) {
                // 处理异常情况
                ApiCommonResponse(false, null, errorMsg = if (e.message == null) "发生异常" else e.message!!)
            }
        }
        if (res.isSuccess) {
            return ApiCommonResponse(true, res.data, message = if (res.message == null) "" else res.message)
        } else {
            return ApiCommonResponse(false, null, errorMsg = res.errorMsg)
        }
    }
}