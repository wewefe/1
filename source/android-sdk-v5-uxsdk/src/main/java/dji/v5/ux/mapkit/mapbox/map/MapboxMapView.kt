package dji.v5.ux.mapkit.mapbox.map

import android.content.Context
import android.os.Bundle
import com.mapbox.maps.CameraBoundsOptions
import com.mapbox.maps.MapInitOptions
import com.mapbox.maps.MapView
import dji.v5.ux.mapkit.core.Mapkit
import dji.v5.ux.mapkit.core.maps.DJIMap
import dji.v5.ux.mapkit.core.maps.DJIMapView
import dji.v5.ux.mapkit.core.maps.DJIMapViewInternal
import dji.v5.ux.mapkit.mapbox.utils.MapboxUtils

class MapboxMapView  @JvmOverloads constructor(
    context: Context,
    options: MapInitOptions = MapInitOptions(context)
) : MapView(context, options), DJIMapViewInternal {
    override fun onCreate(saveInstanceState: Bundle?) {
    }

    override fun onResume() {
    }

    override fun onPause() {
    }

    override fun onSaveInstanceState(outState: Bundle?) {
    }

    override fun getDJIMapAsync(callback: DJIMapView.OnDJIMapReadyCallback?) {
        mapboxMap.loadStyle(getMapboxStyle()){
            mapboxMap.setBounds(CameraBoundsOptions.Builder().maxZoom(18.0).minZoom(3.0).build())
            callback?.onDJIMapReady(MapboxMapDelegateKt(mapboxMap, context, this))
        }

    }


    private fun getMapboxStyle(): String {
        return when (Mapkit.getMapType()) {
            DJIMap.MAP_TYPE_NORMAL -> MapboxUtils.NORMAL_STYLE_URI
            DJIMap.MAP_TYPE_HYBRID -> MapboxUtils.SATELLITE_EN_STYLE_URI
            DJIMap.MAP_TYPE_SATELLITE -> MapboxUtils.SATELLITE_EN_STYLE_URI
            else -> MapboxUtils.NORMAL_STYLE_URI
        }
    }
}