package com.kingfisheruav.uavbase.utils

import com.kingfisheruav.uavbase.models.dto.GeoLngLatDTO
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object GeoUtils {

    /**
     * 地球周长,单位米
     */
    const val PERIMETER = 2.0 * Math.PI * 6371000.0

    private const val EARTH_RADIUS = 6371000.0 // 地球半径（单位：米）


    /**
     * 定义默认图块范围为30米
     */
    const val GEO_SCOPE = 30

    const val GEO_SCOPE_50 = 50

    /**
     * 纬度对应的地球周长,米
     * @param lat
     * @return
     */
    fun perimeterLat(lat: Double): Double {
        return PERIMETER * cos(Math.PI * lat / 180.0)
    }

    /**
     * 经度偏移多少米
     * @param lng 经度
     * @param lat 纬度
     * @param offset 偏移量，单位米, 正数表示向东偏移，负数表示向西偏移；
     * @return
     */
    fun offsetLng(lng: Double, lat: Double, offset: Int): Double {
        return BigDecimal(lng + offset * (360.0 / perimeterLat(lat))).setScale(
            6,
            RoundingMode.HALF_UP
        ).toDouble()
    }

    fun offsetLng(lng: Double, lat: Double, offset: Double): Double {
        return BigDecimal(lng + offset * (360.0 / perimeterLat(lat))).setScale(
            6,
            RoundingMode.HALF_UP
        ).toDouble()
    }

    /**
     * 纬度偏移多少米
     * @param lat 纬度
     * @param offset 偏移量，正值向北，负值向南
     * @return
     */
    fun offsetLat(lat: Double, offset: Int): Double {
        return BigDecimal(lat + offset * (360.0 / PERIMETER)).setScale(6, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun offsetLat(lat: Double, offset: Double): Double {
        return BigDecimal(lat + offset * (360.0 / PERIMETER)).setScale(6, RoundingMode.HALF_UP)
            .toDouble()
    }

    /**
     * 坐标偏移多少米
     * @param geoLngLatDTO
     * @param offsetLng 东西偏移多少米
     * @param offsetLat 南北偏移多少米
     * @return
     */
    fun offsetGeo(geoLngLatDTO: GeoLngLatDTO, offsetLng: Int, offsetLat: Int): GeoLngLatDTO {
        return GeoLngLatDTO(offsetLng(geoLngLatDTO.lng, geoLngLatDTO.lat, offsetLng), offsetLat(geoLngLatDTO.lat, offsetLat))
    }

    /**
     * 坐标偏移多少米
     * @param geoLngLatDTO
     * @param offsetLng 东西偏移多少米
     * @param offsetLat 南北偏移多少米
     * @return
     */
    fun offsetGeo(geoLngLatDTO: GeoLngLatDTO, offsetLng: Double, offsetLat: Double): GeoLngLatDTO {
        return GeoLngLatDTO(offsetLng(geoLngLatDTO.lng, geoLngLatDTO.lat, offsetLng), offsetLat(geoLngLatDTO.lat, offsetLat))
    }

    /**
     * 计算经度的偏移米数
     * @param source 原坐标
     * @param target 计算坐标
     * @return 正数表示向东偏移， 负数表示向西偏移
     */
    fun distanceMeterLng(source: GeoLngLatDTO, target: GeoLngLatDTO): Double {
        // 获得经度的差值
        val lngDiff = target.lng - source.lng
        // 经度的距离值
        return lngDiff * perimeterLat(source.lat) / 360.0
    }

    /**
     * 更精确计算经度距离
     */
    fun distanceMeterLngV2(source: GeoLngLatDTO, target: GeoLngLatDTO): Double {
        // 获得经度的差值
        val lngDiff = target.lng - source.lng
        val avgLat = (source.lat + target.lat) / 2.0
        return lngDiff * perimeterLat(avgLat) / 360.0
    }

    /**
     * 更精确的计算两点间距离：单位米
     */
    fun distanceMeterV2(source: GeoLngLatDTO, target: GeoLngLatDTO): Double {
        val dLat = Math.toRadians(target.lat - source.lat) // 纬度差的弧度值
        val dLon = Math.toRadians(target.lng - target.lng) // 经度差的弧度值

        //a是使用球面三角法得出的一个中间值，代表两个点之间的球面距离。
        val a = sin(dLat / 2).pow(2.0) + cos(Math.toRadians(source.lat)) * cos(Math.toRadians(target.lat)) * sin(dLon / 2).pow(2.0)
        //c 是根据 Haversine 公式得出的最终距离弧长值，乘以地球半径后得到实际距离。
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS * c
    }

    /**
     * 计算纬度的偏移米数
     * @param source 原坐标
     * @param target 计算坐标
     * @return 正数表示向北偏移， 负数表示向南偏移
     */
    fun distanceMeterLat(source: GeoLngLatDTO, target: GeoLngLatDTO): Double {
        // 获得纬度的差值
        val latDiff = target.lat - source.lat

        // 纬度的距离值
        return latDiff * PERIMETER / 360.0
    }

    /**
     * 计算两个坐标的距离
     * @param source 原坐标
     * @param target 计算坐标
     * @return 直接取整的整数， 不进行四舍五入
     */
    fun distanceMeter(source: GeoLngLatDTO, target: GeoLngLatDTO): Int {
        // 经度的距离值 绝对值
        val lngDiffMeter = abs(distanceMeterLng(source, target))
        // 纬度的距离值 绝对值
        val latDiffMeter = abs(distanceMeterLat(source, target))
        return BigDecimal.valueOf(sqrt(lngDiffMeter * lngDiffMeter + latDiffMeter * latDiffMeter))
            .toInt()
    }

    /**
     * 浮点数距离，单位米；小数点后1位
     */
    fun distanceMeterDouble(source: GeoLngLatDTO, target: GeoLngLatDTO): Double {
        // 经度的距离值 绝对值
        val lngDiffMeter = abs(distanceMeterLng(source, target))
        // 纬度的距离值 绝对值
        val latDiffMeter = abs(distanceMeterLat(source, target))
        return BigDecimal.valueOf(sqrt(lngDiffMeter * lngDiffMeter + latDiffMeter * latDiffMeter))
            .setScale(1, RoundingMode.HALF_UP).toDouble()
    }

    /**
     * 计算两个坐标的距离,精度小数点后两位,厘米
     * @param source 原坐标
     * @param target 计算坐标
     * @return 直接取整的整数， 不进行四舍五入
     */
    fun distanceCm(source: GeoLngLatDTO, target: GeoLngLatDTO): Double {
        // 经度的距离值 绝对值
        val lngDiffMeter = abs(distanceMeterLng(source, target))
        // 纬度的距离值 绝对值
        val latDiffMeter = abs(distanceMeterLat(source, target))
        return BigDecimal.valueOf(sqrt(lngDiffMeter * lngDiffMeter + latDiffMeter * latDiffMeter))
            .setScale(2, RoundingMode.DOWN).toDouble()
    }

    fun computeLngTimes(source: GeoLngLatDTO, target: GeoLngLatDTO): Double {
        // 计算经度偏移米数
        val diffLng = floor(distanceMeterLng(source, target))
        val absDiffLng = abs(diffLng)
        var lngTimes = 0.0
        // 计算经度偏移几块
        if (absDiffLng - GEO_SCOPE == 0.0) {
            lngTimes = 1.0
        } else if (absDiffLng > GEO_SCOPE / 2) {
            lngTimes = ceil((absDiffLng - GEO_SCOPE.toDouble() / 2) / GEO_SCOPE.toDouble())
        }
        if (diffLng < 0) {
            lngTimes = -lngTimes
        }
        return lngTimes
    }

    fun computeLatTimes(source: GeoLngLatDTO, target: GeoLngLatDTO): Double {
        // 计算纬度偏移米数
        val diffLat = floor(distanceMeterLat(source, target))
        val absDiffLat = abs(diffLat)
        var latTimes = 0.0
        // 计算经度偏移几块
        if (absDiffLat - GEO_SCOPE == 0.0) {
            latTimes = 1.0
        } else if (absDiffLat > GEO_SCOPE / 2) {
            latTimes = ceil((absDiffLat - GEO_SCOPE.toDouble() / 2) / GEO_SCOPE.toDouble())
        }
        if (diffLat < 0) {
            latTimes = -latTimes
        }
        return latTimes
    }

    /**
     * 计算目标坐标所应归属的中心坐标点
     * @param source 参考坐标
     * @param target 目标坐标
     * @return
     */
    fun computeCenterGeo(source: GeoLngLatDTO, target: GeoLngLatDTO): GeoLngLatDTO {
        val lngTimes = computeLngTimes(source, target)
        val latTimes = computeLatTimes(source, target)
        return offsetGeo(source, lngTimes.toInt() * GEO_SCOPE, latTimes.toInt() * GEO_SCOPE)
    }

    fun computeCenterGeo(source: GeoLngLatDTO, target: GeoLngLatDTO, geoScope: Int): GeoLngLatDTO {
        val lngTimes = computeLngTimes(source, target, geoScope)
        val latTimes = computeLatTimes(source, target, geoScope)
        return offsetGeo(source, lngTimes.toInt() * geoScope, latTimes.toInt() * geoScope)
    }

    fun computeLngTimes(source: GeoLngLatDTO, target: GeoLngLatDTO, geoScope: Int): Double {
        // 计算经度偏移米数
        val diffLng = floor(GeoUtils.distanceMeterLng(source, target))
        val absDiffLng = abs(diffLng)
        var lngTimes = 0.0
        // 计算经度偏移几块
        if (absDiffLng - geoScope == 0.0) {
            lngTimes = 1.0
        } else if (absDiffLng > geoScope / 2) {
            lngTimes = ceil((absDiffLng - geoScope.toDouble() / 2) / geoScope.toDouble())
        }
        if (diffLng < 0) {
            lngTimes = -lngTimes
        }
        return lngTimes
    }

    fun computeLatTimes(source: GeoLngLatDTO, target: GeoLngLatDTO, geoScope: Int): Double {
        // 计算纬度偏移米数
        val diffLat = floor(distanceMeterLat(source, target))
        val absDiffLat = abs(diffLat)
        var latTimes = 0.0
        // 计算经度偏移几块
        if (absDiffLat - geoScope == 0.0) {
            latTimes = 1.0
        } else if (absDiffLat > geoScope / 2) {
            latTimes = ceil((absDiffLat - geoScope.toDouble() / 2) / geoScope.toDouble())
        }
        if (diffLat < 0) {
            latTimes = -latTimes
        }
        return latTimes
    }

    /**
     * 计算两个经纬度的角度，以北为0, 顺时针增加
     * @param source
     * @param target
     * @return 两位小数
     */
    fun computeAngle(source: GeoLngLatDTO, target: GeoLngLatDTO): Double {
        val y = sin(target.lng - source.lng) * cos(target.lat)
        val x =
            cos(source.lat) * sin(target.lat) - sin(source.lat) * cos(target.lat) * cos(target.lng - source.lng)
        var brng = atan2(y, x)
        brng = Math.toDegrees(brng)
        brng = if (brng > 0) {
            360 - brng
        } else if (brng == 0.0) {
            0.0
        } else {
            -brng
        }
        return BigDecimal(brng).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun formatPositionValue(lngLat: String): String {
        return try {
            BigDecimal(lngLat).setScale(6, RoundingMode.HALF_UP).toString()
        } catch (ignore: Exception) {
            lngLat
        }
    }
}