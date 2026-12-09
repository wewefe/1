package dji.v5.ux.mapkit.mapbox.map

import android.content.Context
import android.view.MotionEvent
import android.view.View
import com.mapbox.android.gestures.MoveGestureDetector
import com.mapbox.geojson.Point
import com.mapbox.maps.CameraOptions
import com.mapbox.maps.EdgeInsets
import com.mapbox.maps.MapView
import com.mapbox.maps.MapboxMap
import com.mapbox.maps.RenderedQueryGeometry
import com.mapbox.maps.RenderedQueryOptions
import com.mapbox.maps.ScreenCoordinate
import com.mapbox.maps.Style
import com.mapbox.maps.extension.style.layers.Layer
import com.mapbox.maps.extension.style.layers.addLayer
import com.mapbox.maps.extension.style.layers.addLayerAbove
import com.mapbox.maps.extension.style.layers.addLayerBelow
import com.mapbox.maps.plugin.animation.MapAnimationOptions
import com.mapbox.maps.plugin.animation.easeTo
import com.mapbox.maps.plugin.animation.flyTo
import com.mapbox.maps.plugin.gestures.OnMoveListener
import com.mapbox.maps.plugin.gestures.addOnMapClickListener
import com.mapbox.maps.plugin.gestures.addOnMapLongClickListener
import com.mapbox.maps.plugin.gestures.addOnMoveListener
import com.mapbox.maps.plugin.gestures.gestures
import dji.v5.ux.mapkit.amap.annotations.MapboxMarker
import dji.v5.ux.mapkit.core.callback.MapScreenShotListener
import dji.v5.ux.mapkit.core.callback.OnMapTypeLoadedListener
import dji.v5.ux.mapkit.core.camera.DJICameraUpdate
import dji.v5.ux.mapkit.core.camera.DJICameraUpdateFactory
import dji.v5.ux.mapkit.core.maps.DJIBaseMap
import dji.v5.ux.mapkit.core.maps.DJIMap
import dji.v5.ux.mapkit.core.maps.DJIProjection
import dji.v5.ux.mapkit.core.maps.DJIUiSettings
import dji.v5.ux.mapkit.core.models.DJICameraPosition
import dji.v5.ux.mapkit.core.models.annotations.DJICircle
import dji.v5.ux.mapkit.core.models.annotations.DJICircleOptions
import dji.v5.ux.mapkit.core.models.annotations.DJIGroupCircle
import dji.v5.ux.mapkit.core.models.annotations.DJIGroupCircleOptions
import dji.v5.ux.mapkit.core.models.annotations.DJIHeatmap
import dji.v5.ux.mapkit.core.models.annotations.DJIHeatmapOptions
import dji.v5.ux.mapkit.core.models.annotations.DJIMarker
import dji.v5.ux.mapkit.core.models.annotations.DJIMarkerOptions
import dji.v5.ux.mapkit.core.models.annotations.DJIPolygon
import dji.v5.ux.mapkit.core.models.annotations.DJIPolygonOptions
import dji.v5.ux.mapkit.core.models.annotations.DJIPolyline
import dji.v5.ux.mapkit.core.models.annotations.DJIPolylineOptions
import dji.v5.ux.mapkit.core.models.annotations.DJIText
import dji.v5.ux.mapkit.core.models.annotations.DJITextOptions
import dji.v5.ux.mapkit.mapbox.annotations.MapboxHeatmap
import dji.v5.ux.mapkit.mapbox.annotations.MapboxPolygon
import dji.v5.ux.mapkit.mapbox.annotations.MapboxPolyline
import dji.v5.ux.mapkit.mapbox.annotations.MapboxText
import dji.v5.ux.mapkit.mapbox.utils.fromCameraPosition
import dji.v5.ux.mapkit.mapbox.utils.fromDJILatLng
import dji.v5.ux.mapkit.mapbox.utils.fromLatLng
import dji.v5.ux.mapkit.mapbox.utils.fromMapType
import java.util.TreeSet
import java.util.concurrent.CountDownLatch

class MapboxMapDelegateKt(
    private val mapboxMap: MapboxMap,
    private val context: Context,
    private val mapView: MapView
) : DJIBaseMap() {

//    val pointAnnotationManager = mapView.annotations.createPointAnnotationManager();
//
//    val polylineAnnotationManager = mapView.annotations.createPolylineAnnotationManager();

//    val polygonAnnotationManager = mapView.annotations.createPolygonAnnotationManager()

    private val pointSet = HashSet<MapboxMarker>()

    private var currentSelectedMarker: MapboxMarker? = null
    private var infoWindowAdapter: DJIMap.InfoWindowAdapter? = null


    /**
     * 地图是否被拖动过
     */
    private var mapDragedState:Boolean = false

    private val textSet = HashSet<MapboxText>()
    private val polylineSet = HashSet<MapboxPolyline>()
    private val sortedLayerWithZindex = TreeSet<LayerWithZindex>()
    private val polygonSet = HashSet<MapboxPolygon>()
    private val heatmapSet = HashSet<MapboxHeatmap>()
    init {
        mapboxMap.apply {
            addOnMoveListener(
                object:OnMoveListener{
                    override fun onMove(detector: MoveGestureDetector): Boolean {
                        handleCameraMove()
                        return false
                    }

                    override fun onMoveBegin(detector: MoveGestureDetector) {
                    }

                    override fun onMoveEnd(detector: MoveGestureDetector) {
                    }

                }

            )
////            addOnCameraMoveListener { handleCameraMove() }
            addOnMapClickListener { handleClickMap(it) }
            addOnMapLongClickListener { handleLongClickMap(it) }
        }
        mapView.setOnTouchListener { v, event -> handleTouch(v, event) }
    }

    private fun <T> HashSet<T>.addAndLog(e: T) {
        this.add(e)
    }

    private fun <T> HashSet<T>.removeAndLog(e: T): Boolean {
        return if (!this.remove(e)) {
            false
        } else {
            true
        }
    }

    private fun <T> TreeSet<T>.addAndLog(e: T) {
        this.add(e)
    }

    private fun <T> TreeSet<T>.removeAndLog(e: T): Boolean {
        return if (!this.remove(e)) {
            false
        } else {
            true
        }
    }

    override fun addMarker(markerOptions: DJIMarkerOptions): DJIMarker? {
//        Log.i("MapboxMapDelegateKt", "addmarker ${markerOptions} ${mapboxMap.style}")
        if (mapboxMap.style == null) {
            return null
        }
        return MapboxMarker(context, markerOptions, this) { zindex, marker ->
            val removeMarker = pointSet.removeAndLog(marker)
            val removeLayer = removeLayer(marker.markerLayer, zindex.toFloat())
//            Log.i("MapboxMapDelegateKt", "removeMarker ${marker.markerLayer.layerId} ${marker.markerLayer.sourceId}")

            removeLayer && removeMarker

        }.also {
            it.infoWindowAdapter = infoWindowAdapter
//            Log.i("MapboxMapDelegateKt", "addmarker ${it.markerLayer.layerId} ${it.markerLayer.sourceId} ${it.markerLayer}")
            addLayer(it.markerLayer, markerOptions.zIndex.toFloat())
            pointSet.addAndLog(it)
        }


//        val pointAnnotationOptions: PointAnnotationOptions = PointAnnotationOptions()
//            .withPoint(fromDJILatLng(markerOptions.position))
//            .withIconImage(markerOptions.icon.bitmap)
//
//        val pointAnnotation = pointAnnotationManager.create(pointAnnotationOptions)
//
//        return MapboxMarker(context, pointAnnotation, markerOptions, this) { zIndex,pointAnnotation ->
//            pointSet.removeAndLog(pointAnnotation)
//        }.also{
//            pointSet.add(it)
//        }
    }

    override fun getMap(): MapboxMap {
        return mapboxMap
    }

    override fun animateCamera(cameraUpdate: DJICameraUpdate?) {
        when (cameraUpdate) {
            is DJICameraUpdateFactory.CameraBoundsUpdate -> {
                val northeast = cameraUpdate.bounds.northeast
                val southwest = cameraUpdate.bounds.southwest
                // fitbounds
                if (northeast == southwest) {
                    mapboxMap.flyTo(CameraOptions.Builder().center(fromDJILatLng(northeast)).build(),
                        MapAnimationOptions.mapAnimationOptions {
                            this.duration(500)
                        }
                        )
                } else {
                    mapboxMap.cameraForCoordinates(
                        listOf<Point>(fromDJILatLng(northeast), fromDJILatLng(southwest)),
                        CameraOptions.Builder().build(), EdgeInsets(
                            (cameraUpdate.paddingTop + cameraUpdate.padding).toDouble(),
                            (cameraUpdate.paddingLeft + cameraUpdate.padding).toDouble(),
                            (cameraUpdate.paddingBottom + cameraUpdate.padding).toDouble(),
                            (cameraUpdate.paddingRight + cameraUpdate.padding).toDouble()
                        ),
                        18.0, ScreenCoordinate(0.0,0.0)
                    ) {
                        mapboxMap.setCamera(it)
                    }
                }
            }
            is DJICameraUpdateFactory.CameraPositionUpdate -> {
                val target = if (cameraUpdate.target != null && cameraUpdate.target.isAvailable) fromDJILatLng(cameraUpdate.target) else mapboxMap.cameraState.center
                val bearing = if (cameraUpdate.bearing.isNaN()) mapboxMap.cameraState.bearing else cameraUpdate.bearing.toDouble()
                val tilt = if (cameraUpdate.tilt.isNaN()) mapboxMap.cameraState.pitch else cameraUpdate.tilt.toDouble()
                val zoom = if (cameraUpdate.zoom.isNaN()) mapboxMap.cameraState.zoom else cameraUpdate.zoom.toDouble()
                //easeTo
                mapboxMap.easeTo(CameraOptions.Builder().center(target).bearing(bearing).pitch(tilt).zoom(zoom).build())
            }
            else -> {
                // flyTo
                mapboxMap.flyTo(CameraOptions.Builder().center(Point.fromLngLat(0.0,0.0,0.0)).build())
            }
        }
    }

    override fun getCameraPosition(): DJICameraPosition {
        return fromCameraPosition(mapboxMap.cameraState)
    }

    override fun moveCamera(cameraUpdate: DJICameraUpdate?) {
        when (cameraUpdate) {
            is DJICameraUpdateFactory.CameraBoundsUpdate -> {
                val northeast = cameraUpdate.bounds.northeast
                val southwest = cameraUpdate.bounds.southwest
                // fitbounds
                if (northeast == southwest) {
                    mapboxMap.flyTo(CameraOptions.Builder().center(fromDJILatLng(northeast)).build(),
                        MapAnimationOptions.mapAnimationOptions {
                            this.duration(500)
                        }
                    )
                } else {
                    mapboxMap.cameraForCoordinates(
                        listOf<Point>(fromDJILatLng(northeast), fromDJILatLng(southwest)),
                        CameraOptions.Builder().build(), EdgeInsets(
                            (cameraUpdate.paddingTop + cameraUpdate.padding).toDouble(),
                            (cameraUpdate.paddingLeft + cameraUpdate.padding).toDouble(),
                            (cameraUpdate.paddingBottom + cameraUpdate.padding).toDouble(),
                            (cameraUpdate.paddingRight + cameraUpdate.padding).toDouble()
                        ),
                        18.0, ScreenCoordinate(0.0,0.0)
                    ) {
                        mapboxMap.setCamera(it)
                    }
                }
            }
            is DJICameraUpdateFactory.CameraPositionUpdate -> {
                val target = if (cameraUpdate?.target?.isAvailable == true) fromDJILatLng(cameraUpdate.target) else mapboxMap.cameraState.center
                val bearing = if (cameraUpdate.bearing.isNaN()) mapboxMap.cameraState.bearing else cameraUpdate.bearing.toDouble()
                val tilt = if (cameraUpdate.tilt.isNaN()) mapboxMap.cameraState.pitch else cameraUpdate.tilt.toDouble()
                val zoom = if (cameraUpdate.zoom.isNaN()) mapboxMap.cameraState.zoom else cameraUpdate.zoom.toDouble()
                //easeTo
                mapboxMap.setCamera(CameraOptions.Builder().center(target).bearing(bearing).pitch(tilt).zoom(zoom).build())
            }
            else -> {
                // flyTo
                mapboxMap.setCamera(CameraOptions.Builder().center(Point.fromLngLat(0.0,0.0,0.0)).build())
            }
        }
    }

    override fun setInfoWindowAdapter(adapter: DJIMap.InfoWindowAdapter?) {
        TODO("Not yet implemented")
    }

    override fun setMapType(type: DJIMap.MapType?) {
        setMapType(type, null)
    }

    override fun setMapType(type: DJIMap.MapType?, listener: OnMapTypeLoadedListener?) {
//        pointSet.forEach{
//            it.remove()
//        }
//        private val textSet = HashSet<MapboxText>()
//    private val polylineSet = HashSet<MapboxPolyline>()
//    private val sortedLayerWithZindex = TreeSet<LayerWithZindex>()
//    private val polygonSet = HashSet<MapboxPolygon>()
        pointSet.forEach { it.clearMarker() }
        textSet.forEach{ it.clear()}
        polylineSet.forEach{ it.clear()}
        sortedLayerWithZindex.forEach{
            mapboxMap.style?.removeStyleLayer(it.layer.layerId)
        }
        polygonSet.forEach { it.clear() }
        mapboxMap.loadStyle(fromMapType(type)){
            restoreResources(it, listener)
        }
//        mapboxMap.style = dji.v5.ux.mapkit.mapbox.utils.fromMapType(type)
//        mapboxMap.setStyle(fromMapType(type)) { restoreResources(it, listener) }
    }

    private fun restoreResources(style: Style, listener: OnMapTypeLoadedListener?) {

        pointSet.forEach {
            it.restore()
        }
        textSet.forEach{
            it.restore()
        }
        polylineSet.forEach { it.restore() }
        polygonSet.forEach { it.restore() }
        sortedLayerWithZindex.forEach {
            style.addLayer(it.layer)
        }
        listener?.onMapTypeLoaded()
    }

    override fun setMapType(type: Int) {
        when (type) {
            DJIMap.MAP_TYPE_NORMAL -> setMapType(DJIMap.MapType.NORMAL)
            DJIMap.MAP_TYPE_SATELLITE -> setMapType(DJIMap.MapType.SATELLITE)
            DJIMap.MAP_TYPE_HYBRID -> setMapType(DJIMap.MapType.HYBRID)
            else -> throw throw IllegalArgumentException("$type is not implemented")
        }
    }

    override fun addPolyline(options: DJIPolylineOptions): DJIPolyline {
        return MapboxPolyline(context, options,this, { zindex, polyline ->
            val removePolyline = polylineSet.removeAndLog(polyline)
            val removeLayer = removeLayer(polyline.polylineLayer, zindex)
            removePolyline && removeLayer
        }) { zindex, polyline ->
            polylineSet.addAndLog(polyline)
            addLayer(polyline.polylineLayer, zindex)
        }.also {
            polylineSet.addAndLog(it)
            addLayer(it.polylineLayer, options.zIndex)
        }
    }

    override fun addPolygon(options: DJIPolygonOptions): DJIPolygon? {
//        Log.i("MapboxMapDelegateKt", "addpolygon ${options}")
        return MapboxPolygon(context, this, options) { zindex: Int, polygon: MapboxPolygon ->
            polygonSet.removeAndLog(polygon) && removeLayer(polygon.polygonLayer, zindex.toFloat())
        }.also {
//            Log.i("MapboxMapDelegateKt", "addpolygon $it")
            addLayer(it.polygonLayer, options.zIndex)
            polygonSet.addAndLog(it)
        }
    }

    override fun addSingleCircle(options: DJICircleOptions?): DJICircle? {
        TODO("Not yet implemented")
    }

    override fun addMarkerCircle(options: DJICircleOptions?): DJICircle? {
        TODO("Not yet implemented")
    }

    override fun addGroupCircle(options: DJIGroupCircleOptions?): DJIGroupCircle? {
        TODO("Not yet implemented")
    }

    override fun getUiSettings(): DJIUiSettings {
        TODO("Not yet implemented")
    }

    override fun snapshot(callback: MapScreenShotListener) {
        mapView.snapshot{callback.onMapScreenShot(it)}
    }

    override fun getProjection(): DJIProjection {
        TODO("Not yet implemented")
    }

    override fun clear() {
        TODO("Not yet implemented")
    }

    override fun addText(textOptions: DJITextOptions): DJIText {
        return MapboxText(context, this,textOptions) {zindex, text ->
            val removeMarker =  textSet.removeAndLog(text)
            val removeLayer = removeLayer(text.textLayer, zindex.toFloat())
            removeLayer && removeMarker
        }.also{
            addLayer(it.textLayer, textOptions.zIndex)
            textSet.add(it)
        }
    }
    private fun removeLayer(layer:Layer, zindex: Float): Boolean {
        return sortedLayerWithZindex.removeAndLog(
            LayerWithZindex(
                layer,
                zindex
            )
        )
    }

    private fun addLayer(layer: Layer, zindex: Float) {
        mapboxMap.style?.let{style ->
//            Log.i("MapboxMapDelegateKt", "addLayer $layer $zindex $style")
//            if (!style.isStyleLoaded()) {
//                return@let
//            }
            val layerWithZindex =
                LayerWithZindex(layer, zindex).also { sortedLayerWithZindex.add(it) }
            if (sortedLayerWithZindex.size == 1) {
                style.addLayer(layer)
//                Log.i("MapboxMapDelegateKt", "addLayer basic $layer $zindex $style")
            } else {
                val lower = sortedLayerWithZindex.lower(layerWithZindex)
                if (lower != null) {
                    style.addLayerAbove(layer, lower.layer.layerId)
//                    Log.i("MapboxMapDelegateKt", "addLayer above $layer $zindex $style")
                } else {
                    sortedLayerWithZindex.higher(layerWithZindex)?.let{
                        style.addLayerBelow(layer, it.layer.layerId)
//                        Log.i("MapboxMapDelegateKt", "addLayer below $layer $zindex $style")
                    }
                }
            }
        }
    }

    /**
     * 因为 addLayer 只支持 layer，不支持 layer id，因此这里只能保存 layer
     */
    private data class LayerWithZindex(val layer: Layer, val zindex: Float) :
        Comparable<LayerWithZindex> {

        override fun compareTo(other: LayerWithZindex): Int {
            val zindexResult = this.zindex - other.zindex
            return if (zindexResult.toInt() != 0) {
                zindexResult.toInt()
            } else {
                this.layer.layerId.compareTo(other.layer.layerId)
            }
        }

        override fun toString(): String {
            return "LayerWithZindex(layer=${layer.layerId}, zindex=$zindex)"
        }
    }

    override fun addMarkers(markerOptionsList: ArrayList<DJIMarkerOptions>): ArrayList<DJIMarker> {
        val result = mutableListOf<DJIMarker>()

        val listPoints:MutableList<Point> = mutableListOf()
        markerOptionsList.forEach {
            listPoints.add(fromDJILatLng(it.position))
            addMarker(it)?.let{m -> result.add(m)}
        }

        mapboxMap.cameraForCoordinates(listPoints,
            CameraOptions.Builder().build(),null,null,null){
            mapboxMap.setCamera(it)
        }
        return result as ArrayList<DJIMarker>
    }

    private fun handleCameraMove() {
        val p = mapboxMap.cameraState
        val cameraPosition = fromCameraPosition(p)
        onCameraChange(cameraPosition)
    }

    private fun handleClickMap(point: Point): Boolean {
        map.queryRenderedFeatures(RenderedQueryGeometry(map.pixelForCoordinate(point)), RenderedQueryOptions(pointSet.map{it.markerLayerId}.toList(), null)) {
            if (it.isValue && it.value!!.size > 0) {
                it.value?.forEach { oneFeature ->
                    pointSet.forEach{onePoint ->
                        if (oneFeature.layers.contains(onePoint.markerLayerId)) {
                            onMarkerClick(onePoint)
                            return@queryRenderedFeatures
                        }
                    }
                }
            } else {
                onMapClick(fromLatLng(point))
            }
        }
        return true
//        val isIconClick = handleClickIcon(point)
//        if (!isIconClick) {
//            onMapClick(fromLatLng(point))
//        }
//        return true
    }



    private fun handleClickIcon(point: Point):Boolean {
//        mapView.annotations.createPointAnnotationManager().create
        for (pointMarker in pointSet) {
            if (pointMarker.getPoint() == point) {
                onMarkerClick(pointMarker)
                if (pointMarker.isInfoWindowShown) pointMarker.hideInfoWindow()
                else pointMarker.showInfoWindow()
                return true
            }
        }
        return false
//        for (point: PointAnnotation in markerSet) {
//            mapboxMap.queryRenderedFeatures(screenPoin)
//            val selectedMarkerFeatureList: List<Feature> =
//                mapboxMap.queryRenderedFeatures(screenPoint, marker.markerLayerId)
//            if (selectedMarkerFeatureList.isNotEmpty()) {
//                onMarkerClick(marker)
//                if (marker.isInfoWindowShown) marker.hideInfoWindow()
//                else marker.showInfoWindow()
//                return true
//            }
//        }
//        return false
    }

    private fun handleLongClickMap(point: Point): Boolean {
        for (pointMarker in pointSet) {
            if (pointMarker.getPoint() == point) {
                onMarkerClick(pointMarker)
                if (pointMarker.isDraggable) {
                    currentSelectedMarker = pointMarker
                    onMarkerDragStart(pointMarker)
                }
                return pointMarker.isDraggable
            }
        }
        onMapLongClick(fromLatLng(point))
        return true
    }

    private fun handleTouch(v: View, motionEvent: MotionEvent): Boolean {
        when(motionEvent.action) {
            MotionEvent.ACTION_DOWN -> {
                mapDragedState = false
                val latch = CountDownLatch(1)
                var hasSelected = false
                // 判断当前位置是否对应了地图标记，如果是则定义currentSelectedMarker
                map.queryRenderedFeatures(RenderedQueryGeometry(ScreenCoordinate(motionEvent.x.toDouble(), motionEvent.y.toDouble())), RenderedQueryOptions(pointSet.map{it.markerLayerId}.toList(), null)) {
                    if (it.isValue && it.value!!.size > 0) {
                        it.value?.forEach { oneFeature ->
                            pointSet.forEach{onePoint ->
                                if (oneFeature.layers.contains(onePoint.markerLayerId)) {
                                    currentSelectedMarker = onePoint
                                    latch.countDown()
                                    hasSelected = true
                                    return@queryRenderedFeatures
                                }
                            }
                        }
                        latch.countDown()
                    } else {
                        latch.countDown()
                        // 地图按下事件
                    }
                }
                currentSelectedMarker?.let{
                    onMarkerDragStart(it)
                }

                return hasSelected
            }
            MotionEvent.ACTION_UP -> {
                // 重置currentSelectedMarker
                val hasSelected = currentSelectedMarker != null && mapDragedState
                if (hasSelected) {
                    onMarkerDragEnd(currentSelectedMarker)
                }
                currentSelectedMarker = null
                mapDragedState = false
                return hasSelected
            }
            MotionEvent.ACTION_MOVE -> {
                if (currentSelectedMarker?.isDraggable == false) {
                    return false
                }
                mapDragedState = true
                // 如果有currentSelectedMarker,且可以拖动则移动这个对象；并执行回调
                val x = motionEvent.x
                val y = motionEvent.y
                currentSelectedMarker?.position = fromLatLng(mapboxMap.coordinateForPixel(ScreenCoordinate(x.toDouble(), y.toDouble())))
                onMarkerDrag(currentSelectedMarker)
                return currentSelectedMarker != null
            }
            else -> {
                return false
            }
        }
//        val action = motionEvent.action
//        if (action == MotionEvent.ACTION_UP) {
//            if (currentSelectedMarker != null) {
//                onMarkerDragEnd(currentSelectedMarker)
//            }
//            currentSelectedMarker = null
//        }
//        return if (currentSelectedMarker != null) {
//            if (action == MotionEvent.ACTION_MOVE) {
//                val x = motionEvent.x
//                val y = motionEvent.y
//                currentSelectedMarker?.position = fromLatLng(mapboxMap.coordinateForPixel(ScreenCoordinate(x.toDouble(), y.toDouble())))
//                onMarkerDrag(currentSelectedMarker)
//            }
//            true
//        } else {
//            false
//        }
    }

    /**
     * 热力图
     *
     */
    override fun addHeatTile(heatmapOptions: DJIHeatmapOptions?): DJIHeatmap {
        return MapboxHeatmap(context, heatmapOptions!!, this) { zindex: Float, heatmap: MapboxHeatmap ->
            heatmapSet.removeAndLog(heatmap) && removeLayer(heatmap.heatmapLayer, zindex)
        }.also {
            addLayer(it.heatmapLayer, heatmapOptions.zIndex)
            heatmapSet.addAndLog(it)
        }
    }

    /**
     * 锁定方向
     */
    override fun setDirectionMode(state: Boolean?) {
        if (state == true) {
            // 锁定方向，不允许旋转
            mapView.gestures.apply{
                rotateEnabled = false
                pitchEnabled = false
            }
            mapboxMap.setCamera(CameraOptions.Builder().bearing(0.0).pitch(0.0).build())
        } else {
            mapView.gestures.apply{
                rotateEnabled = true
                pitchEnabled = true
            }
        }
    }
}