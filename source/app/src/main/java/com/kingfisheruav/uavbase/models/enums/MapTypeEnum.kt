package com.kingfisheruav.uavbase.models.enums

enum class MapTypeEnum {
    AMAP{
        override fun getLabel(): String {
            return "高德地图"
        }
    },
    MapTiler{
        override fun getLabel(): String{
            return "MapTiler"
        }
    },
    MAPBOX{
        override fun getLabel(): String {
            return "Mapbox"
        }
    },
    ;

    abstract fun getLabel(): String
}