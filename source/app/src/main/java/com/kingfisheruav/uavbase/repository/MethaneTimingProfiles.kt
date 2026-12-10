package com.kingfisheruav.uavbase.repository

import android.content.res.Resources
import com.kingfisheruav.uavbase.R
import org.xmlpull.v1.XmlPullParser

internal fun Resources.methaneTimingProfiles(): Map<Pair<String, String>, MethaneTiming> = buildMap {
    getXml(R.xml.methane_alarm_timing).use { xml ->
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.eventType != XmlPullParser.START_TAG || xml.name != "profile") continue
            fun attr(name: String) = requireNotNull(xml.getAttributeValue(null, name)) { name }
            fun millis(name: String) = attr(name).toLong().also { require(it in 0..MethanePoseHistory.RETENTION_MS) }
            val key = attr("model") to attr("firmware")
            val timing = MethaneTiming(millis("periodMs"), millis("latencyMs"), millis("jitterMs"),
                millis("maxPoseGapMs"), millis("maxPoseAgeMs"), xml.getAttributeBooleanValue(null, "syncedDeviceClock", false))
            require(timing.period > 0 && timing.jitter < timing.period && key.first.isNotBlank() && key.second.isNotBlank())
            require(put(key, timing) == null)
        }
    }
}
