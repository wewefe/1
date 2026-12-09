package com.kingfisheruav.uavbase.apis

import com.kingfisheruav.uavbase.models.dto.HistoryRecordDTO
import com.kingfisheruav.uavbase.models.dto.HistoryRecordInfoDTO
import com.kingfisheruav.uavbase.models.request.Ch4HistoryDataRequest
import com.kingfisheruav.uavbase.models.request.Ch4HistoryRequest
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * 历史记录接口
 */
interface HistoryApi {
    /**
     * 历史记录列表，支持分页
     */
    @POST("/history/list")
    suspend fun historyList(@Body historyRequest: Ch4HistoryRequest): ApiCommonResponse<List<HistoryRecordDTO>?>


    /**
     * 历史记录详情列表，支持分页
     */
    @POST("/history/data/list")
    suspend fun historyDataList(@Body historyDataRequest: Ch4HistoryDataRequest): ApiCommonResponse<List<HistoryRecordInfoDTO>?>
}