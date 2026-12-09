package com.kingfisheruav.uavbase.db

import androidx.room.TypeConverter
import com.google.gson.reflect.TypeToken
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.tencent.bugly.crashreport.CrashReport
import java.util.Date

class DateConverter {
    @TypeConverter
    fun fromDate(date: Date?): Long? {
        return date?.time
    }

    @TypeConverter
    fun toDate(timestamp: Long?): Date? {
        return timestamp?.let { Date(it) }
    }

    @TypeConverter
    fun fromFloatList(data: List<Float>?):String? {
        return data?.let{
            try {
                return GsonSingleton.gson.toJson(it)
            } catch (e:Exception) {
                CrashReport.postCatchedException(e)
                return null
            }
        }
    }

    @TypeConverter
    fun fromStringList(data: List<String>?):String? {
        return data?.let{
            try {
                return GsonSingleton.gson.toJson(it)
            } catch (e:Exception) {
                CrashReport.postCatchedException(e)
                return null
            }
        }
    }

    @TypeConverter
    fun toFloatList(data: String?):List<Float>? {
        return data?.let{
            try {
                return GsonSingleton.gson.fromJson(it, object : TypeToken<List<Float>>() {}.type)
            } catch (e:Exception) {
                CrashReport.postCatchedException(e)
                return null
            }
        }
    }
    @TypeConverter
    fun toStringList(data: String?):List<String>? {
        return data?.let{
            try {
                return GsonSingleton.gson.fromJson(it, object : TypeToken<List<String>>() {}.type)
            } catch (e:Exception) {
                CrashReport.postCatchedException(e)
                return null
            }
        }
    }

}