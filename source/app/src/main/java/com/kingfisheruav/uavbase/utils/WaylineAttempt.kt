package com.kingfisheruav.uavbase.utils

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.kingfisheruav.uavbase.BuildConfig
import dji.sampleV5.modulecommon.models.MSDKInfoModel
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.ProductKey
import dji.sdk.keyvalue.key.RemoteControllerKey
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.ZipFile

/** One local flight-check upload. SDK callbacks retain this instance even if the user retries. */
internal class WaylineAttempt private constructor(val missionName: String, private val write: (String) -> Unit) {
    val id = UUID.randomUUID().toString()
    private val beganAt = System.nanoTime()
    @Volatile var startRequested = false
        private set

    fun record(event: String, details: String) {
        val sinceUploadClickMs = (System.nanoTime() - beganAt) / 1_000_000
        write("$event attemptId=$id sinceUploadClickMs=$sinceUploadClickMs $details")
    }

    fun recordStart(name: String) {
        startRequested = true
        record("wayline_start_request", "overload=nameOnly startMissionName=$name ids=not_sent")
    }

    fun preview(ids: List<Int>?): String =
        "dispatch=false startMissionName=$missionName A=nameOnly A_ids=not_sent " +
            "B=nameAndIds B_ids=$ids B_available=${!ids.isNullOrEmpty()}"

    fun finished(reason: String) {
        if (current.compareAndSet(this, null)) record("wayline_context_end", "reason=$reason")
    }

    companion object {
        // DJI state callbacks have no task identifier. This is observation context only.
        private val current = AtomicReference<WaylineAttempt?>()
        val active: WaylineAttempt? get() = current.get()

        fun begin(name: String, write: (String) -> Unit = LogUtil::recordLog): WaylineAttempt {
            val attempt = WaylineAttempt(name, write)
            current.getAndSet(attempt)?.record("wayline_context_end", "reason=replaced")
            return attempt
        }
    }
}

internal fun IDJIError.waylineDetails() =
    "errorType=${errorType()} errorCode=${errorCode()} innerCode=${innerCode()} " +
        "description=${description()} hint=${hint()}"

// An optional diagnostic may be unavailable on a particular SDK / remote combination.
internal inline fun <T> WaylineAttempt.readDiagnostic(field: String, read: () -> T): T? =
    try {
        read()
    } catch (e: Exception) {
        record("wayline_diagnostic_error", "field=$field error=$e")
        null
    } catch (e: LinkageError) {
        record("wayline_diagnostic_error", "field=$field error=$e")
        null
    }

internal fun WaylineAttempt.recordFiles(source: File?, upload: File) {
    fun fingerprint(label: String, file: File?): String {
        val sha = readDiagnostic("${label}Sha256") { file?.inputStream()?.use { it.sha256() } }
        val wpml = readDiagnostic("${label}WpmlSha256") {
            file ?: return@readDiagnostic null
            ZipFile(file).use { zip ->
                val entry = zip.getEntry("wpmz/waylines.wpml") ?: return@use null
                zip.getInputStream(entry).use { it.sha256() }
            }
        }
        return "file=${file?.name} bytes=${file?.length()} sha256=$sha wpmlSha256=$wpml"
    }
    val original = fingerprint("source", source)
    record("wayline_source_file", original)
    record("wayline_upload_file", if (source == upload) original else fingerprint("upload", upload))
}

internal fun WaylineAttempt.recordEnvironment(context: Context) {
    val sdk = MSDKInfoModel()
    val rcTag = readDiagnostic("rcTag") {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?.takeIf { it.isNotBlank() }?.byteInputStream()?.use { it.sha256().take(16) }
    }
    val appUpdatedAt = readDiagnostic("appUpdatedAt") {
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
    }
    val pilot = readDiagnostic("pilotVersion") {
        context.packageManager.getPackageInfo("com.dji.industry.pilot", 0).versionName
    }
    val aircraftFw = readDiagnostic("aircraftFirmware") {
        KeyManager.getInstance().getValue(KeyTools.createKey(ProductKey.KeyFirmwareVersion))
    }
    val fcFw = readDiagnostic("fcFirmware") {
        KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyFirmwareVersion))
    }
    val rcFw = readDiagnostic("rcFirmware") {
        KeyManager.getInstance().getValue(KeyTools.createKey(RemoteControllerKey.KeyFirmwareVersion))
    }
    record("wayline_environment",
        "package=${BuildConfig.APPLICATION_ID} app=${BuildConfig.VERSION_NAME} versionCode=${BuildConfig.VERSION_CODE} " +
            "variant=${BuildConfig.BUILD_TYPE} appUpdatedAtMs=$appUpdatedAt " +
            "msdk=${readDiagnostic("msdk") { sdk.getSDKVersion() }} msdkBuild=${readDiagnostic("msdkBuild") { sdk.getBuildVersion() }} " +
            "wpmz=${BuildConfig.WPMZ_VERSION} pilot=$pilot rcModel=${Build.MODEL} rcTag=$rcTag " +
            "aircraftFirmware=$aircraftFw fcFirmware=$fcFw rcFirmware=$rcFw")
}
