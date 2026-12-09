package dji.v5.ux.mapkit.mapbox.annotations

import android.content.Context
import androidx.annotation.ColorInt
import com.mapbox.geojson.Feature
import com.mapbox.geojson.LineString
import com.mapbox.geojson.Point
import com.mapbox.maps.Style
import com.mapbox.maps.extension.style.layers.generated.LineLayer
import com.mapbox.maps.extension.style.layers.properties.generated.LineJoin
import com.mapbox.maps.extension.style.sources.addSource
import com.mapbox.maps.extension.style.sources.generated.GeoJsonSource
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.mapkit.core.models.annotations.DJIPolyline
import dji.v5.ux.mapkit.core.models.annotations.DJIPolylineOptions
import dji.v5.ux.mapkit.mapbox.map.MapboxMapDelegateKt
import dji.v5.ux.mapkit.mapbox.utils.fromDJILatLng
import dji.v5.ux.mapkit.mapbox.utils.polylineLayerIdAndIncrement
import dji.v5.ux.mapkit.mapbox.utils.polylineSourceIdAndIncrement

/**
 * Created by joeyang on 6/11/17.
 */
class MapboxPolyline(
    private val context: Context,
    private val options:DJIPolylineOptions?=null,
    private val mapboxMap: MapboxMapDelegateKt,
    private val onRemovePolyline: (zindex: Float, marker: MapboxPolyline) -> Boolean,
    private val onAddPolyline: (zindex: Float, marker: MapboxPolyline) -> Unit
) : DJIPolyline {

    internal val polylineLayerId = polylineLayerIdAndIncrement
    private val source: GeoJsonSource by lazy {
        options!!.points!!.map {
            fromDJILatLng(it)
        }
            .map { Point.fromLngLat(it.longitude(), it.latitude(), it.altitude()) }
            .let {
                GeoJsonSource.Builder(polylineSourceIdAndIncrement).geometry(
                    LineString.fromLngLats(it)).build()
            }
    }
    internal val polylineLayer: LineLayer by lazy {
        val layer = LineLayer(polylineLayerId, source.sourceId).apply{
            lineJoin(LineJoin.ROUND)
            options?.width?.let { oWidth ->
                lineWidth(oWidth / 5.0)
            }
            options?.color?.let{ oColor ->
                lineColor(oColor)
            }
        }
        layer
    }

    init {
        mapboxMap.map.style?.let{
            setUpPolylineSource(it)
//            if (it.isStyleLoaded()) {
//                setUpPolylineSource(it)
//            }
        }
    }

    private fun setUpPolylineSource(style: Style) {
        style.addSource(source)
    }


    override fun remove() {
        mapboxMap.map.style?.let { style ->
            if (!onRemovePolyline(options!!.zIndex, this)) {
            }
            style.removeStyleLayer(polylineLayerId)
            style.removeStyleSource(source.sourceId)
        }
    }

    override fun setWidth(width: Float) {
        polylineLayer.lineWidth(width.toDouble())
    }

    override fun getWidth(): Float {
        return polylineLayer.lineWidth?.toFloat() ?: 0f
    }

    override fun setPoints(points: List<DJILatLng>) {
        options?.points = points
        points.map { fromDJILatLng(it) }
            .map { Point.fromLngLat(it.longitude(), it.latitude(), it.altitude()) }
            .let {
                source.feature(Feature.fromGeometry(
                    LineString.fromLngLats(
                        it
                    )
                ), source.sourceId)
            }
    }

    override fun getPoints(): List<DJILatLng> {
        return options!!.points
    }

    override fun setZIndex(zIndex: Float) {
        options!!.zIndex(zIndex)
        mapboxMap.map.style?.let {
            onRemovePolyline(options.zIndex, this)
            options.zIndex(zIndex)
            onAddPolyline(options.zIndex, this)
        }
    }

    override fun getZIndex(): Float {
        return options!!.zIndex
    }

    override fun setColor(@ColorInt color: Int) {
        polylineLayer.lineColor(color)
    }

    @ColorInt
    override fun getColor(): Int {
        return polylineLayer.lineColorAsColorInt ?: 0
    }

    override fun equals(o: Any?): Boolean {
        if (this === o) return true
        if (o == null || javaClass != o.javaClass) return false
        val aPolyline = o as MapboxPolyline
        return polylineLayer == aPolyline.polylineLayer
    }

    override fun hashCode(): Int {
        return polylineLayer.hashCode()
    }

    internal fun restore() {
        mapboxMap.map.style?.addSource(source)
    }

    /**
     * 地图 style 切换前，将资源 remove 掉
     */
    internal fun clear() {
        mapboxMap.map.style?.let{
            it.removeStyleLayer(polylineLayer.layerId)
            it.removeStyleSource(source.sourceId)
        }
    }
}
