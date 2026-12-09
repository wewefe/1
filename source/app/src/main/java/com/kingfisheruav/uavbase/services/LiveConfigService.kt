package com.kingfisheruav.uavbase.services

import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.db.entity.LiveConfigDO
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import javax.inject.Inject

class LiveConfigService  @Inject constructor(private val uavDatabase: UavDatabase)  {

    /**
     * 保存直播参数
     */
    suspend fun saveConfig(liveConfigDO: LiveConfigDO) {
        // 先清空，再保存
        uavDatabase.liveConfigDao().deleteLiveConfig()

        uavDatabase.liveConfigDao().saveLiveConfig(liveConfigDO);
    }

    /**
     * 查询用户直播参数
     * @param dataId 用户数据标识
     */
    suspend fun getConfig(dataId:String):ApiCommonResponse<LiveConfigDO> {
        val liveConfigDO = uavDatabase.liveConfigDao().selectLiveConfig(dataId);

        if (liveConfigDO == null) {
            return ApiCommonResponse(false)
        } else {
            return ApiCommonResponse(true, liveConfigDO)
        }
    }
}