package com.kingfisheruav.uavbase.models.request

interface BaseLoggedRequest : BaseRequest{
    val userToken: String
}