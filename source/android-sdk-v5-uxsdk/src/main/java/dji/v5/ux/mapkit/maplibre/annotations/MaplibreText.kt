package dji.v5.ux.mapkit.maplibre.annotations

import android.content.Context
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.mapkit.core.models.annotations.DJIText
import dji.v5.ux.mapkit.core.models.annotations.DJITextOptions
import dji.v5.ux.mapkit.maplibre.utils.addSourceAndLog
import dji.v5.ux.mapkit.maplibre.utils.fromDJILatLng
import dji.v5.ux.mapkit.maplibre.utils.markerLayerIdAndIncrement
import dji.v5.ux.mapkit.maplibre.utils.markerSourceIdAndIncrement
import dji.v5.ux.mapkit.maplibre.utils.removeLayerAndLog
import dji.v5.ux.mapkit.maplibre.utils.removeSourceAndLog
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Point

class MaplibreText(
    private val context: Context,
    private val mapboxMap: MapLibreMap,
    private val options: DJITextOptions,
    private val onRemoveText: (zindex: Int, text: MaplibreText) -> Boolean
) : DJIText {
    private val source: GeoJsonSource by lazy {
        val latLng = fromDJILatLng(options.position)
        GeoJsonSource(markerSourceIdAndIncrement, Point.fromLngLat(latLng.longitude, latLng.latitude, latLng.altitude))
    }

    internal val textLayer: SymbolLayer by lazy {
        SymbolLayer(markerLayerId, source.id)
            .withProperties(
                PropertyFactory.textField(options.text),
                PropertyFactory.textSize(options.fontSize.toFloat()/2),
                options.fontColor.let { PropertyFactory.textColor(it) },
                options.backgroundColor.let { PropertyFactory.textHaloColor(it) },
                PropertyFactory.textHaloWidth(2f),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_CENTER),
//                PropertyFactory.textOffset(arrayOf(0f, -1.5f)) // 调整文本偏移
            )
    }

    internal val markerLayerId = markerLayerIdAndIncrement

    init {
        mapboxMap.style?.let {
            if (it.isFullyLoaded) {
                setUpSource(it)
            }
        }
    }

    private fun setUpSource(style: Style) {
        style.addSourceAndLog(source)
    }
    override fun remove() {
        mapboxMap.style?.let {
            if (!onRemoveText(options.zIndex.toInt(), this)) {
            }
            it.removeLayerAndLog(textLayer)
            it.removeSourceAndLog(source)
        }
    }

    override fun setPosition(position: DJILatLng?) {
        options.position(position)
        if (position != null) {
            fromDJILatLng(position).let { source.setGeoJson(Point.fromLngLat(it.longitude, it.latitude)) }
        }
    }

    fun clear() {
        mapboxMap.style?.let {
            it.removeLayerAndLog(textLayer)
            it.removeSourceAndLog(source)
        }
    }

    internal fun restore() {
        mapboxMap.style?.addSourceAndLog(source)
    }

    override fun setText(text: String?) {
        mapboxMap.style?.let {
            textLayer.setProperties(PropertyFactory.textField(text))
        }
    }


}