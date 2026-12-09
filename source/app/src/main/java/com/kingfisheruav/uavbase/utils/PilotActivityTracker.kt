package com.kingfisheruav.uavbase.utils

/**
 * Pilot 浮窗返回插件页面时使用的当前页面记录器。
 */
class PilotActivityTracker(
    private val defaultActivityClassName: String
) {
    @Volatile
    var currentActivityClassName: String = defaultActivityClassName
        private set

    @Synchronized
    fun markActivityResumed(activityClassName: String?) {
        currentActivityClassName = activityClassName
            ?.takeIf { it.isNotBlank() }
            ?: defaultActivityClassName
    }
}
