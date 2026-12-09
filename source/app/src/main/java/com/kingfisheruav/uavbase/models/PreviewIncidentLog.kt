package com.kingfisheruav.uavbase.models

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.kingfisheruav.uavbase.BuildConfig
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.LogUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.product.ProductType

internal data class PreviewPolicy(val enhanced: Boolean, val automatic: Boolean, val pilotReplay: Boolean) {
    companion object {
        fun supports(product: ProductType?) = product == ProductType.DJI_MATRICE_400 &&
            BuildConfig.PREVIEW_SDK_ARTIFACT == "com.dji:dji-sdk-v5-aircraft:5.21.0"
    }
    fun manages(product: ProductType?, camera: ComponentIndexType?) = enhanced && supports(product) &&
        (camera == ComponentIndexType.PORT_1 || camera == ComponentIndexType.FPV)
}

/** Only preview metadata is eligible for export. Business and device logs share the rolling writer. */
internal class PreviewIncidentLog(private val context: Context) {
    private val prefs = context.getSharedPreferences("video_preview", Context.MODE_PRIVATE)
    private val settings = MutableStateFlow(PreviewPolicy(prefs.getBoolean("enhanced", true),
        prefs.getBoolean("automatic", BuildConfig.PREVIEW_AUTO_RECOVERY), prefs.getBoolean("pilotReplay", true)))
    val policy = settings.asStateFlow()
    private val run = UUID.randomUUID().toString().take(8)
    private val latest = ArrayDeque<String>()
    private var sequence = 0L
    private val prefix = "video_preview "
    private val pilotVersion = try {
        context.packageManager.getPackageInfo("com.dji.industry.pilot", 0).versionName.orEmpty()
    } catch (_: android.content.pm.PackageManager.NameNotFoundException) { "unknown" }
      catch (_: SecurityException) { "unknown" }

    fun configure(value: PreviewPolicy) {
        prefs.edit().putBoolean("enhanced", value.enhanced).putBoolean("automatic", value.automatic)
            .putBoolean("pilotReplay", value.pilotReplay).apply()
        settings.value = value
        record("policy=$value")
    }

    fun record(message: String) {
        val entry = synchronized(latest) {
            val line = "${prefix}run=$run seq=${++sequence} uptimeMs=${SystemClock.elapsedRealtime()} $message"
            if (latest.size >= 100) latest.removeFirst()
            latest.addLast(line)
            line
        }
        LogUtil.recordLog(entry)
    }

    fun summary(): String = synchronized(latest) { latest.takeLast(8).joinToString("\n") }

    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val directory = File(context.getExternalFilesDir(null) ?: context.filesDir, ConstantUtil.DEVICE_LOG_DIR)
        val files = directory.listFiles().orEmpty().filter { it.extension == "log" }.sortedBy { it.lastModified() }
        context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { out ->
            val pending = synchronized(latest) { latest.toMutableSet() }
            out.appendLine("App=${BuildConfig.VERSION_NAME} SDK=${BuildConfig.PREVIEW_SDK_ARTIFACT} Pilot=$pilotVersion")
            files.forEach { file ->
                file.useLines { lines ->
                    lines.forEach { line ->
                        val message = line.substringAfter(" elapsed_ms=", "").substringAfter(' ', "")
                        if (message.startsWith(prefix)) {
                            pending.remove(message)
                            out.appendLine(line)
                        }
                    }
                }
            }
            // Also include the latest samples if the asynchronous log writer has not flushed yet.
            pending.forEach { out.appendLine(it) }
        } ?: throw IOException("Unable to open preview report")
    }
}
