package com.kingfisheruav.uavbase.models.response

data class ApiCommonResponse<T>(
    val isSuccess: Boolean,
    val data: T? = null,
    val errorMsg: String = "",
    val message:String = "",
    val code:String = "0",
    val errorCode:String = "0",
)