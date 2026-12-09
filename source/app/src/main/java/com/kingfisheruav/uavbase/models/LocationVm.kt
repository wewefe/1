package com.kingfisheruav.uavbase.models

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingfisheruav.uavbase.services.LiveConfigService
import dagger.hilt.android.lifecycle.HiltViewModel
import dji.v5.ux.mapkit.core.models.DJICameraPosition
import dji.v5.ux.mapkit.core.models.DJILatLng
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 位置信息
 */
@HiltViewModel
class LocationVm  @Inject constructor(private val liveConfigService: LiveConfigService) : ViewModel(){

    /**
     * 遥控器当前位置信息
     *
     */
    private val _rcLocation = MutableLiveData<DJILatLng?>()
    val rcLocation : LiveData<DJILatLng?>
        get() = _rcLocation
    fun setRcLocation(data: DJILatLng?) {
        _rcLocation.value = data
    }

    /**
     * 遥控器最后的位置信息
     *
     */
    private val _rcLastLocation = MutableLiveData<DJILatLng?>()
    val rcLastLocation : LiveData<DJILatLng?>
        get() = _rcLastLocation
    fun setRcLastLocation(data: DJILatLng?) {
        _rcLastLocation.value = data
    }

    /**
     * 飞行器最后的位置信息
     *
     */
    private val _aircraftLastLocation = MutableLiveData<DJILatLng?>()
    val aircraftLastLocation : LiveData<DJILatLng?>
        get() = _aircraftLastLocation
    fun setAircraftLastLocation(data: DJILatLng?) {
        _aircraftLastLocation.value = data
    }

    /**
     * 当前地图的中心位置信息
     *
     */
    private val _mapCenterPosition = MutableLiveData<DJICameraPosition?>()
    val mapCenterPosition : LiveData<DJICameraPosition?>
        get() = _mapCenterPosition
    fun setMapCenterPosition(data: DJICameraPosition?) {
        viewModelScope.launch {
            _mapCenterPosition.value = data
        }
    }
}