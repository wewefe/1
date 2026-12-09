package com.kingfisheruav.uavbase.utils

/**
 * 可重启运行时状态保护。
 *
 * 用于区分“监听已经启动”和“运行时已经启动”，避免重复注册监听，
 * 同时允许上滑清理后在同一进程内重新启动。
 */
class RestartableRuntimeState {
    private var runtimeStarted = false
    private var listenerStarted = false

    @Synchronized
    fun markRuntimeStarted(): Boolean {
        if (runtimeStarted) {
            return false
        }
        runtimeStarted = true
        return true
    }

    @Synchronized
    fun markRuntimeStopped() {
        runtimeStarted = false
        listenerStarted = false
    }

    @Synchronized
    fun markListenerStarted(): Boolean {
        if (listenerStarted) {
            return false
        }
        listenerStarted = true
        return true
    }

    @Synchronized
    fun markListenerStopped() {
        listenerStarted = false
    }
}
