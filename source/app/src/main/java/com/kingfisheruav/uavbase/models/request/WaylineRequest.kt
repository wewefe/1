package com.kingfisheruav.uavbase.models.request

import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.Md5Utils


data class WaylineListRequest private constructor(
    // 数据分页：页码
    var pageNum: Int = 1,
    // 数据分页：单页数量
    var pageSize: Int = ConstantUtil.DEFAUT_PAGE_SIZE,
    // 排序字段
    var orderKey:String = "updateTime",
    // 排序顺序：1正序，2倒序
    var orderValue:Int = 2,
    // 查询航线类型
    var waylineLibType:String = "cloud",
    // 航线id
    var waylineId:String? = null,
    override val deviceId: String,
    override var requestToken: String,
    override val userToken: String,
) : BaseLoggedRequest {
    init {
//        require(userToken.isNotBlank()){ "用户未登录"}
    }
    companion object{
        fun init(deviceId: String, requestToken: String, userToken: String):WaylineListRequest{
            return WaylineListRequest(deviceId = deviceId,
                requestToken = requestToken, userToken = userToken)
        }
    }
    fun build():WaylineListRequest {
        Md5Utils.generateRequestToken(this)
        return this
    }
}