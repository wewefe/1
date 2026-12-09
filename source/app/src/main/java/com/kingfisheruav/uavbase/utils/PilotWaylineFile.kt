package com.kingfisheruav.uavbase.utils

import android.content.Context
import android.util.Log
import android.util.Xml
import com.dji.wpmzsdk.common.data.KMZInfo
import com.dji.wpmzsdk.manager.WPMZManager
import com.kingfisheruav.uavbase.BuildConfig
import com.kingfisheruav.uavbase.R
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

/** Reads the template directly because the SDK's Template model omits Pilot 2 template types. */
fun pilotTemplateType(file: File): String? = ZipFile(file).use { zip ->
    val entry = zip.getEntry("wpmz/template.kml") ?: return@use null
    zip.getInputStream(entry).use read@{ input ->
        val parser = Xml.newPullParser()
        parser.setInput(input, null)
        var folderDepth = -1
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when {
                    parser.name == "Folder" && parser.depth == 3 -> folderDepth = parser.depth
                    folderDepth == 3 && parser.depth == 4 && parser.name == "templateType" ->
                        return@read parser.nextText().trim().ifEmpty { null }
                }
                XmlPullParser.END_TAG -> if (parser.depth == folderDepth) folderDepth = -1
            }
        }
        null
    }
}

data class PilotWaylineFile(val info: KMZInfo, val templateType: String?, val sha256: String)

internal fun Context.waylineLibraryError(error: UnsatisfiedLinkError): String {
    Log.e("WaylineImport", "WPMZ ${BuildConfig.WPMZ_VERSION} JNI linkage failed", error)
    return getString(R.string.waylineLibraryUnavailable)
}

fun inspectPilotWayline(file: File): PilotWaylineFile {
    ZipFile(file).use { require(it.getEntry("wpmz/waylines.wpml") != null) }
    val info = WPMZManager.getInstance().getKMZInfo(file.absolutePath)
    val execution = info.waylineWaylinesParseInfo
    require(execution.error.value.value() == 0 && execution.waylines.isNotEmpty())
    require(execution.waylines.all { line ->
        !line.waypoints.isNullOrEmpty() && line.waypoints.all { point ->
            val location = point.location
            location != null && location.latitude in -90.0..90.0 && location.longitude in -180.0..180.0
        }
    })
    return PilotWaylineFile(info, pilotTemplateType(file), file.inputStream().use { it.sha256() })
}

internal fun InputStream.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var count = read(buffer)
    while (count != -1) {
        digest.update(buffer, 0, count)
        count = read(buffer)
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
