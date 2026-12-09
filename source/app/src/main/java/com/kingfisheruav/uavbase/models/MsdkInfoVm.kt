package com.kingfisheruav.uavbase.models

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

class MsdkInfoVm:ViewModel(){

    private val _sdkVersion = MutableLiveData<String>("")
    // 产品类型
//    private val _productType = MutableLiveData<ProductType>(ProductType.UNKNOWN)

    val sdkVersion : LiveData<String>
        get() = _sdkVersion
//    val productType : LiveData<ProductType>
//        get() = _productType

    fun setSdkVersion(sdkVersion:String) {
        _sdkVersion.value = sdkVersion;
    }

//    fun setProductType(productType:ProductType) {
//        _productType.value = productType;
//    }


}