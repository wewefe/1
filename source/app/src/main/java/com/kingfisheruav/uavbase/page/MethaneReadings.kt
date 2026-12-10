package com.kingfisheruav.uavbase.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.repository.MethaneLiveFrame
import com.kingfisheruav.uavbase.repository.MethanePhase

@Composable
internal fun MethaneReadings(frame: MethaneLiveFrame?, phase: MethanePhase) {
    val methane = frame?.concentration?.takeUnless { phase == MethanePhase.WAITING_METHANE }?.toString() ?: "—"
    val light = frame?.light?.takeUnless { phase == MethanePhase.WAITING_LIGHT }?.toString() ?: "—"
    val methaneLabel = stringResource(R.string.psdkNameCh4)
    val lightLabel = stringResource(R.string.psdkLightIntensity)
    val record = frame?.record
    val distance = record?.dc?.let { "${it / 10.0} m" } ?: "—"
    val temperature = record?.temp?.let { "$it ℃" } ?: "—"
    val distanceText = "${stringResource(R.string.psdkDistance)}  $distance"
    val temperatureText = "${stringResource(R.string.psdkTemp)}  $temperature"
    val labelStyle = LocalTextStyle.current.copy(fontSize = 11.sp, lineHeight = 14.sp)
    val valueStyle = labelStyle.copy(fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()

    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 3.dp)) {
        val gap = 6.dp
        val fullWidth = constraints.maxWidth
        val available = fullWidth - with(LocalDensity.current) { gap.roundToPx() }
        val left = (available * 0.56f).toInt()
        val right = available - left
        fun fits(text: String, style: TextStyle, width: Int) =
            measurer.measure(text, style, softWrap = false).size.width <= width

        val styles = listOf(22, 20, 18).map { valueStyle.copy(fontSize = it.sp, lineHeight = (it + 4).sp) }
        val columnStyle = if (fits(methaneLabel, labelStyle, left) && fits(lightLabel, labelStyle, right)) {
            styles.firstOrNull { fits(methane, it, left) && fits(light, it, right) }
        } else null

        Column {
            if (columnStyle != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    MethaneMetric(methaneLabel, methane, "ppm·m", MethaneConcentrationColor, labelStyle, columnStyle, Modifier.weight(0.56f))
                    MethaneMetric(lightLabel, light, null, MethaneLightColor, labelStyle, columnStyle, Modifier.weight(0.44f))
                }
            } else {
                // Use the full width and allow wrapping even for the longest device reading.
                val stackedStyle = styles.firstOrNull {
                    fits(methane, it, fullWidth) && fits(light, it, fullWidth)
                } ?: styles.last()
                MethaneMetric(methaneLabel, methane, "ppm·m", MethaneConcentrationColor, labelStyle, stackedStyle)
                MethaneMetric(lightLabel, light, null, MethaneLightColor, labelStyle, stackedStyle)
            }
            HorizontalDivider(Modifier.padding(vertical = 3.dp), color = MethanePanelOutline.copy(alpha = 0.45f))
            if (fits(distanceText, labelStyle, left) && fits(temperatureText, labelStyle, right)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    Text(distanceText, Modifier.weight(0.56f), color = MethanePanelSecondary, style = labelStyle)
                    Text(temperatureText, Modifier.weight(0.44f), color = MethanePanelSecondary, style = labelStyle)
                }
            } else {
                Text(distanceText, color = MethanePanelSecondary, style = labelStyle)
                Text(temperatureText, color = MethanePanelSecondary, style = labelStyle)
            }
            record?.err?.takeIf { it != 0 }?.let { Text("err=$it", color = Color.White, style = labelStyle) }
        }
    }
}

@Composable
internal fun MethaneParameterRows(
    sections: MethaneWindowSections, scan: Int?, angle: String?, speed: String?, sensitivity: Int?
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 3.dp)) {
        HorizontalDivider(Modifier.padding(vertical = 3.dp), color = MethanePanelOutline.copy(alpha = 0.45f))
        if (sections.scan) {
            val state = when (scan) {
                1 -> stringResource(R.string.window_scan_on)
                0 -> stringResource(R.string.window_scan_off)
                else -> "—"
            }
            Text("${stringResource(R.string.window_ring_scan)}  $state", color = Color.White, fontSize = 12.sp, lineHeight = 16.sp)
            val angleText = "${stringResource(R.string.psdkScanAngle)}  ${angle?.let(::transWidgetItemName) ?: "—"}"
            val speedText = "${stringResource(R.string.wpSpeed)}  ${speed?.let(::transWidgetItemName) ?: "—"}"
            Text("$angleText    $speedText", Modifier.padding(start = 6.dp), color = MethanePanelSecondary,
                fontSize = 11.sp, lineHeight = 15.sp)
        }
        if (sections.sensitivity) {
            val level = when (sensitivity) {
                0 -> stringResource(R.string.window_sensitivity_high)
                1 -> stringResource(R.string.window_sensitivity_normal)
                else -> "—"
            }
            Text("${stringResource(R.string.psdkSenSitivity)}  $level", color = Color.White, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun MethaneMetric(
    label: String, value: String, unit: String?, color: Color,
    labelStyle: TextStyle, valueStyle: TextStyle, modifier: Modifier = Modifier
) {
    Column(modifier) {
        Text(label, color = MethanePanelSecondary, style = labelStyle)
        Text(value, color = color, style = valueStyle)
        if (unit != null) Text(unit, color = MethanePanelSecondary, style = labelStyle)
    }
}
