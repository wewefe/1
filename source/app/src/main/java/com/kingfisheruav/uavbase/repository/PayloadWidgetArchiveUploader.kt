package com.kingfisheruav.uavbase.repository

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.services.MqttManager
import com.kingfisheruav.uavbase.utils.AppLog
import dagger.hilt.android.qualifiers.ApplicationContext
import dji.sdk.keyvalue.value.payload.WidgetType
import dji.v5.manager.aircraft.payload.PayloadIndexType
import dji.v5.manager.aircraft.payload.data.PayloadWidgetInfo
import dji.v5.manager.aircraft.payload.widget.PayloadWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.LinkedHashMap
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/** Builds the airport widget archive and uploads it once per App process for each payload position. */
@Singleton
class PayloadWidgetArchiveUploader @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val flightRepository: FlightRepository,
    private val mediaRepository: MediaRepository,
    private val mqttManager: MqttManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var uploadInProgress = false
    private var pendingUpload: PendingWidgetUpload? = null
    // Deliberately process-local: every App restart must publish the current widget archive once.
    private val uploadedPayloads = mutableSetOf<String>()

    /**
     * A flight-controller disconnect also represents a new aircraft connection cycle.  The PSDK
     * may reboot independently of the RC App, so do not keep the previous cycle's upload marks.
     */
    fun resetUploadState() {
        synchronized(lock) {
            uploadedPayloads.clear()
        }
    }

    fun scheduleUpload(payloadIndex: PayloadIndexType, widgetInfo: PayloadWidgetInfo) {
        // PayloadCenter can emit an UNKNOWN slot during discovery. Never let that transient
        // callback consume this process's one successful archive upload.
        if (!isSupportedPayloadPosition(payloadIndex) || !hasWidgets(widgetInfo)) {
            return
        }
        synchronized(lock) {
            if (uploadInProgress) {
                pendingUpload = PendingWidgetUpload(payloadIndex, widgetInfo)
                return
            }
            uploadInProgress = true
        }
        scope.launch {
            var archiveFile: File? = null
            try {
                val rawAircraftSn = awaitValue { flightRepository.aircraftSn.value.takeIf { it.isNotBlank() } } ?: return@launch
                val gatewaySn = awaitValue { mqttManager.currentGatewaySn()?.takeIf { it.isNotBlank() } } ?: return@launch
                val redefinedAircraftSn = "RC_${rawAircraftSn.replace("\u0000", "").trim()}"
                val uploadKey = widgetUploadKey(redefinedAircraftSn, payloadIndex)
                if (synchronized(lock) { uploadedPayloads.contains(uploadKey) }) return@launch
                val archive = buildArchive(redefinedAircraftSn, widgetInfo)
                archiveFile = archive.file
                val objectKey = mediaRepository.uploadPsdkWidgetArchive(gatewaySn, archive.file) ?: return@launch

                mqttManager.reportPsdkUiResourceUploadResult(
                    gatewaySn,
                    mapOf(
                        "object_key" to objectKey,
                        "psdk_index" to payloadPosition(payloadIndex),
                        "result" to 0,
                        "size" to archive.file.length()
                    )
                )
                synchronized(lock) { uploadedPayloads.add(uploadKey) }
            } catch (e: Exception) {
                AppLog.e(TAG, "build or upload widget archive failed index=$payloadIndex", e)
            } finally {
                archiveFile?.delete()
                val pending = synchronized(lock) {
                    uploadInProgress = false
                    pendingUpload.also { pendingUpload = null }
                }
                pending?.let { scheduleUpload(it.payloadIndex, it.widgetInfo) }
            }
        }
    }

    private suspend fun awaitValue(value: () -> String?): String? {
        repeat(30) {
            value()?.let { return it }
            delay(1_000L)
        }
        return null
    }

    private fun buildArchive(aircraftSn: String, widgetInfo: PayloadWidgetInfo): WidgetArchive {
        val fileName = "${sanitizeFilePart(aircraftSn)}_${SimpleDateFormat(DATE_PATTERN, Locale.US).format(Date())}_widget"
        val archive = File(context.cacheDir, fileName)
        if (archive.exists() && !archive.delete()) error("Cannot replace widget archive ${archive.absolutePath}")

        val iconFiles = LinkedHashMap<String, File>()
        val json = buildWidgetJson(widgetInfo, iconFiles)
        val jsonBytes = GsonSingleton.gson.toJson(json).toByteArray(StandardCharsets.UTF_8)
        ZipOutputStream(FileOutputStream(archive)).use { zip ->
            LANGUAGE_DIRECTORIES.forEach { language ->
                writeZipEntry(zip, "widget/$language/widget_config.json", jsonBytes)
                iconFiles.forEach { (iconFileName, sourceFile) ->
                    writeZipFile(zip, "widget/$language/$iconFileName", sourceFile)
                }
            }
        }
        check(archive.isFile && archive.length() > 0L) { "Widget archive is empty" }
        return WidgetArchive(archive)
    }

    private fun widgetUploadKey(aircraftSn: String, payloadIndex: PayloadIndexType): String {
        return "${sanitizeFilePart(aircraftSn)}_${payloadPosition(payloadIndex)}"
    }

    private fun buildWidgetJson(widgetInfo: PayloadWidgetInfo, iconFiles: MutableMap<String, File>): JsonObject = JsonObject().apply {
        add("version", JsonObject().apply {
            addProperty("major", 1)
            addProperty("minor", 0)
        })
        add("main_interface", JsonObject().apply {
            add("floating_window", JsonObject().apply {
                addProperty("is_enable", widgetInfo.floatingWindowWidget?.isEnabled == true)
            })
            // MSDK exposes no raw speaker configuration in PayloadWidgetInfo; preserve the
            // airport schema with the same disabled defaults as the reference package.
            add("speaker", JsonObject().apply {
                addProperty("is_enable_tts", false)
                addProperty("is_enable_voice", false)
            })
            add("widget_list", widgetArray(widgetInfo.mainInterfaceWidgetList, iconFiles))
        })
        add("config_interface", JsonObject().apply {
            add("text_input_box", JsonObject().apply {
                addProperty("widget_name", "Text")
                addProperty("placeholder_text", "Please input a message")
                addProperty("is_enable", false)
            })
            add("widget_list", widgetArray(widgetInfo.configInterfaceWidgetList, iconFiles))
        })
    }

    private fun widgetArray(widgets: List<PayloadWidget>?, iconFiles: MutableMap<String, File>): JsonArray = JsonArray().apply {
        widgets.orEmpty().forEach { add(widgetJson(it, iconFiles)) }
    }

    private fun widgetJson(widget: PayloadWidget, iconFiles: MutableMap<String, File>): JsonObject {
        val type = widget.widgetType
        return JsonObject().apply {
            addProperty("widget_index", widget.widgetIndex)
            addProperty("widget_type", type.toArchiveType())
            addProperty("widget_name", widget.widgetName.orEmpty())
            iconFileSet(widget, iconFiles)?.let { add("icon_file_set", it) }
            widget.customizeRCButtonsConfig?.let { config ->
                add("customize_rc_buttons_config", JsonObject().apply {
                    addProperty("is_enable", config.isEnable == true)
                    config.mappingConfigDisplayOrder?.let { addProperty("mapping_config_display_order", it) }
                    config.buttonValueStepLength?.let { addProperty("button_value_step_length", it) }
                })
            }
            if (type == WidgetType.LIST) {
                add("list_item", JsonArray().apply {
                    widget.subItemsList.orEmpty().filterNotNull().forEach { subItem ->
                        add(JsonObject().apply { addProperty("item_name", subItem.subItemsName.orEmpty()) })
                    }
                })
            }
            if (type == WidgetType.INPUT) addProperty("int_input_box_hint", widget.hintMessage.orEmpty())
        }
    }

    private fun iconFileSet(widget: PayloadWidget, iconFiles: MutableMap<String, File>): JsonObject? {
        val paths = widget.iconFilePath ?: return null
        val selected = registerIcon(paths.selectedIconPath, iconFiles) ?: return null
        val unselected = registerIcon(paths.unSelectedIconPath, iconFiles) ?: return null
        return JsonObject().apply {
            addProperty("icon_file_name_selected", selected)
            addProperty("icon_file_name_unselected", unselected)
        }
    }

    private fun registerIcon(path: String?, iconFiles: MutableMap<String, File>): String? {
        val source = path?.takeIf { it.isNotBlank() }?.let(::File)
            ?.takeIf { it.isFile && it.length() > 0L } ?: return null
        val existing = iconFiles[source.name]
        if (existing != null && existing.canonicalPath != source.canonicalPath) {
            error("Widget icons have the same filename but different paths: ${source.name}")
        }
        iconFiles[source.name] = source
        return source.name
    }

    private fun writeZipEntry(zip: ZipOutputStream, path: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun writeZipFile(zip: ZipOutputStream, path: String, file: File) {
        zip.putNextEntry(ZipEntry(path))
        FileInputStream(file).use { it.copyTo(zip) }
        zip.closeEntry()
    }

    private fun WidgetType?.toArchiveType(): String = when (this) {
        WidgetType.RANGE -> "scale"
        WidgetType.INPUT -> "int_input_box"
        null -> "button"
        else -> name.lowercase(Locale.US)
    }

    private fun sanitizeFilePart(value: String): String = value.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun hasWidgets(widgetInfo: PayloadWidgetInfo): Boolean {
        return !widgetInfo.mainInterfaceWidgetList.isNullOrEmpty()
            || !widgetInfo.configInterfaceWidgetList.isNullOrEmpty()
    }

    private fun isSupportedPayloadPosition(payloadIndex: PayloadIndexType): Boolean = when (payloadIndex) {
        PayloadIndexType.LEFT_OR_MAIN,
        PayloadIndexType.RIGHT,
        PayloadIndexType.UP,
        PayloadIndexType.EXTERNAL -> true
        else -> false
    }

    private fun payloadPosition(payloadIndex: PayloadIndexType): Int = when (payloadIndex) {
        PayloadIndexType.LEFT_OR_MAIN -> 0
        PayloadIndexType.RIGHT -> 1
        PayloadIndexType.UP -> 2
        PayloadIndexType.EXTERNAL -> 3
        else -> -1
    }

    private companion object {
        const val TAG = "PayloadWidgetArchiveUploader"
        const val DATE_PATTERN = "yyyy_MM_dd_HH_mm_ss"
        val LANGUAGE_DIRECTORIES = listOf("cn", "en")
    }

    private data class WidgetArchive(val file: File)
    private data class PendingWidgetUpload(
        val payloadIndex: PayloadIndexType,
        val widgetInfo: PayloadWidgetInfo
    )
}
