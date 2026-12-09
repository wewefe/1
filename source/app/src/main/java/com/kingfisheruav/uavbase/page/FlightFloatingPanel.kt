package com.kingfisheruav.uavbase.page

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

internal val FlightControlGap = 6.dp
internal val FlightActionHeight = 40.dp

/** Keep the bottom-right previews clear of the bottom-center DJI instrument in camera mode. */
internal class FlightPreviewLayout(width: Dp, height: Dp, mapIsPrimary: Boolean, hasSecondCamera: Boolean, instrument: DpSize) {
    private val count = if (hasSecondCamera) 2 else 1
    private val mapOnly = !mapIsPrimary && !hasSecondCamera
    private val availableWidth = if (mapIsPrimary) width / 4 else width * 0.29f
    private val widthPerPreview = (availableWidth / count - FlightControlGap).coerceAtLeast(0.dp)

    private val preferredWidth = if (mapOnly) minOf(224.dp, widthPerPreview)
        else minOf(206.dp, widthPerPreview, height * 0.22f * (154f / 92f))
    val instrumentHeight = if (mapIsPrimary) 0.dp else instrument.height
    private val spaceAtEnd = (width - instrument.width) / 2
    private val besideInstrument = (spaceAtEnd - FlightControlGap) / count - FlightControlGap
    private val stackAbove = !mapIsPrimary && besideInstrument < minOf(FlightActionHeight, preferredWidth)
    val previewBottom = FlightControlGap + if (stackAbove) instrumentHeight else 0.dp
    val previewWidth = if (mapIsPrimary || stackAbove) preferredWidth else minOf(preferredWidth, besideInstrument)
    val previewHeight = if (mapOnly) (minOf(66.dp, height * 0.18f) - FlightControlGap).coerceAtLeast(0.dp)
        else previewWidth * (92f / 154f)
    val controlsBottomInset = previewBottom + previewHeight + FlightControlGap
    val panelsBottomInset = if (mapIsPrimary) controlsBottomInset
        else maxOf(instrumentHeight, previewBottom + previewHeight)

    fun cameraControlsBottomInset(controlsWidth: Dp): Dp =
        if (controlsWidth + FlightControlGap <= spaceAtEnd) controlsBottomInset
        else maxOf(controlsBottomInset, instrumentHeight + FlightControlGap)
}

internal enum class MethanePanel { Readings, Chart, FlowRate }

/** The chart, readings and flow-rate windows share the space between the flight controls. */
internal class MethanePanelLayout(
    width: Dp, private val height: Dp, private val visible: Set<MethanePanel>
) {
    val panelWidth = minOf(200.dp, width)
    private val maxX = width - panelWidth
    private val gap = minOf(FlightControlGap, height * 0.1f)
    private val fitsBeside = maxX >= panelWidth + gap
    private val flowHeight = minOf(90.dp, if (fitsBeside || visible.size == 1) height else height * 0.36f)
    private val otherHeight = if (MethanePanel.FlowRate in visible && !fitsBeside)
        (height - flowHeight - gap).coerceAtLeast(0.dp) else height
    private val readingsHeight = minOf(126.dp, otherHeight * 0.37f)

    fun heightOf(panel: MethanePanel): Dp = when (panel) {
        MethanePanel.FlowRate -> flowHeight
        MethanePanel.Readings -> readingsHeight
        MethanePanel.Chart -> minOf(126.dp, if (MethanePanel.Readings in visible)
            (otherHeight - readingsHeight - gap).coerceAtLeast(0.dp) else otherHeight)
    }

    private fun anchor(panel: MethanePanel, chartTop: Dp): DpOffset = when (panel) {
        MethanePanel.Readings -> DpOffset(0.dp, height - readingsHeight)
        MethanePanel.Chart -> DpOffset(0.dp, chartTop)
        MethanePanel.FlowRate -> when {
            fitsBeside && visible.size > 1 -> DpOffset(panelWidth + gap, height - flowHeight)
            MethanePanel.Readings in visible -> DpOffset(0.dp, height - readingsHeight - gap - flowHeight)
            else -> DpOffset(0.dp, height - flowHeight)
        }
    }

    fun positions(requested: Map<MethanePanel, DpOffset>, chartTop: Dp): Map<MethanePanel, DpOffset> {
        val placed = mutableMapOf<MethanePanel, DpOffset>()
        for (panel in MethanePanel.entries.filter { it in visible }) {
            val at = nearest(panel, requested[panel] ?: anchor(panel, chartTop), placed)
                // A centered window can block every edge after a resize. The anchors fit as a group.
                ?: return visible.associateWith { anchor(it, 0.dp) }
            placed[panel] = at
        }
        return placed
    }

    fun nearest(panel: MethanePanel, target: DpOffset, placed: Map<MethanePanel, DpOffset>): DpOffset? {
        val panelHeight = heightOf(panel)
        val maxY = height - panelHeight
        val at = DpOffset(target.x.coerceIn(0.dp, maxX), target.y.coerceIn(0.dp, maxY))
        val peers = placed - panel
        // Subtracting fractional Dp heights in a different order can lose a few float ULPs.
        val clearance = (gap - 0.001.dp).coerceAtLeast(0.dp)
        fun fits(x: Dp, y: Dp) = peers.all { (peer, pos) ->
            x <= pos.x - clearance - panelWidth || x >= pos.x + panelWidth + clearance ||
                y <= pos.y - clearance - panelHeight || y >= pos.y + heightOf(peer) + clearance
        }
        if (fits(at.x, at.y)) return at

        val xs = mutableListOf(at.x)
        val ys = mutableListOf(at.y)
        peers.forEach { (peer, pos) ->
            xs.addAll(listOf(pos.x - gap - panelWidth, pos.x + panelWidth + gap))
            ys.addAll(listOf(pos.y - gap - panelHeight, pos.y + heightOf(peer) + gap))
        }
        return xs.filter { it in 0.dp..maxX }.flatMap { x ->
            ys.filter { it in 0.dp..maxY && fits(x, it) }.map { y -> DpOffset(x, y) }
        }.minByOrNull { point ->
            val dx = (point.x - at.x).value
            val dy = (point.y - at.y).value
            dx * dx + dy * dy
        }
    }
}

@Composable
internal fun FlightMethanePanels(showChart: Boolean, showReadings: Boolean, showFlowRate: Boolean, chartTop: Dp) {
    var requested by remember { mutableStateOf(emptyMap<MethanePanel, DpOffset>()) }
    val visible = remember(showChart, showReadings, showFlowRate) {
        buildSet {
            if (showChart) add(MethanePanel.Chart)
            if (showReadings) add(MethanePanel.Readings)
            if (showFlowRate) add(MethanePanel.FlowRate)
        }
    }
    if (visible.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val layout = MethanePanelLayout(maxWidth, maxHeight, visible)
        val positions = layout.positions(requested, chartTop)
        for ((panel, at) in positions) {
            key(panel) {
                FlightFloatingPanel(at, layout.panelWidth, layout.heightOf(panel), { target ->
                    val next = layout.nearest(panel, target, positions) ?: at
                    requested = requested + positions + (panel to next)
                    next
                }) { handle ->
                    when (panel) {
                        MethanePanel.Chart -> ch4ChartBox(handle)
                        MethanePanel.Readings -> floatingWindowBox(handle)
                        MethanePanel.FlowRate -> FlowRatePanel(handle)
                    }
                }
            }
        }
    }
}

@Composable
private fun FlightFloatingPanel(
    at: DpOffset, width: Dp, height: Dp,
    onMove: (DpOffset) -> DpOffset, content: @Composable (Modifier) -> Unit
) {
    val displayed by rememberUpdatedState(at)
    val move by rememberUpdatedState(onMove)
    Box(Modifier.offset(at.x, at.y).size(width, height)
        .clip(RoundedCornerShape(10.dp)).background(FlightPanelColor)) {
        content(Modifier.pointerInput(width, height) {
            var from = displayed
            detectDragGestures(onDragStart = { from = displayed }) { change, delta ->
                change.consume()
                from = move(from + DpOffset(delta.x.toDp(), delta.y.toDp()))
            }
        })
    }
}
