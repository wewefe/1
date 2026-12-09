package com.kingfisheruav.uavbase.utils

import com.tencent.bugly.crashreport.CrashReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * 统一处理非致命异常，避免异步任务直接打崩进程。
 */
fun reportNonFatal(tag: String, throwable: Throwable) {
    if (throwable is CancellationException) {
        return
    }
    AppLog.e(tag, "捕获到非致命异常", throwable)
    runCatching {
        CrashReport.postCatchedException(throwable)
    }
}

/**
 * 统一协程启动入口：
 * - 忽略取消异常
 * - 记录未捕获异常到日志和 Bugly
 */
fun CoroutineScope.safeLaunch(
    tag: String,
    context: CoroutineContext = EmptyCoroutineContext,
    block: suspend CoroutineScope.() -> Unit
): Job {
    val handler = CoroutineExceptionHandler { _, throwable ->
        reportNonFatal(tag, throwable)
    }
    return launch(context + handler) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            reportNonFatal(tag, t)
        }
    }
}

/**
 * 普通回调边界保护，避免第三方线程回调直接抛出异常。
 */
inline fun safeRun(tag: String, block: () -> Unit) {
    try {
        block()
    } catch (t: Throwable) {
        reportNonFatal(tag, t)
    }
}
