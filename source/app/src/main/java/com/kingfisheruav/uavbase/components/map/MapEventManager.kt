package com.kingfisheruav.uavbase.components.map

import dji.v5.ux.mapkit.core.maps.DJIMap

/**
 * 地图事件管理器
 */
class MapEventManager {



    val markerListeners = mutableMapOf<String, DJIMap.OnMarkerClickListener>()
    val clickListeners = mutableMapOf<String, DJIMap.OnMapClickListener>()
    val dragListeners = mutableMapOf<String, DJIMap.OnMarkerDragListener>()



    fun addMarkerListener(listener: DJIMap.OnMarkerClickListener, listenerKey:String) = markerListeners.put(listenerKey, listener)
    fun addClickListener(listener: DJIMap.OnMapClickListener, listenerKey:String) = clickListeners.put(listenerKey, listener)
    fun addDragListener(listener: DJIMap.OnMarkerDragListener, listenerKey:String) = dragListeners.put(listenerKey, listener)

    fun removeMarkerListener(listenerKey:String) = markerListeners.remove(listenerKey)
    fun removeClickListener(listenerKey:String) = clickListeners.remove(listenerKey)

    fun removeDragListener(listenerKey:String) = dragListeners.remove(listenerKey)

    companion object {
        // 测量距离key
        val MEASURE_DISTANCE_KEY = "measureDistance"
    }
}