package dji.v5.ux.mapkit.mapbox.annotations

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.mapbox.geojson.Feature
import com.mapbox.geojson.FeatureCollection
import com.mapbox.geojson.Point
import com.mapbox.maps.Style
import com.mapbox.maps.extension.style.expressions.dsl.generated.interpolate
import com.mapbox.maps.extension.style.expressions.generated.Expression
import com.mapbox.maps.extension.style.layers.generated.HeatmapLayer
import com.mapbox.maps.extension.style.sources.addSource
import com.mapbox.maps.extension.style.sources.generated.GeoJsonSource
import dji.v5.ux.mapkit.core.models.annotations.DJIHeatmap
import dji.v5.ux.mapkit.core.models.annotations.DJIHeatmapOptions
import dji.v5.ux.mapkit.mapbox.map.MapboxMapDelegateKt
import dji.v5.ux.mapkit.mapbox.utils.fromDJILatLng
import dji.v5.ux.mapkit.mapbox.utils.markerLayerIdAndIncrement
import dji.v5.ux.mapkit.mapbox.utils.markerSourceIdAndIncrement
import org.maplibre.android.style.expressions.Expression.stop

class MapboxHeatmap(
    private val context: Context,
    private val heatmapOptions: DJIHeatmapOptions,
    private val mapboxMap: MapboxMapDelegateKt,
    private val onRemove: (zindex: Float, obj: MapboxHeatmap) -> Boolean
):DJIHeatmap {
    internal val heatmapLayerId = markerLayerIdAndIncrement

    private val source: GeoJsonSource by lazy {

        val featurelist = mutableListOf<Feature>()
        val gson = Gson()
        heatmapOptions.points?.forEachIndexed { indexd, djiLatlng ->
            val onePoint = fromDJILatLng(djiLatlng)
            val heat = heatmapOptions.heatDatas?.getOrNull(indexd)
            if (heat == null) {
                return@forEachIndexed
            }
            val heatMap = mutableMapOf("mag" to heat)
            val oneFeature = Feature.fromGeometry(Point.fromLngLat(onePoint.longitude(), onePoint.latitude()), gson.toJsonTree(heatMap) as JsonObject)
            featurelist.add(oneFeature)
        }
        GeoJsonSource.Builder(markerSourceIdAndIncrement).featureCollection(FeatureCollection.fromFeatures(featurelist)).build()
    }

    internal val heatmapLayer: HeatmapLayer by lazy {

        HeatmapLayer(heatmapLayerId, source.sourceId).apply{
//            maxZoom(9.0)
            heatmapColor(
                generateHeatmapColorExpression()
            )
            heatmapWeight(
                interpolate {
                    linear()
                    get("mag")
                    stop(literal(0), literal(0))
                    stop(literal(1.0), literal(1))
                }
            )
//            heatmapIntensity(
//                interpolate {
//                    linear()
//                    zoom()
//                    stop(literal(0), literal(1))
//                    stop(literal(20), literal(3))
//                }
//            )
            heatmapRadius(
                interpolate {
                    linear()
                    zoom()
                    stop(literal(0), literal(2))
                    stop(literal(20), literal(20))
                }
            )
            heatmapOpacity(
//                literal(1)
                interpolate {
                    linear()
                    zoom()
                    stop(literal(8), literal(0.95))
                    stop(literal(20), literal(0.8))
                }
            )
        }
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

    @SuppressLint("IncorrectNumberOfArgumentsInExpression")
    private fun generateHeatmapColorExpression():Expression {
        return interpolate {
            linear()
            heatmapDensity()
            heatmapOptions.heatmapColors?.forEachIndexed{ index, colorV ->
                val stopValue = heatmapOptions.heatmapStartPoints?.getOrNull(index)
                if (stopValue != null) {
                    val alpha = Color.alpha(colorV) / 255.0
                    val red = Color.red(colorV).toDouble()
                    val green = Color.green(colorV).toDouble()
                    val blue = Color.blue(colorV).toDouble()
                    stop {
                        literal(stopValue.toDouble())
                        rgba(red,green,blue, alpha)
                    }
                }
            }
        }
    }

    override fun remove() {
        mapboxMap.map.style?.let{ style ->
            if (!onRemove(heatmapOptions.zIndex, this)) {
            }
            style.removeStyleLayer(heatmapLayerId)
            style.removeStyleSource(source.sourceId)
        }
    }

    override fun getHeatMapOptions(): DJIHeatmapOptions {
        return heatmapOptions
    }
}