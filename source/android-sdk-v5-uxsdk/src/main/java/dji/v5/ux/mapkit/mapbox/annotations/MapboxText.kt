package dji.v5.ux.mapkit.mapbox.annotations

import android.content.Context
import com.mapbox.geojson.Feature
import com.mapbox.geojson.Point
import com.mapbox.maps.Style
import com.mapbox.maps.extension.style.layers.generated.SymbolLayer
import com.mapbox.maps.extension.style.layers.properties.generated.TextAnchor
import com.mapbox.maps.extension.style.sources.addSource
import com.mapbox.maps.extension.style.sources.generated.GeoJsonSource
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.mapkit.core.models.annotations.DJIText
import dji.v5.ux.mapkit.core.models.annotations.DJITextOptions
import dji.v5.ux.mapkit.mapbox.map.MapboxMapDelegateKt
import dji.v5.ux.mapkit.mapbox.utils.fromDJILatLng
import dji.v5.ux.mapkit.mapbox.utils.markerLayerIdAndIncrement
import dji.v5.ux.mapkit.mapbox.utils.markerSourceIdAndIncrement

class MapboxText(
    private val context: Context,
    private val mapboxMap: MapboxMapDelegateKt,
    private val options: DJITextOptions,
    private val onRemoveText: (zindex: Int, text: MapboxText) -> Boolean) : DJIText {

    private val source: GeoJsonSource by lazy {
        val point = fromDJILatLng(options.position)
        GeoJsonSource.Builder(markerSourceIdAndIncrement).geometry(Point.fromLngLat(point.longitude(), point.latitude())).build();
    }

    internal val textLayer: SymbolLayer by lazy {
        val layer = SymbolLayer(markerLayerId, source.sourceId)
            .textField(options.text)
            .textSize((options.fontSize/2).toDouble())

        when(options.anchor) {
            DJITextOptions.ANCHOR_TOP -> layer.textAnchor(TextAnchor.TOP)
            DJITextOptions.ANCHOR_TOP_LEFT -> layer.textAnchor(TextAnchor.TOP_LEFT)
            DJITextOptions.ANCHOR_TOP_RIGHT -> layer.textAnchor(TextAnchor.TOP_RIGHT)
            DJITextOptions.ANCHOR_LEFT -> layer.textAnchor(TextAnchor.LEFT)
            DJITextOptions.ANCHOR_RIGHT -> layer.textAnchor(TextAnchor.RIGHT)
            DJITextOptions.ANCHOR_BOTTOM -> layer.textAnchor(TextAnchor.BOTTOM)
            DJITextOptions.ANCHOR_BOTTOM_LEFT -> layer.textAnchor(TextAnchor.BOTTOM_LEFT)
            DJITextOptions.ANCHOR_BOTTOM_RIGHT -> layer.textAnchor(TextAnchor.BOTTOM_RIGHT)
            else -> layer.textAnchor(TextAnchor.CENTER)
        }
        options.offset?.let{
            layer.textOffset(it)
        }

        options.fontColor?.let{
            layer.textColor(it)
        }
        options.backgroundColor?.let{
            layer.textHaloColor(it)
            layer.textHaloWidth(2.0)
        }
        layer.minZoom(10.0)
        layer.textAllowOverlap(true)
        layer.iconAllowOverlap(true)
        layer
//        SymbolLayer(markerLayerId, source.id)
//            .withProperties(
//                PropertyFactory.textField(options.text),
//                PropertyFactory.textSize(options.fontSize.toFloat()/2),
//                options.fontColor.let { PropertyFactory.textColor(it) },
//                options.backgroundColor.let { PropertyFactory.textHaloColor(it) },
//                PropertyFactory.textHaloWidth(2f),
//                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_CENTER),
////                PropertyFactory.textOffset(arrayOf(0f, -1.5f)) // 调整文本偏移
//            )
    }

    internal val markerLayerId = markerLayerIdAndIncrement


    init {
        mapboxMap.map.style?.let {
            setUpSource(it)
//            if (it.isStyleLoaded()) {
//                setUpSource(it)
//            } else {
//                Log.i("MapboxText", "style not loaded ${it}")
//            }
        }
    }

    private fun setUpSource(style: Style) {
        style.addSource(source)
    }
    override fun remove() {
        mapboxMap.map.style?.let{
            if (!onRemoveText(options.zIndex.toInt(), this)) {

            }
            it.removeStyleLayer(markerLayerId)
            it.removeStyleSource(source.sourceId)
        }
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
            it.removeStyleLayer(markerLayerId)
            it.removeStyleSource(source.sourceId)
        }
    }

    override fun setPosition(latLng: DJILatLng) {
        options.position(latLng)
        fromDJILatLng(latLng)
            .let {
                val newFeature = Feature.fromGeometry(it);
                source.feature(newFeature, source.sourceId)
            }
    }

    override fun setText(text: String?) {
        mapboxMap.map.style?.let{
            textLayer.textField(text ?: "")
        }
    }
}
