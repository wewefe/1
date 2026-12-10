package com.kingfisheruav.uavbase.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.icu.text.DecimalFormat
import android.location.Location
import androidx.core.content.ContextCompat
import com.dji.wpmzsdk.common.utils.kml.data.MissionImportHeightMode
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.LocalMetharenHistoryDO
import com.kingfisheruav.uavbase.models.PayloadInfoVm
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.models.dto.GeoLngLatDTO
import com.kingfisheruav.uavbase.models.dto.MapTileDTO
import com.kingfisheruav.uavbase.models.dto.WaylineDTO
import com.kingfisheruav.uavbase.page.MAP_TEXT_SIZE_2
import com.kingfisheruav.uavbase.repository.FlightRepository
import com.kingfisheruav.uavbase.repository.PayloadRepository
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.reportNonFatal
import com.kingfisheruav.uavbase.utils.safeLaunch
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.GeoUtils
import com.kingfisheruav.uavbase.utils.MapUtils
import dji.sdk.wpmz.value.mission.WaylineLocationCoordinate2D
import dji.v5.common.utils.GpsUtils
import dji.v5.ux.core.util.ViewUtil
import dji.v5.ux.mapkit.core.camera.DJICameraUpdateFactory
import dji.v5.ux.mapkit.core.maps.DJIMap
import dji.v5.ux.mapkit.core.models.DJIBitmapDescriptorFactory
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.mapkit.core.models.DJILatLngBounds
import dji.v5.ux.mapkit.core.models.annotations.DJIHeatmapOptions
import dji.v5.ux.mapkit.core.models.annotations.DJIMarkerOptions
import dji.v5.ux.mapkit.core.models.annotations.DJIPolygonOptions
import dji.v5.ux.mapkit.core.models.annotations.DJIPolylineOptions
import dji.v5.ux.mapkit.core.models.annotations.DJITextOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.Locale

private val mapDrawMainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
private val mapDrawIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

@OptIn(DelicateCoroutinesApi::class)
fun drawWaylineToMap(waypointObj: WaylineDTO, djiMap: DJIMap, context: Context) {
//    val map = (djiMap as AMapDelegate).map as AMap
    mapDrawMainScope.safeLaunch("MapDrawHandler/drawWaylineToMap") {
        runBlocking {
            MapUtils.startDraw()
        }
        try {
            var prePoint: WaylineLocationCoordinate2D? = null
            var num = 1
            var waitAddMarker: MutableList<DJIMarkerOptions> = mutableListOf()
            waypointObj.kmzInfo?.waylineWaylinesParseInfo?.waylines?.forEach {
                it?.waypoints?.forEach { wp ->
                    if (prePoint != null) {
                        // 增加线的绘制
                        val results = FloatArray(1)
                        Location.distanceBetween(
                            prePoint!!.latitude,
                            prePoint!!.longitude,
                            wp.location.latitude,
                            wp.location.longitude,
                            results
                        )
                        val polyLineResult = djiMap.addPolyline(
                            DJIPolylineOptions().zIndex(5f).addAll(
                                mutableListOf(
                                    DJILatLng(prePoint!!.latitude, prePoint!!.longitude),
                                    DJILatLng(wp.location.latitude, wp.location.longitude)
                                )
                            ).width(10f).color(android.graphics.Color.parseColor("#ff11ea8d"))
                        )
//                        MapUtils.mapAddMarkerList.add(polyLineResult)
                        MapUtils.addWaylineMapAddMarkerList(polyLineResult)
//                        MapUtils.waylineMapAddMarkerList.add(polyLineResult)


                        // 计算中心点
                        val centerLat = (prePoint!!.latitude + wp.location.latitude) / 2
                        val centerLon = (prePoint!!.longitude + wp.location.longitude) / 2
                        // 绘制文字
                        val oneText = djiMap.addText(
                            DJITextOptions().text(
                                "D ${
                                    String.format(
                                        Locale.US,
                                        "%.1f",
                                        results.get(0)
                                    )
                                }m"
                            ).fontSize(16)
                                .position(DJILatLng(centerLat, centerLon))
                                .anchor(DJITextOptions.ANCHOR_TOP)
                                .offset(listOf(0.0, -2.1))
                                .fontColor(Color.parseColor("#ff000000"))
                                .backgroundColor(Color.parseColor("#eeffffff")).zIndex(4f)
                        )
//                    val oneText = map.addText(TextOptions().text("${String.format("%.1f",results.get(0))}m").fontSize(30)
//                        .position(AMapUtils.fromDJILatLng(DJILatLng(centerLat, centerLon)))
//                        .fontColor(Color.parseColor("#ff0b0b0b")).backgroundColor(Color.WHITE).zIndex(10f)
//                    )
//                       MapUtils.mapAddMarkerList.add(oneText)
                        MapUtils.addWaylineMapAddMarkerList(oneText)

//                        MapUtils.waylineMapAddMarkerList.add(oneText)

                    }
                    prePoint = wp.location

                    // 高度说明
                    // 获得高度值（相对高度直接使用，  如果是wgs84椭球高度，则需要将椭球高度转换为gps高度展示）
                    val heightShowData = if (waypointObj.waylineHighMode == MissionImportHeightMode.RELATIVE.name) {
                        wp.executeHeight
                    } else {
                        GpsUtils.egm96Altitude(wp.executeHeight, wp.location.latitude, wp.location.longitude)
                    }
//                    AppLog.i("mapDrawHandler", "oneHeightshow data ${heightShowData} ${wp.executeHeight} ${wp.location}")
                    val heightText = djiMap.addText(
                        DJITextOptions().text("H ${DecimalFormat("#.#").format(heightShowData)}m").fontSize(MAP_TEXT_SIZE_2)
                            .position(DJILatLng(wp.location.latitude, wp.location.longitude))
                            .anchor(DJITextOptions.ANCHOR_BOTTOM)
                            .offset(listOf(0.0, 2.2))
                            .fontColor(android.graphics.Color.parseColor("#ffffffff"))
                            .backgroundColor(android.graphics.Color.parseColor("#66000000")).zIndex(4f)
                    )
                    MapUtils.addWaylineMapAddMarkerList(heightText)

//                    MapUtils.waylineMapAddMarkerList.add(heightText)
                    // 增加点的绘制
                    if (num == 1) {
                        val icon = ViewUtil.getBitmapFromVectorDrawable(
                            ContextCompat.getDrawable(
                                context,
                                R.drawable.mission_edit_waypoint_start_selected
                            )!!
                        )
                        val newIcon = Bitmap.createScaledBitmap(icon, 60, 60, true)

                        waitAddMarker.add(
                            DJIMarkerOptions().position(
                                DJILatLng(
                                    wp.location.latitude,
                                    wp.location.longitude
                                )
                            )
                                .icon(DJIBitmapDescriptorFactory.fromBitmap(newIcon))
                                .anchor(0.5f, 0.5f).zIndex(6)
//                        MarkerOptions().position(AMapUtils.fromDJILatLng(DJILatLng(wp.location.latitude, wp.location.longitude)))
//                        .icon(AMapUtils.fromDJIBitmapDescriptor(DJIBitmapDescriptorFactory.fromBitmap(newIcon)))
//                            .anchor(0.5f, 0.5f)
                        )
//                    val oneMarker = djiMap.addMarker(DJIMarkerOptions().position(DJILatLng(wp.location.latitude, wp.location.longitude))
//                        .icon(DJIBitmapDescriptorFactory.fromBitmap(newIcon)))
//                    com.kingfisheruav.uavbase.utils.AMapUtils.waylineMapObjList.add(oneMarker)
                    } else {
                        val icon = ViewUtil.getBitmapFromVectorDrawable(
                            ContextCompat.getDrawable(
                                context,
                                R.drawable.mission_edit_waypoint_normal
                            )!!
                        )
                        val newIcon = Bitmap.createScaledBitmap(icon, 60, 60, true)

                        waitAddMarker.add(
                            DJIMarkerOptions().position(
                                DJILatLng(
                                    wp.location.latitude,
                                    wp.location.longitude
                                )
                            )
                                .icon(DJIBitmapDescriptorFactory.fromBitmap(newIcon))
                                .anchor(0.5f, 0.5f).zIndex(6)
//                        MarkerOptions().position(AMapUtils.fromDJILatLng(DJILatLng(wp.location.latitude, wp.location.longitude)))
//                            .icon(AMapUtils.fromDJIBitmapDescriptor(DJIBitmapDescriptorFactory.fromBitmap(newIcon))).anchor(0.5f, 0.5f)
                        )
//                    val oneMarker = djiMap.addMarker(DJIMarkerOptions().position(DJILatLng(wp.location.latitude, wp.location.longitude))
//                        .icon(DJIBitmapDescriptorFactory.fromBitmap(newIcon))
//                    )
//                    com.kingfisheruav.uavbase.utils.AMapUtils.waylineMapObjList.add(oneMarker)

                        val oneText = djiMap.addText(
                            DJITextOptions().text("${num}").fontSize(30)
                                .position(DJILatLng(wp.location.latitude, wp.location.longitude))
                                .fontColor(Color.parseColor("#ff17a2ef"))
                                .backgroundColor(Color.TRANSPARENT).zIndex(10f)
                        )
//                    val oneText = map.addText(TextOptions().text("${num}").fontSize(30)
//                        .position(AMapUtils.fromDJILatLng(DJILatLng(wp.location.latitude, wp.location.longitude)))
//                        .fontColor(Color.parseColor("#ff17a2ef")).backgroundColor(Color.TRANSPARENT).zIndex(10f)
//                    )
                        MapUtils.addWaylineMapAddMarkerList(oneText)
//                        MapUtils.waylineMapAddMarkerList.add(oneText)
                    }
                    num++
                }
            }
            if (waitAddMarker.size > 0) {
                val markerResult = djiMap.addMarkers(waitAddMarker as ArrayList<DJIMarkerOptions>)
//            val markerResult = map.addMarkers(waitAddMarker as ArrayList<MarkerOptions>, true)
                MapUtils.addAllWaylineMapAddMarkerList(markerResult)
//                MapUtils.waylineMapAddMarkerList.addAll(markerResult)
            }
        } finally {
            MapUtils.endDraw()
        }
    }
}

@OptIn(DelicateCoroutinesApi::class)
fun clearWaylineMap() {
    mapDrawIoScope.safeLaunch("MapDrawHandler/clearWaylineMap") {
        runBlocking {
            MapUtils.startDraw()
        }
        try {
            MapUtils.clearMapWaylineAddMarker()
        } finally {
            MapUtils.endDraw()
        }

    }

}

/**
 * 绘制历史数据地图标记
 */
fun drawHistoryToMap(
    currentHistory: LocalMetharenHistoryDO?, currentHistoryList: List<LocalMetharenDO>,
    context: Context, flightRepository: FlightRepository?=null, payloadRepository: PayloadRepository? = null,
    forceDrawTile: Boolean? = null
) {
    // 清除记录的告警数据
    flightRepository?.removeFlightInfo("Alarms")
    flightRepository?.removeFlightInfo("AlarmArea")
//    payloadInfoVm?.removeFlightInfo("Alarms")
//    payloadInfoVm?.removeFlightInfo("AlarmArea")
    // 获得甲烷扫描范围
    val methaneScanRange = payloadRepository?.methaneScanRange?.value ?: GeoUtils.GEO_SCOPE
    mapDrawIoScope.safeLaunch("MapDrawHandler/drawHistoryToMap") {
        runBlocking {
            MapUtils.startDraw()
        }
        try {
            // 获得是否显示真实位置，如果显示真实位置，则告警图块的数据、热力图使用真实位置字段
            val useRealPosition = payloadRepository?.methaneUseRealPosition?.value == true
            // 绘制航线
            val lineData = mutableListOf<DJILatLng>()
            var waitDrawTiles: MutableMap<String, MapTileDTO> = mutableMapOf()
            if (flightRepository != null) {
                waitDrawTiles = MapUtils.drawTilesMap
            }
            // 起始点
            var startPosition: MapTileDTO? = null
            var alarmNum = 0;
            var alarmArea = 0;
            val iterator = currentHistoryList.toList().iterator()
            while(iterator.hasNext()) {
                val it = iterator.next()

                var oneLat = if(useRealPosition) it.realLat else it.lat
                var oneLon = if(useRealPosition) it.realLon else it.lon

                if (oneLat == null || oneLon == null || (oneLat == 0.0 && oneLon == 0.0)) {
                    if (it.isAlarm == true && it.alarmPositionSource == Ch4PayloadJsonDTO.UNAVAILABLE_POSITION) alarmNum++
                    continue
                }
                lineData.add(DJILatLng(it.lat!!, it.lon!!))
//                if (!it.isAlarm) {
//                    return@forEach
//                }


                // 计算绘制告警图块的数据
                if (startPosition == null) {
                    startPosition = MapTileDTO(
                        String.format(Locale.US, "%.6f", oneLat.toDouble()).toDouble(),
                        String.format(Locale.US, "%.6f", oneLon.toDouble()).toDouble(),
                        it.ch4 ?: 0f,
                        it.cd ?: 0f,
                        it.sourceCh4?.toMutableList() ?: mutableListOf(),
                        it.sourceCd?.toMutableList() ?: mutableListOf()
                    )
                    MapUtils.startDrawPosition = startPosition

                    waitDrawTiles.put(
                        "${startPosition!!.lat},${startPosition!!.lng}",
                        startPosition!!
                    )
                    if (it.isAlarm == true) {
                        alarmNum++
                        alarmArea++
                    }
                } else {
                    if (it.isAlarm == true) {
                        alarmNum++
                    }

                    val newCenterPosition = GeoUtils.computeCenterGeo(
                        GeoLngLatDTO(startPosition!!.lng, startPosition!!.lat),
                        GeoLngLatDTO(oneLon, oneLat),
                        methaneScanRange
                    )
                    val waitDrawTile = MapTileDTO(
                        newCenterPosition.lat,
                        newCenterPosition.lng,
                        it.ch4 ?: 0f,
                        it.cd ?: 0f,
                        it.sourceCh4?.toMutableList() ?: mutableListOf(),
                        it.sourceCd?.toMutableList() ?: mutableListOf()
                    )
                    val uniqKey = "${waitDrawTile.lat},${waitDrawTile.lng}"
                    var sourceData = waitDrawTiles.get(uniqKey)
//                    AppLog.i("MapDrawHandler", "waitDrawTiles size ${waitDrawTiles.size} $waitDrawTiles $newCenterPosition")
                    if (sourceData == null) {
                        sourceData = waitDrawTile
                        waitDrawTiles.put(uniqKey, waitDrawTile)
                        if (waitDrawTile.ch4 > 0 ) {
                            alarmArea++
                        }
                    } else {
                        // 更新数据并绘制图块
                        if (sourceData.ch4 < waitDrawTile.ch4) {
                            sourceData.ch4 = waitDrawTile.ch4
                            sourceData.li = waitDrawTile.li
                        }
                        sourceData.ch4List.addAll(waitDrawTile.ch4List)
                        sourceData.liList.addAll(waitDrawTile.liList)
                    }
                }
            }
//            alarmArea = waitDrawTiles.size
            flightRepository?.setFlightInfo("Alarms", alarmNum.toString())
            flightRepository?.setFlightInfo("AlarmArea", alarmArea.toString())
            MapUtils?.drawTilesMap = waitDrawTiles
            withContext(Dispatchers.Main) {
                MapUtils.clearMapAddMarker()
            }
            // 判断数据开始绘制
            val positionBounds: MutableList<DJILatLng> = mutableListOf()
            positionBounds.addAll(lineData)
            // 绘制航线
            if (MapUtils.mapConf.getOrDefault(ConstantUtil.MAP_CONF_SHOW_FLIGHT_LINE, false)) {
                withContext(Dispatchers.Main) {
                    MapUtils.getDjiMap()?.let {
                        val polyLineResult = it.addPolyline(
                            DJIPolylineOptions().addAll(
                                lineData
                            ).width(8f).color(android.graphics.Color.parseColor("#ff38e692"))

                            // old #ff00d690
                        )
                        MapUtils.addMapAddMarkerList(polyLineResult)
//                        MapUtils.mapAddMarkerList.add(polyLineResult)
                    }
                }


            }

            // 绘制数据图块
            if (forceDrawTile == true || MapUtils.mapConf.getOrDefault(
                    ConstantUtil.MAP_CONF_SHOW_DATA_BLOCK,
                    false
                )
            ) {
                waitDrawTiles.toMap().forEach { entryData ->
                    val drawTile = entryData.value
                    if (forceDrawTile == true && drawTile.ch4 <= 0f) {
                        return@forEach
                    }
                    drawAlarmTile(drawTile, false)
                    drawTile.marker?.let { marker ->
                        positionBounds.addAll(marker.points)
                    }
                }
            }
            // 绘制热力图
            if (forceDrawTile != true && MapUtils.mapConf.getOrDefault(
                    ConstantUtil.MAP_CONF_SHOW_HEATMAP,
                    false
                )
            ) {
                drawHeatMap(currentHistory, currentHistoryList, context, useRealPosition, false)
            }
            withContext(Dispatchers.Main) {
                MapUtils.getDjiMap()?.moveCamera(
                    DJICameraUpdateFactory.newLatLngBounds(
                        DJILatLngBounds.fromLatLngs(positionBounds), 0, 200
                    )
                )
            }
        } finally {
            MapUtils.endDraw()
        }
    }


}

fun drawAlarmTile(drawTile: MapTileDTO, lock: Boolean = true, payloadInfoVm: PayloadInfoVm? = null) {
    if (lock) {
        runBlocking {
            MapUtils.startDraw()
        }
    }
    mapDrawIoScope.safeLaunch("MapDrawHandler/drawAlarmTile") {
        try {
            val uniqKey = "${drawTile.lat},${drawTile.lng}"
            if (MapUtils.getDjiMap() == null) {
                return@safeLaunch
            }
            // 定义图块颜色：如果甲烷=0则是绿色，如果>0,则是红色
            var fillColor = if(drawTile.ch4 > 0) Color.parseColor("#99d42828") else  Color.parseColor("#6647fd53")
            val djiMap = MapUtils.getDjiMap()
            // 绘制多边形

            if (drawTile.markerCenter == null) {
                drawTile.markerCenter = uniqKey
                val halfLength = (MapUtils.getDataBlockWidth() - MapUtils.getDataBlockWidth()*0.0067)*0.5
                val latlngs = mutableListOf<DJILatLng>()
                val source = GeoLngLatDTO(lat = drawTile.lat, lng = drawTile.lng)
                val leftTop = GeoUtils.offsetGeo(source, -halfLength, -halfLength)
                latlngs.add(DJILatLng(leftTop.lat, leftTop.lng))
                val rightTop = GeoUtils.offsetGeo(source, -halfLength, halfLength)
                latlngs.add(DJILatLng(rightTop.lat, rightTop.lng))
                val rightBottom = GeoUtils.offsetGeo(source, halfLength, halfLength)
                latlngs.add(DJILatLng(rightBottom.lat, rightBottom.lng))
                val leftBottom = GeoUtils.offsetGeo(source, halfLength, -halfLength)
                latlngs.add(DJILatLng(leftBottom.lat, leftBottom.lng))
    //            val halfLength = 14.8
                withContext(Dispatchers.Main) {
                    drawTile.polygonList = latlngs
                    drawTile.marker =
                        djiMap?.addPolygon(
                            DJIPolygonOptions().addAll(latlngs).fillColor(fillColor)
                                .strokeColor(Color.parseColor("#aaffffff")).strokeWidth(1f)
                        )
                }
                MapUtils.addMapAddMarkerList(drawTile.marker!!)
//                MapUtils.mapAddMarkerList.add(drawTile.marker!!)
            } else {
                if (fillColor != drawTile.marker?.fillColor) {
                    // 如果不为空则直接移除图层，然后再添加
                    val oldPoints = drawTile.polygonList?.toList()
                    if (!oldPoints.isNullOrEmpty()) {
                        withContext(Dispatchers.Main) {
                            drawTile.marker?.let {
                                MapUtils.removeMapAddMarkerList(it)
//                                MapUtils.mapAddMarkerList.remove(it)
                                it.remove()
                            }
                            drawTile.marker =
                                djiMap?.addPolygon(
                                    DJIPolygonOptions().addAll(oldPoints).fillColor(fillColor)
                                        .strokeColor(Color.parseColor("#aaffffff")).strokeWidth(1f)
                                )
                            MapUtils.addMapAddMarkerList(drawTile.marker!!)
//                            MapUtils.mapAddMarkerList.add(drawTile.marker!!)
                        }
                    }

                }

            }
            withContext(Dispatchers.Main) {
                // 绘制文字
                // 更新文字
                drawTile.text?.remove()
                // 绘制新文字
                drawTile.text = djiMap?.addText(
                    DJITextOptions().text(String.format(Locale.US, "%.0f", drawTile.ch4))
                        .fontSize(30)
                        .position(DJILatLng(drawTile.lat, drawTile.lng))
                        .fontColor(Color.parseColor("#ff0b0b0b")).zIndex(10f)
                )
            }
            MapUtils.addMapAddMarkerList(drawTile.text!!)
//            MapUtils.mapAddMarkerList.add(drawTile.text!!)
        } catch (e: Exception) {
            reportNonFatal("MapDrawHandler/drawAlarmTile", e)
        } finally {
            if (lock) {
                MapUtils.endDraw()
            }
        }
    }
}

/**
 * 测试绘制热力图
 */
fun drawHeatMap(
    currentHistory: LocalMetharenHistoryDO?,
    currentHistoryList: List<LocalMetharenDO>,
    context: Context,
    useRealPosition:Boolean = false,
    lock: Boolean = true
) {
    if (lock) {
        runBlocking {
            MapUtils.startDraw()
        }
    }
    mapDrawIoScope.safeLaunch("MapDrawHandler/drawHeatMap") {
        try {


        val lineData = mutableListOf<DJILatLng>()
        val lineDataV = mutableListOf<Double>()
        currentHistoryList.forEach {
            var oneLat = if(useRealPosition) it.realLat else it.lat
            var oneLon = if(useRealPosition) it.realLon else it.lon
            if (oneLat == null || oneLon == null || (oneLat == 0.0 && oneLon == 0.0) || it.ch4 == 0.0f) {
                return@forEach
            }
            lineData.add(DJILatLng(oneLat, oneLon))
            var heatmapDataone = it.ch4!!.toDouble() / ConstantUtil.CH4_ALARM_BASE_LINE
            if (heatmapDataone > 1) {
                heatmapDataone = 1.0
            }
            lineDataV.add(heatmapDataone)
        }


            // 定义colorArray
            var colorIntArrayList = mutableListOf<Int>()

            var colorIndexArrayList = mutableListOf<Float>()
            MapUtils.heatmapColorConfig.forEach {
                colorIntArrayList.add(it.color.toLong(16).toInt())

                colorIndexArrayList.add(it.data.toFloat()/25000)
            }

            colorIntArrayList.add(0, Color.TRANSPARENT)

            colorIndexArrayList.add(0, 0f)
            colorIndexArrayList.set(1, colorIndexArrayList.get(1)+0.00004f)


            withContext(Dispatchers.Main) {
                MapUtils.getDjiMap()?.addHeatTile(
                    DJIHeatmapOptions(
                        lineData, lineDataV, colorIntArrayList.toIntArray(),
                        colorIndexArrayList.toFloatArray()
                    )
                )?.let {
                    MapUtils.addMapAddMarkerList(it)
//                    MapUtils.mapAddMarkerList.add(it)
                    MapUtils.heatmapLayer = it
                }
            }

        } finally {
            if (lock) {
                MapUtils.endDraw()
            }
        }
    }

//    MapUtils.getDjiMap().addHeatTile(
//        lineData.toList(), "test"
//    )
}

// 绘制热力图（单点），如果存在则追加; 热力图无法更新使用删除并添加的方式
//fun drawHeatMapAdd(
//    mapDataList: MutableList<LocalMetharenDO>,
//    djiLatLng: DJILatLng,
//    ch4Value: Double,
//    lock: Boolean = true
//) {
//    if (lock) {
//        runBlocking {
//            MapUtils.startDraw()
//        }
//    }
//
//    try {
//        if (djiLatLng.latitude == 0.0 && djiLatLng.longitude == 0.0) {
//            return
//        }
//        if (MapUtils.heatmapLayer != null) {
//            // 更新热力图() (频率不能超过10次)
//            if (MapUtils.checkCanRefreshMap()) {
//                refreshHeatmap(mapDataList, djiLatLng, ch4Value)
//            }
//        } else {
//            // 创建热力图
//            val lineData = mutableListOf<DJILatLng>(djiLatLng)
//            var heatmapDataone = ch4Value / ConstantUtil.CH4_ALARM_BASE_LINE
//            if (heatmapDataone > 1) {
//                heatmapDataone = 1.0
//            }
//            val lineDataV = mutableListOf<Double>(heatmapDataone)
//            MapUtils.getDjiMap()?.addHeatTile(
//                DJIHeatmapOptions(
//                    lineData, lineDataV, intArrayOf(
//                        ConstantUtil.CH4_START_ALARM_DEFAULT_COLOR,
//                        ConstantUtil.CH4_SLIGHT_ALARM_DEFAULT_COLOR,
//                        ConstantUtil.CH4_MILD_ALARM_DEFAULT_COLOR,
//                        ConstantUtil.CH4_LEVEL1_ALARM_DEFAULT_COLOR,
//                        ConstantUtil.CH4_LEVEL2_ALARM_DEFAULT_COLOR
//                    ),
//                    floatArrayOf(
//                        0f,
//                        ConstantUtil.CH4_MINIMUM_ALARM_DEFAULT_THRESHOLD / ConstantUtil.CH4_ALARM_BASE_LINE,
//                        ConstantUtil.CH4_MILD_ALARM_DEFAULT_THRESHOLD / ConstantUtil.CH4_ALARM_BASE_LINE,
//                        ConstantUtil.CH4_LEVEL1_ALARM_DEFAULT_THRESHOLD / ConstantUtil.CH4_ALARM_BASE_LINE,
//                        ConstantUtil.CH4_LEVEL2_ALARM_DEFAULT_THRESHOLD / ConstantUtil.CH4_ALARM_BASE_LINE
//                    )
//                )
//            )?.let {
//                MapUtils.mapAddMarkerList.add(it)
//                MapUtils.heatmapLayer = it
//            }
//        }
//    } finally {
//        if (lock) {
//            MapUtils.endDraw()
//        }
//    }
//}

//private fun refreshHeatmap(
//    mapDataList: MutableList<LocalMetharenDO>,
//    djiLatLng: DJILatLng,
//    data: Double
//) {
//    if (MapUtils.getDjiMap() == null) {
//        return
//    }
//
//    val heatMapLayer = MapUtils.heatmapLayer
//    if (heatMapLayer == null) {
//        return
//    }
//
//    val sourcePoints = mutableListOf<DJILatLng>()
//    val sourceDatas = mutableListOf<Double>()
//    mapDataList.forEach {
//        if (it.lat == null || it.lon == null || (it.lat == 0.0 && it.lon == 0.0) || it.ch4 == 0.0f) {
//            return@forEach
//        }
//        sourcePoints.add(DJILatLng(it.lat!!, it.lon!!))
//        var heatmapDataone = it.ch4!!.toDouble() / ConstantUtil.CH4_ALARM_BASE_LINE
//        if (heatmapDataone > 1) {
//            heatmapDataone = 1.0
//        }
//        sourceDatas.add(heatmapDataone)
//    }
//    sourcePoints.add(djiLatLng)
//    sourceDatas.add(data / ConstantUtil.CH4_ALARM_BASE_LINE)
//    val weightedLatLngs: MutableList<WeightedLatLng> = ArrayList()
//    sourcePoints.forEachIndexed { index, djiLatLng ->
//        val data = sourceDatas.get(index)
//        if (data == 0.0) {
//            return@forEachIndexed
//        }
//        weightedLatLngs.add(WeightedLatLng(AMapUtils.fromDJILatLng(djiLatLng), data))
//    }
//
//    // 删除原来的图层
//    heatMapLayer.remove()
//    MapUtils.mapAddMarkerList.remove(heatMapLayer)
//    MapUtils.heatmapLayer = null
//
//    val heatmapOptions = DJIHeatmapOptions(
//        sourcePoints, sourceDatas,
//        intArrayOf(
//            ConstantUtil.CH4_START_ALARM_DEFAULT_COLOR, ConstantUtil.CH4_SLIGHT_ALARM_DEFAULT_COLOR,
//            ConstantUtil.CH4_MILD_ALARM_DEFAULT_COLOR,
//            ConstantUtil.CH4_LEVEL1_ALARM_DEFAULT_COLOR,
//            ConstantUtil.CH4_LEVEL2_ALARM_DEFAULT_COLOR
//        ),
//        floatArrayOf(
//            0f,
//            ConstantUtil.CH4_MINIMUM_ALARM_DEFAULT_THRESHOLD / ConstantUtil.CH4_ALARM_BASE_LINE,
//            ConstantUtil.CH4_MILD_ALARM_DEFAULT_THRESHOLD / ConstantUtil.CH4_ALARM_BASE_LINE,
//            ConstantUtil.CH4_LEVEL1_ALARM_DEFAULT_THRESHOLD / ConstantUtil.CH4_ALARM_BASE_LINE,
//            ConstantUtil.CH4_LEVEL2_ALARM_DEFAULT_THRESHOLD / ConstantUtil.CH4_ALARM_BASE_LINE
//        )
//    )
//    val newHeatMap = MapUtils.getDjiMap()!!.addHeatTile(heatmapOptions)
//
//    MapUtils.heatmapLayer = newHeatMap
//    MapUtils.mapAddMarkerList.add(newHeatMap)
//}
