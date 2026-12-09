package dji.v5.ux.mapkit.maplibre.map

import android.content.Context
import dji.v5.ux.mapkit.core.Mapkit
import dji.v5.ux.mapkit.core.maps.DJIMap
import dji.v5.ux.mapkit.core.maps.DJIMapView
import dji.v5.ux.mapkit.core.maps.DJIMapViewInternal
import dji.v5.ux.mapkit.maplibre.utils.MaplibreUtils
import dji.v5.ux.mapkit.maplibre.utils.MaplibreUtils.NORMAL_STYLE_URI
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

class MaplibreMapView @JvmOverloads constructor(
        context: Context,
        options: MapLibreMapOptions = MapLibreMapOptions.createFromAttributes(context)
) : MapView(context, options), DJIMapViewInternal {

    override fun getDJIMapAsync(callback: DJIMapView.OnDJIMapReadyCallback?) {
        getMapAsync { mapboxMap ->
            var styleLoaded = false
            // 按照官方文档中描述 设置style完成后回调 ，但是如果立即addMarker addPolylne等操作是mapbox获取的style是null 所以不会成功的，需要延时回调onDJIMapReady 或者addMarker addPolylne 时返回null
            mapboxMap.setStyle(getMapboxStyle()) {
                styleLoaded = true
            }

            var mapLoadedOnce = false
            val finishLoadingMapListener = OnDidFinishLoadingMapListener {
                mapLoadedOnce = true
                callback?.onDJIMapReady(MaplibreMapDelegateKt(mapboxMap, context, this))
            }
            val startLoadingMapListener = OnWillStartLoadingMapListener {
                if (mapLoadedOnce && styleLoaded) {
                    removeOnDidFinishLoadingMapListener(finishLoadingMapListener)
                }
            }
            addOnWillStartLoadingMapListener(startLoadingMapListener)
            addOnDidFinishLoadingMapListener(finishLoadingMapListener)
        }
    }

    private fun getMapboxStyle(): String {
        val styleBuilder = Style.Builder()
        return when (Mapkit.getMapType()) {
            DJIMap.MAP_TYPE_NORMAL ->  NORMAL_STYLE_URI
            DJIMap.MAP_TYPE_HYBRID -> MaplibreUtils.SATELLITE_EN_STYLE_URI
            DJIMap.MAP_TYPE_SATELLITE -> MaplibreUtils.SATELLITE_EN_STYLE_URI
            else -> NORMAL_STYLE_URI
        }
    }
}