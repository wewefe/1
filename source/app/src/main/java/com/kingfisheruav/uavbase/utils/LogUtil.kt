package com.kingfisheruav.uavbase.utils

import android.content.Context
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

object LogUtil {
    private const val MAX_FILE_BYTES = 2L * 1024 * 1024
    private const val RETENTION_MS = 7L * 24 * 60 * 60 * 1000
    private val dropped = AtomicInteger()
    private data class Entry(val time: Long, val uptime: Long, val message: String)

    @Volatile private var queue: Channel<Entry>? = null

    @Synchronized
    fun init(context: Context) {
        if (queue != null) return
        val app = context.applicationContext
        val entries = Channel<Entry>(512)
        queue = entries
        CoroutineScope(Dispatchers.IO).launch {
            val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
            val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.ROOT)
            var lastCleanup = ""
            for (first in entries) {
                val batch = mutableListOf(first)
                repeat(63) { entries.tryReceive().getOrNull()?.let(batch::add) }
                try {
                    val directory = File(app.getExternalFilesDir(null) ?: app.filesDir, ConstantUtil.DEVICE_LOG_DIR)
                    if (!directory.isDirectory && !directory.mkdirs()) {
                        throw IOException("Cannot create diagnostics directory")
                    }
                    val today = dayFormat.format(Date())
                    if (lastCleanup != today) {
                        val cutoff = System.currentTimeMillis() - RETENTION_MS
                        directory.listFiles()?.filter {
                            it.name.matches(Regex("""\d{4}-\d{2}-\d{2}(\.previous)?\.log""")) &&
                                it.lastModified() < cutoff
                        }?.forEach { it.delete() }
                        lastCleanup = today
                    }
                    val droppedCount = dropped.getAndSet(0)
                    for ((day, records) in batch.groupBy { dayFormat.format(Date(it.time)) }) {
                        val content = buildString {
                            if (droppedCount > 0) appendLine("$day diagnostic_queue_dropped=$droppedCount")
                            for (entry in records) {
                                appendLine("${timeFormat.format(Date(entry.time))} elapsed_ms=${entry.uptime} ${entry.message}")
                            }
                        }.toByteArray(Charsets.UTF_8)
                        val file = File(directory, "$day.log")
                        if (file.length() + content.size > MAX_FILE_BYTES && file.exists()) {
                            val previous = File(directory, "$day.previous.log")
                            if ((previous.exists() && !previous.delete()) || !file.renameTo(previous)) {
                                throw IOException("Cannot rotate diagnostics log")
                            }
                        }
                        file.appendBytes(content)
                    }
                } catch (error: Exception) {
                    Log.w("LogUtil", "Unable to write diagnostics", error)
                }
            }
        }
    }

    fun recordLog(message: String) {
        val entries = queue ?: return
        val line = message.take(2048).replace('\r', ' ').replace('\n', ' ')
        if (entries.trySend(Entry(System.currentTimeMillis(), SystemClock.elapsedRealtime(), line)).isFailure) {
            dropped.incrementAndGet()
        }
    }
}
