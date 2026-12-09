package com.kingfisheruav.uavbase.models.request

import com.kingfisheruav.uavbase.utils.ConstantUtil

data class Ch4HistoryRequest private constructor(
    // 数据分页：页码
    val pageNum: Int = 1,
    // 数据分页：单页数量
    val pageSize: Int = ConstantUtil.DEFAUT_PAGE_SIZE,
    // 排序字段
    val orderKey:String = "createTime",
    // 排序顺序：1正序，2倒序
    val orderValue:Int = 2,
    override val deviceId: String,
    override var requestToken: String,
    override val userToken: String,
) : BaseLoggedRequest {
    init {
        require(userToken.isNotBlank()){ "用户未登录"}
    }
    companion object{
        fun create(pageNum: Int, deviceId: String, requestToken: String, userToken: String):Ch4HistoryRequest {
            return Ch4HistoryRequest(pageNum, deviceId = deviceId,
                requestToken = requestToken, userToken = userToken)
        }

        fun create(pageNum: Int, pageSize:Int, deviceId: String, requestToken: String, userToken: String):Ch4HistoryRequest {
            return Ch4HistoryRequest(pageNum, pageSize = pageSize,
                deviceId = deviceId, requestToken = requestToken, userToken = userToken)
        }
    }
}

data class Ch4HistoryDataRequest private constructor(
    // 历史版本id
    val version:String,
    // 数据分页：页码
    val pageNum: Int = 1,
    // 数据分页：单页数量
    val pageSize: Int = ConstantUtil.DEFAUT_PAGE_SIZE,
    // 排序字段
    val orderKey:String = "createTime",
    // 排序顺序：1正序，2倒序
    val orderValue:Int = 2,
    override val deviceId: String,
    override var requestToken: String,
    override val userToken: String,
) : BaseLoggedRequest {
    init {
        require(userToken.isNotBlank()){ "用户未登录"}
    }
    companion object {
        fun create(version:String, pageNum: Int,deviceId: String, requestToken: String, userToken: String):Ch4HistoryDataRequest {
            return Ch4HistoryDataRequest(version,pageNum,
                deviceId = deviceId, requestToken = requestToken, userToken = userToken)
        }
        fun create(version:String, pageNum: Int, pageSize:Int, deviceId: String, requestToken: String, userToken: String):Ch4HistoryDataRequest {
            return Ch4HistoryDataRequest(version,pageNum, pageSize = pageSize,
                deviceId = deviceId, requestToken = requestToken, userToken = userToken)
        }
//        fun createInstance(username: String,password: String, deviceId: String): UserLogin {
//            // 在这里可以控制实例化过程
//            val keyMap: MutableMap<String, Any> = mutableMapOf();
//            keyMap["username"] = username
//            keyMap["password"] = password
//            keyMap["deviceId"] = deviceId
//            val requestToken = Md5Utils.generateMd5Token(keyMap);
//            return Ch4HistoryRequest(username, password, deviceId, requestToken)
//        }
    }
}