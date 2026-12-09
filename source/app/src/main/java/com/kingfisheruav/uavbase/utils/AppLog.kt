package com.kingfisheruav.uavbase.utils

import android.util.Log
import com.kingfisheruav.uavbase.BuildConfig

/**
 * 自定义日志工具， 判断是否debug环境。来显示日志
 */
object AppLog {
    // 根据 BuildConfig.DEBUG 控制日志开关

    val APP_IS_DEBUG = BuildConfig.DEBUG

    private val ENABLE_LOG: Boolean = BuildConfig.DEBUG

    init {
       Log.d("BuildCheck", "BuildConfig.DEBUG = ${BuildConfig.DEBUG}")
    }

    fun d(tag: String?, msg: String) {
        if (ENABLE_LOG) Log.d(tag, msg)
    }

    fun i(tag: String?, msg: String) {
        if (ENABLE_LOG) Log.i(tag, msg)
    }

    fun e(tag: String?, msg: String,throwable: Throwable? = null) {
        if (ENABLE_LOG) {
            if (throwable != null) {
                Log.e(tag, msg, throwable)
            } else {
                Log.e(tag, msg)
            }
        }
    }

    fun w(tag: String?, msg: String,throwable: Throwable? = null) {
        if (ENABLE_LOG) {
            if (throwable != null) {
                Log.w(tag, msg, throwable)
            } else {
                Log.w(tag, msg)
            }
        }
    }
}