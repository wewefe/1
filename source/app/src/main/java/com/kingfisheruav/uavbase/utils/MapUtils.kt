package com.kingfisheruav.uavbase.utils

import android.annotation.SuppressLint
import android.content.Context
import androidx.core.content.ContextCompat
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.dto.HeatMapColorConfigPairDTO
import com.kingfisheruav.uavbase.models.dto.MapTileDTO
import dji.v5.ux.core.util.ViewUtil
import dji.v5.ux.map.MapWidget
import dji.v5.ux.mapkit.core.camera.DJICameraUpdateFactory
import dji.v5.ux.mapkit.core.maps.DJIMap
import dji.v5.ux.mapkit.core.models.DJIBitmapDescriptorFactory
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.mapkit.core.models.DJILatLngBounds
import dji.v5.ux.mapkit.core.models.annotations.DJIHeatmap
import dji.v5.ux.mapkit.core.models.annotations.DJIMarker
import dji.v5.ux.mapkit.core.models.annotations.DJIMarkerOptions
import dji.v5.ux.mapkit.core.models.annotations.DJIPolygon
import dji.v5.ux.mapkit.core.models.annotations.DJIPolyline
import dji.v5.ux.mapkit.core.models.annotations.DJIText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

@SuppressLint("StaticFieldLeak")
object MapUtils {
    /**
     * 切换不同地图时，本工具内的context / djimap / mapWidget会重新绘制
     */
    private lateinit var context: Context

    private var djiMap: DJIMap? = null

    private lateinit var mapWidget: MapWidget


    // 第一个绘制的图块中心点
    var startDrawPosition: MapTileDTO? = null

    // 地图展示状态: 0 飞行界面  1 航线编辑界面
    var mapUseStatus:Int = 0

    // 所有绘制的图块
    var drawTilesMap:MutableMap<String, MapTileDTO> = ConcurrentHashMap()

    var heatmapRefreshRateLimit:Long  = 0

    var mapConf: Map<String, Boolean> = mapOf(
        ConstantUtil.MAP_CONF_SHOW_DATA_BLOCK to false,
        ConstantUtil.MAP_CONF_SHOW_FLIGHT_LINE to true,
        ConstantUtil.MAP_CONF_SHOW_HEATMAP to true
    )
    // 地图绘制中，其他绘制等待
    var mapIsDrawing:Boolean = false

    // 航线下的map对象列表，用于收集对象，然后清除时使用
    var mapAddMarkerList = CopyOnWriteArrayList<Any>()

//    private val listMutex = Mutex() // map锁

    // 单独字段定义热力图图层
    var heatmapLayer:DJIHeatmap? = null

    // 热力图颜色配置
    var heatmapColorConfig:List<HeatMapColorConfigPairDTO> = mutableListOf(
        HeatMapColorConfigPairDTO(0, "ffa0d6a4", "0"),
        HeatMapColorConfigPairDTO(1250, "fff7f536", "1250"),
        HeatMapColorConfigPairDTO(10000, "ffff7f0e", "10000"),
        HeatMapColorConfigPairDTO(25000, "ffd62728", "25000")
    )

    // 航线map对象
    var waylineMapAddMarkerList = CopyOnWriteArrayList<Any>()

    // 数据图块宽度,默认30米
    private var _dataBlockWidth:Int = GeoUtils.GEO_SCOPE

    fun setDataBlockWidth(width:Int) {
        _dataBlockWidth = width
    }
    fun getDataBlockWidth():Int {
        return _dataBlockWidth
    }

    fun checkCanRefreshMap():Boolean {
        val currentTime = System.currentTimeMillis()
        if (heatmapRefreshRateLimit in 1 until currentTime) {
            heatmapRefreshRateLimit = currentTime+5000
            return true
        } else if (heatmapRefreshRateLimit == 0L) {
            heatmapRefreshRateLimit = currentTime+5000
        }
        return false
    }

    suspend fun startDraw() {
        var ri = 0
        while(mapIsDrawing) {
            delay(300)
            ri++
            if (ri > 10) {
                break
            }
        }
        mapIsDrawing = true
    }

    fun endDraw() {
        mapIsDrawing = false
    }

    fun init(context: Context, djiMap:DJIMap, mapWidget: MapWidget) {
        this.context = context
        this.djiMap = djiMap
        this.mapWidget = mapWidget
    }

    fun destroy() {
        this.djiMap = null
    }

    fun destroy(currentDJIMap: DJIMap) {
        if (this.djiMap == currentDJIMap) {
            this.djiMap = null
        }
    }

    fun getDjiMap():DJIMap? {
        return djiMap
    }

    fun getContext():Context {
        return context
    }

    fun getMapWidget():MapWidget {
        return mapWidget
    }


    /**
     * 绘制遥控器地图图标
     */
    fun rcLocationMarket(latLng: DJILatLng, onlineState: Int) {

        if (djiMap == null) {
            return
        }
        val iconDrawable = if (onlineState == 1) {
            R.drawable.tsa_remote_control_my_normal
        } else {
            R.drawable.tsa_remote_control_my_disabled
        }


        val rcMarkerOps = DJIMarkerOptions().position(latLng)
            .icon(DJIBitmapDescriptorFactory.fromBitmap(ViewUtil.getBitmapFromVectorDrawable(
                ContextCompat.getDrawable(context, iconDrawable)!!)))
            .title("遥控器")
            .anchor(0.5f, 0.5f)
            .zIndex(1)
            .visible(true);
        if (mapWidget.rcMarker != null) {
            mapWidget.rcMarker.position = rcMarkerOps.position
            mapWidget.rcMarker.setIcon(rcMarkerOps.icon)
        } else {
            mapWidget.rcMarker = djiMap!!.addMarker(rcMarkerOps)
        }

//        // 定位
//        djiMap.moveCamera(DJICameraUpdateFactory.CameraPositionUpdate(rcMarkerOps.position,
//            djiMap.cameraPosition.zoom,0f,0f ))
    }

    /**
     * 地图定位
     */
    fun animateCamera(positions:MutableList<DJILatLng>) {
        djiMap?.animateCamera(DJICameraUpdateFactory.newLatLngBounds(DJILatLngBounds.fromLatLngs(positions),0,300))
    }

    suspend fun addMapAddMarkerList(data:Any) {
        mapAddMarkerList.add(data)
//        withContext(Dispatchers.IO) {
//            listMutex.withLock {
//                mapAddMarkerList.add(data)
//            }
//        }
    }

    suspend fun removeMapAddMarkerList(data:Any) {
        mapAddMarkerList.remove(data)
//        withContext(Dispatchers.IO) {
//            listMutex.withLock {
//                mapAddMarkerList.remove(data)
//            }
//        }
    }

    suspend fun putDrawTilesMap(key:String, mapTile:MapTileDTO) {
        drawTilesMap.put(key, mapTile)
//        withContext(Dispatchers.IO) {
//            listMutex.withLock {
//                drawTilesMap.put(key, mapTile)
//            }
//        }
    }

    suspend fun removeDrawTilesMap(key:String) {
        drawTilesMap.remove(key)
//        withContext(Dispatchers.IO) {
//            listMutex.withLock {
//                drawTilesMap.remove(key)
//            }
//        }
    }
    suspend fun clearDrawTilesMap() {
        drawTilesMap.clear()
//        withContext(Dispatchers.IO) {
//            listMutex.withLock {
//                drawTilesMap.clear()
//            }
//        }
    }

    suspend fun addWaylineMapAddMarkerList(data:Any) {
        waylineMapAddMarkerList.add(data)
//        withContext(Dispatchers.IO) {
//            listMutex.withLock {
//                waylineMapAddMarkerList.add(data)
//            }
//        }
    }

    suspend fun addAllWaylineMapAddMarkerList(listData:List<Any>) {
        waylineMapAddMarkerList.addAll(listData)
//        withContext(Dispatchers.IO) {
//            listMutex.withLock {
//                waylineMapAddMarkerList.addAll(listData)
//            }
//        }
    }


    /**
     * 清除图层数据
     */
    fun clearMapAddMarker() {
            var allMarkers = mapAddMarkerList.toList()
            mapAddMarkerList.clear()
            GlobalScope.launch(Dispatchers.Main) {
                for (it in allMarkers) {
                    if (it is DJIMarker) {
                        it.remove()
                    } else if (it is DJIText) {
                        it.remove()
                    } else if (it is DJIPolyline) {
                        it.remove()
                    } else if (it is DJIPolygon) {
                        it.remove()
                    } else if (it is DJIHeatmap) {
                        it.remove()
                    } else {

                    }
                }
            }
    }

    fun clearMapWaylineAddMarker() {
        var allMarkers = waylineMapAddMarkerList.toList()
        waylineMapAddMarkerList.clear()
        GlobalScope.launch(Dispatchers.Main) {
            for (it in allMarkers) {
                if (it is DJIMarker) {
                    it.remove()
                } else if (it is DJIText) {
                    it.remove()
                } else if (it is DJIPolyline) {
                    it.remove()
                } else if (it is DJIPolygon) {
                    it.remove()
                } else if (it is DJIHeatmap) {
                    it.remove()
                } else {

                }
            }
        }
    }
}