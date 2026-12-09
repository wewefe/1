package dji.v5.ux.mapkit.core.models.annotations

interface DJIHeatmap {
    fun remove()

    /**
     * 获得大疆热力图参数对象
     */
    fun getHeatMapOptions():DJIHeatmapOptions
}