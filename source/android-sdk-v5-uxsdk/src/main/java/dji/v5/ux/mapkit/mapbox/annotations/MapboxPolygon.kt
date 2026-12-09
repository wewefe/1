package dji.v5.ux.mapkit.mapbox.annotations

import android.content.Context
import android.graphics.Color
import com.mapbox.geojson.Feature
import com.mapbox.geojson.Point
import com.mapbox.geojson.Polygon
import com.mapbox.maps.Style
import com.mapbox.maps.extension.style.layers.generated.FillLayer
import com.mapbox.maps.extension.style.sources.addSource
import com.mapbox.maps.extension.style.sources.generated.GeoJsonSource
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.mapkit.core.models.annotations.DJIPolygon
import dji.v5.ux.mapkit.core.models.annotations.DJIPolygonOptions
import dji.v5.ux.mapkit.mapbox.map.MapboxMapDelegateKt
import dji.v5.ux.mapkit.mapbox.utils.fromDJILatLng
import dji.v5.ux.mapkit.mapbox.utils.polygonLayerIdAndIncrement
import dji.v5.ux.mapkit.mapbox.utils.polygonSourceIdAndIncrement

class MapboxPolygon(
    private val context: Context,
    private val mapboxMap: MapboxMapDelegateKt,
    private val options: DJIPolygonOptions,
    private val onRemovePolygon: (zindex: Int, polygon: MapboxPolygon) -> Boolean
) : DJIPolygon {
    internal val polygonLayerId = polygonLayerIdAndIncrement

    private val source: GeoJsonSource by lazy {
        GeoJsonSource.Builder(polygonSourceIdAndIncrement).geometry(Polygon.fromLngLats(listOf(getPolygonLngLats(options.points)))).build();
    }

    internal val polygonLayer: FillLayer by lazy {
        val layer = FillLayer(polygonLayerId, source.sourceId).apply{

        }

        layer.fillColor(options.fillColor)
        layer.fillOpacity(options.alpha.toDouble())
        layer.fillOutlineColor(options.strokeColor)
        layer
    }

    init {
        mapboxMap.map.style?.let {
            setUpSource(it)
//            if (it.isStyleLoaded()) {
//                setUpSource(it)
//            }
        }
    }

    private fun setUpSource(style: Style) {
        style.addSource(source)
    }


    override fun remove() {
        mapboxMap.map.style?.let{ style ->
            if (!onRemovePolygon(options.zIndex.toInt(), this)) {
            }
            style.removeStyleLayer(polygonLayerId)
            style.removeStyleSource(source.sourceId)
        }
    }

    override fun isVisible(): Boolean {
        return false
    }

    override fun setVisible(visible: Boolean) {
        if (!visible) {
            mapboxMap.map.style?.removeStyleSource(source.sourceId)
        } else {
            mapboxMap.map.style?.addSource(source)
        }
    }

    override fun setPoints(points: MutableList<DJILatLng>?) {
        points?.let{
            source.feature(Feature.fromGeometry(Polygon.fromLngLats(listOf(getPolygonLngLats(points)))), source.sourceId)
//            source.updateGeoJSONSourceFeatures(listOf(),source.sourceId)
        }
    }

    override fun getPoints(): MutableList<DJILatLng> {
        return options.points
    }

    override fun setFillColor(color: Int) {
        polygonLayer.fillColor(color)
    }

    override fun getFillColor(): Int {
        return polygonLayer.fillColorAsColorInt ?: Color.TRANSPARENT
    }

    override fun setStrokeColor(color: Int) {
        polygonLayer.fillOutlineColor(color)
    }

    override fun getStrokeColor(): Int {
        return polygonLayer.fillOutlineColorAsColorInt!!
    }

    override fun setStrokeWidth(strokeWidth: Float) {
        return
    }

    override fun getStrokeWidth(): Float {
        return 1.0f
    }

    internal fun restore() {
        mapboxMap.map.style?.let{
            it.addSource(source)
        }
    }

    /**
     * 地图 style 切换前，将资源 remove 掉
     */
    internal fun clear() {
        mapboxMap.map.style?.let{
            it.removeStyleLayer(polygonLayerId)
            it.removeStyleSource(source.sourceId)
        }
    }

    private fun getPolygonLngLats(points: List<DJILatLng>): List<Point> =
        if (points.first() != points.last()) {
            points.toMutableList()
                .apply { add(points.first()) }
                .map { fromDJILatLng(it) }
                .map { Point.fromLngLat(it.longitude(), it.latitude(), it.altitude()) }
                .toList()
        } else {
            points.map { fromDJILatLng(it) }
                .map { Point.fromLngLat(it.longitude(), it.latitude(), it.altitude()) }
                .toList()
        }
}