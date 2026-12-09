package dji.v5.ux.mapkit.amap.annotations

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import com.mapbox.geojson.Feature
import com.mapbox.geojson.Point
import com.mapbox.maps.Style
import com.mapbox.maps.extension.style.layers.addLayer
import com.mapbox.maps.extension.style.layers.generated.SymbolLayer
import com.mapbox.maps.extension.style.layers.properties.generated.IconAnchor
import com.mapbox.maps.extension.style.layers.properties.generated.Visibility
import com.mapbox.maps.extension.style.sources.addSource
import com.mapbox.maps.extension.style.sources.generated.GeoJsonSource
import dji.v5.ux.R
import dji.v5.ux.mapkit.core.maps.DJIInfoWindow
import dji.v5.ux.mapkit.core.maps.DJIMap
import dji.v5.ux.mapkit.core.models.DJIBitmapDescriptor
import dji.v5.ux.mapkit.core.models.DJIBitmapDescriptorFactory
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.mapkit.core.models.annotations.DJIMarker
import dji.v5.ux.mapkit.core.models.annotations.DJIMarkerOptions
import dji.v5.ux.mapkit.mapbox.map.MapboxMapDelegateKt
import dji.v5.ux.mapkit.mapbox.utils.fromDJIBitmapDescriptor
import dji.v5.ux.mapkit.mapbox.utils.fromDJILatLng
import dji.v5.ux.mapkit.mapbox.utils.getInfoWindowIconId
import dji.v5.ux.mapkit.mapbox.utils.getInfoWindowLayerId
import dji.v5.ux.mapkit.mapbox.utils.markerIconIdAndIncrement
import dji.v5.ux.mapkit.mapbox.utils.markerLayerIdAndIncrement
import dji.v5.ux.mapkit.mapbox.utils.markerSourceIdAndIncrement

/**
 * Created by joeyang on 5/30/17.
 */
class MapboxMarker(private val context: Context,
//                   private val marker: PointAnnotation?,
                   private val options: DJIMarkerOptions,
                   private val mapboxMap: MapboxMapDelegateKt,
                   private val onRemoveMarker: (zindex: Int, marker: MapboxMarker) -> Boolean
    ) : DJIMarker() {
    private val source: GeoJsonSource by lazy {
        val point = fromDJILatLng(options.position)
        this.point = point
        GeoJsonSource.Builder(markerSourceIdAndIncrement).geometry(Point.fromLngLat(point.longitude(), point.latitude())).build();
    }

    private var point: Point? = null
    internal val markerLayerId = markerLayerIdAndIncrement

    private val iconId = markerIconIdAndIncrement
    private var descriptor = options.icon
    private var markerIconWidth = 0
    private var markerIconHeight = 0
    private var title: String? = options.title
    private var draggable = options.draggable
    private val pixelRatio = context.resources.displayMetrics.density
    private val infoWindowIconId: String by lazy { getInfoWindowIconId(iconId) }
    private val infoWindowLayerId: String by lazy { getInfoWindowLayerId(markerLayerId) }
    internal var infoWindowAdapter: DJIMap.InfoWindowAdapter? = null
    private var infoWindow: DJIInfoWindow? = null
        set(value) {
            field = value?.apply {
                updateInfoWindow(this)
                setOnViewChangedListener { updateInfoWindow(this) }
            }
        }
    internal val markerLayer: SymbolLayer by lazy {
        val layer = SymbolLayer(markerLayerId, source.sourceId).apply{
            iconImage(iconId)
            iconAllowOverlap(true)
            iconIgnorePlacement(true)
            iconRotate(options.rotation.toDouble())
        }
        layer
    }
    private val infoWindowLayer: SymbolLayer by lazy {
        SymbolLayer(infoWindowLayerId, source.sourceId).apply{
            iconImage(infoWindowIconId)
            iconAnchor(IconAnchor.BOTTOM)
            iconAllowOverlap(true)
            iconOffset(listOf(0.0, -markerIconHeight/2.0/pixelRatio))
        }
    }

    init {
        mapboxMap.map.style?.let {
            setUpSource(it)
            setUpMarkerIcon(it, descriptor)
            isDraggable = options.draggable
//            if (it.isStyleLoaded()) {
//                setUpSource(it)
//                setUpMarkerIcon(it, descriptor)
//            }
        }
    }

    private fun updateInfoWindow(infoWindow: DJIInfoWindow?) {
        infoWindow?.let {
            val bitmap = generateInfoWindowBitmap(it as View)
            mapboxMap.map.style?.run {
                removeStyleImage(infoWindowIconId)
                addImage(infoWindowIconId, bitmap)
//                if (isStyleLoaded()) {
//                    removeStyleImage(infoWindowIconId)
//                    addImage(infoWindowIconId, bitmap)
//                }
            }
        }
    }

    private fun generateInfoWindowBitmap(infoWindow: View): Bitmap {
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED).let { infoWindow.measure(it, it) }
        infoWindow.run {
            layout(0, 0, measuredWidth, measuredHeight)
            val bitmap = Bitmap.createBitmap(measuredWidth, measuredHeight, Bitmap.Config.ARGB_8888)
                .apply { eraseColor(Color.TRANSPARENT) }
            draw(Canvas(bitmap))
            return bitmap
        }
    }


    private fun setUpSource(style: Style) {
        style.addSource(source)
    }

    private fun setUpMarkerIcon(style: Style, icon: DJIBitmapDescriptor?) {
        descriptor = icon
        if (descriptor == null) {
            descriptor = DJIBitmapDescriptorFactory.fromResource(R.drawable.uxsdk_ic_bird)
        }
        fromDJIBitmapDescriptor(context, descriptor)?.let { bitmap ->
            markerIconWidth = bitmap.width
            markerIconHeight = bitmap.height
            style.removeStyleImage(iconId)
            style.addImage(iconId, bitmap)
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

    /**
     * 设置水平旋转角度
     * @param rotate 旋转角度，顺时针为正；高德地图以逆时针为正，所以实现中要取负
     */
    override fun setRotation(rotate: Float) {

        markerLayer.iconRotate(rotate.toDouble())
    }

    override fun getPosition(): DJILatLng {
        return options.position
    }

    override fun setIcon(icon: DJIBitmapDescriptor) {
        mapboxMap.map.style?.let {
            setUpMarkerIcon(it, icon)
//            if (it.isStyleLoaded()) setUpMarkerIcon(it, icon)
        }
    }

    override fun setAnchor(u: Float, v: Float) {
        markerLayer.iconOffset(listOf(u.toDouble(), v.toDouble()))
    }

    override fun setTitle(title: String) {
        this.title = title
    }

    override fun setVisible(visible: Boolean) {
        if (visible) {
            markerLayer.visibility(Visibility.VISIBLE)
        } else {
            markerLayer.visibility(Visibility.NONE)
        }
    }

    override fun getTitle(): String? {
        return title
    }

    override fun isVisible(): Boolean {
        return markerLayer.visibility == Visibility.VISIBLE
    }

    override fun showInfoWindow() {
//        mMarker!!.showInfoWindow()
        if (isInfoWindowShown) return
        infoWindowAdapter?.getInfoWindow(this)?.let {
            infoWindow = it as DJIInfoWindow
            it.onCreate()
            createInfoWindowLayer()
        }
    }
    private fun createInfoWindowLayer() {
        mapboxMap.map.style?.addLayer(infoWindowLayer)
    }

    private fun destroyInfoWindowLayer() {
        mapboxMap.map.style?.removeStyleLayer(infoWindowLayer.layerId)
    }


    override fun hideInfoWindow() {
        infoWindow?.let {
            infoWindow = null
            destroyInfoWindowLayer()
            mapboxMap.map.style?.removeStyleImage(infoWindowIconId)
            it.onDestroy()
        }
    }

    override fun isInfoWindowShown(): Boolean {
        return infoWindow != null
    }

    override fun remove() {
        hideInfoWindow()
        mapboxMap.map.style?.let {
            if (!onRemoveMarker(options.zIndex, this)) {
            }
            it.removeStyleImage(iconId)
            it.removeStyleLayer(markerLayer.layerId)
            it.removeStyleSource(source.sourceId)
        }
    }

    override fun setDraggable(b: Boolean) {
        draggable = b
    }

    override fun isDraggable(): Boolean {
        return draggable
    }

    internal fun restore() {
        infoWindow?.let {
            updateInfoWindow(it)
            createInfoWindowLayer()
        }
        mapboxMap.map.style?.let {
            setUpMarkerIcon(it, descriptor)
            it.addSource(source)
        }
    }

    internal fun clearMarker() {
        infoWindow?.let {
            destroyInfoWindowLayer()
            mapboxMap.map.style?.removeStyleImage(infoWindowIconId)
        }
        mapboxMap.map.style?.let {
            it.removeStyleLayer(markerLayer.layerId)
            it.removeStyleSource(source.sourceId)
            it.removeStyleImage(iconId)
        }
    }

    override fun toString(): String {
        var result = "MapboxMarker { iconid = $iconId, markerLayerId = ${markerLayer.layerId}, " +
                "markerSourceId = ${source.sourceId}}"
        if (isInfoWindowShown) {
            result += ", info window layer id = ${infoWindowLayer.layerId}"
        }
        return result
    }

    companion object {
        private const val TAG = "MapboxMarker"
    }

    fun getPoint(): Point? {
        return this.point
    }
}
