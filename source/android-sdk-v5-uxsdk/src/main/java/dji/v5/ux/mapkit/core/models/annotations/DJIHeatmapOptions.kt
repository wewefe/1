package dji.v5.ux.mapkit.core.models.annotations

import dji.v5.ux.mapkit.core.models.DJILatLng

/**
 * 热力图参数
 */
data class DJIHeatmapOptions(
    // 标记点数组列表
    val points: MutableList<DJILatLng>? = null,
    // 热力图数据值列表，与points一一对应
    val heatDatas: MutableList<Double>? = null,

    // 热力图展示配置：热力图颜色区间列表
    val heatmapColors: IntArray?,
    // 热力图展示配置：热力图颜色对应数值列表(0-1, 递增定义；长度必须与heatmapColor一致)
    val heatmapStartPoints: FloatArray?,

    val zIndex: Float = 5f
)
