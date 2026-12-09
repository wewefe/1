package dji.v5.ux.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import dji.v5.ux.mapkit.core.models.DJILatLng

/**
 * 共享数据管理类
 */
@SuppressLint("StaticFieldLeak")
object SharedPreferencesManager {
    private const val PREF_NAME = "zk_application"
    // 遥控器最后位置
    private const val LAST_RC_LAT = "last_rc_lat"
    private const val LAST_RC_LON = "last_rc_lon"
    // 飞行器最后位置
    private const val LAST_AIRCRAFT_LAT = "last_aircraft_lat"
    private const val LAST_AIRCRAFT_LON = "last_aircraft_lon"




    // 共享数据自定义字段前缀
    private const val SHARE_PREFIX = "shared_"

//    private lateinit var context: Context

    private lateinit var sharedPreferences: SharedPreferences


    fun init(context: Context) {
//        SharedPreferencesManager.context = context
        sharedPreferences = context.getSharedPreferences(PREF_NAME,Context.MODE_PRIVATE)
    }

    fun contains(key:String?):Boolean {
        if (key.isNullOrBlank()) {
            return false
        }
        return sharedPreferences.contains(SHARE_PREFIX+key)
    }

    fun setStringData(key:String, value:String) {
        sharedPreferences.edit().putString(SHARE_PREFIX+key, value).apply()
    }

    fun removeKey(key:String) {
        sharedPreferences.edit().remove(SHARE_PREFIX+key).apply()
    }

    fun getStringData(key:String):String? {
        return sharedPreferences.getString(SHARE_PREFIX+key, null)
    }

    fun setIntData(key:String, value:Int) {
        sharedPreferences.edit().putInt(SHARE_PREFIX+key, value).apply()
    }

    fun getIntData(key:String, defValue:Int):Int {
        return sharedPreferences.getInt(SHARE_PREFIX+key, defValue)
    }


    fun setBooleanData(key:String, value:Boolean) {
        sharedPreferences.edit().putBoolean(SHARE_PREFIX+key, value).apply()
    }

    fun getBooleanData(key:String, defValue:Boolean):Boolean {
        return sharedPreferences.getBoolean(SHARE_PREFIX+key, defValue)
    }

    fun setRcLastLocation(location:DJILatLng) {
        sharedPreferences.edit().putString(LAST_RC_LAT, location.latitude.toString()).apply()
        sharedPreferences.edit().putString(LAST_RC_LON, location.longitude.toString()).apply()
    }

    fun setAircraftLastLocation(location:DJILatLng) {
        sharedPreferences.edit().putString(LAST_AIRCRAFT_LAT, location.latitude.toString()).apply()
        sharedPreferences.edit().putString(LAST_AIRCRAFT_LON, location.longitude.toString()).apply()
    }

    fun getRcLastLocation():DJILatLng? {
        try {
            val rcLat = sharedPreferences.getString(LAST_RC_LAT, null)
            val rcLon = sharedPreferences.getString(LAST_RC_LON, null)
            return DJILatLng(rcLat!!.toDouble(), rcLon!!.toDouble())
        } catch (e:Exception) {
            return null
        }
    }

    fun getAircraftLastLocation():DJILatLng? {
        try {
            val aircraftLat = sharedPreferences.getString(LAST_AIRCRAFT_LAT, null)
            val aircraftLon = sharedPreferences.getString(LAST_AIRCRAFT_LON, null)
            return DJILatLng(aircraftLat!!.toDouble(), aircraftLon!!.toDouble())
        } catch (e:Exception) {
            return null
        }
    }
}