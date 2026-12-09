package dji.v5.ux.mapkit.amap.annotations

import com.amap.api.maps.AMap
import com.amap.api.maps.model.TileOverlay
import dji.v5.ux.mapkit.core.models.annotations.DJIHeatmap
import dji.v5.ux.mapkit.core.models.annotations.DJIHeatmapOptions

class AHeatmap(
    private val mMap:AMap,
    private val heatmapLayer:TileOverlay,
    private val heatmapOptions:DJIHeatmapOptions
):DJIHeatmap {
    override fun remove() {
        heatmapLayer.remove()
    }

    override fun getHeatMapOptions(): DJIHeatmapOptions {
        return heatmapOptions
    }
}