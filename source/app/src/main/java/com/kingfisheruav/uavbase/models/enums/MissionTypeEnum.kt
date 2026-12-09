package com.kingfisheruav.uavbase.models.enums

import java.util.Locale

enum class MissionTypeEnum {
    POINT{
        override fun getKey(): String {
            return "point"
        }
        override fun getLabel(): String {
            return "航点飞行"
        }
        override fun getLabelTransLate(locale: Locale?): String{
            if (locale?.language == Locale.SIMPLIFIED_CHINESE.language) {
                return "航点飞行"
            } else {
                return "Waypoint Route"
            }

        }
    },
    AREA{
        override fun getKey(): String {
            return "area"
        }
        override fun getLabel(): String{
            return "面状航线"
        }
        override fun getLabelTransLate(locale: Locale?): String{
            if (locale?.language == Locale.SIMPLIFIED_CHINESE.language) {
                return "面状航线"
            } else {
                return "Area Route"
            }
        }
    },
    ;
    abstract fun getLabelTransLate(locale: Locale?): String

    abstract fun getLabel(): String

    abstract fun getKey():String
    companion object {
        // 根据字符串 key 获取枚举实例
        fun fromKey(key: String): MissionTypeEnum? {
            return values().find { it.getKey() == key }
        }

        // 根据字符串 label 获取枚举实例
        fun fromLabel(label: String): MissionTypeEnum? {
            return values().find { it.getLabel() == label }
        }
    }

}