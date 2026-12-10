package com.kingfisheruav.uavbase.page

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dji.v5.manager.aircraft.payload.PayloadIndexType

internal val FlightControlGap = 6.dp
internal val FlightPanelEndInset = FlightToolWidth + FlightControlGap * 2
internal val FlightActionHeight = 40.dp
internal val MethaneConcentrationColor = Color(0xFFF46D53)
internal val MethaneLightColor = Color(0xFF62D9AB)
internal val MethanePanelSecondary = Color(0xFFBFCDD7)
internal val MethanePanelOutline = Color(0xFF7294AA)

/** Keep the bottom-right previews clear of the bottom-center DJI instrument in camera mode. */
internal class FlightPreviewLayout(width: Dp, height: Dp, private val mapIsPrimary: Boolean, hasSecondCamera: Boolean, instrument: DpSize) {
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

    fun methanePanelLayout(width: Dp, height: Dp, visible: Set<MethanePanel>, extraHeight: Dp): MethanePanelLayout {
        val restingHeight = (height - panelsBottomInset).coerceAtLeast(0.dp)
        if (mapIsPrimary) return MethanePanelLayout(width, restingHeight, visible, extraHeight)

        // Both previews are aligned to the flight view's bottom-end. Convert their footprint
        // to the panel viewport, whose end and bottom margins have already been removed.
        val end = width + FlightPanelEndInset
        val bottom = height + FlightControlGap - previewBottom
        val previews = DpRect(end - (previewWidth + FlightControlGap) * count,
            bottom - previewHeight, end - FlightControlGap, bottom)
        return MethanePanelLayout(width, height, visible, extraHeight, restingHeight, previews)
    }

    fun cameraControlsBottomInset(controlsWidth: Dp): Dp =
        if (controlsWidth + FlightControlGap <= spaceAtEnd) controlsBottomInset
        else maxOf(controlsBottomInset, instrumentHeight + FlightControlGap)
}

internal enum class MethanePanel { Readings, Chart }

internal data class MethaneWindowSections(
    val rate: Boolean = false, val scan: Boolean = false, val sensitivity: Boolean = false
) {
    val extraHeight: Dp get() = (if (rate) 54.dp else 0.dp) +
        (if (scan) 46.dp else 0.dp) + (if (sensitivity) 22.dp else 0.dp)
}

internal class MethanePanelLayout(
    width: Dp, private val height: Dp, private val visible: Set<MethanePanel>, extraHeight: Dp = 0.dp,
    private val restingHeight: Dp = height, private val previewBounds: DpRect? = null
) {
    val panelWidth = minOf(200.dp, width)
    private val maxX = width - panelWidth
    private val gap = minOf(FlightControlGap, restingHeight * 0.1f)
    private val fitsBeside = maxX >= panelWidth + gap
    private val stacked = !fitsBeside && visible.size == 2
    private val chartReserve = minOf(126.dp, restingHeight * 0.40f)
    private val readingsHeight = minOf(126.dp + extraHeight,
        if (stacked) restingHeight - gap - chartReserve else restingHeight)

    fun heightOf(panel: MethanePanel): Dp = when (panel) {
        MethanePanel.Readings -> readingsHeight
        MethanePanel.Chart -> minOf(126.dp, if (stacked) restingHeight - readingsHeight - gap else restingHeight)
    }

    private fun anchor(panel: MethanePanel, chartTop: Dp): DpOffset = when (panel) {
        MethanePanel.Readings -> DpOffset(0.dp, restingHeight - readingsHeight)
        MethanePanel.Chart -> DpOffset(0.dp, chartTop.coerceIn(0.dp, restingHeight - heightOf(panel)))
    }

    fun positions(requested: Map<MethanePanel, DpOffset>, chartTop: Dp): Map<MethanePanel, DpOffset> {
        val placed = mutableMapOf<MethanePanel, DpOffset>()
        val bottomLimit = if (visible.none { it in requested }) restingHeight else height
        for (panel in MethanePanel.entries.filter { it in visible }) {
            val at = nearest(panel, requested[panel] ?: anchor(panel, chartTop), placed, bottomLimit)
                // A centered window can block every edge after a resize. The anchors fit as a group.
                ?: return visible.associateWith {
                    if (fitsBeside && it == MethanePanel.Chart) DpOffset(panelWidth + gap, 0.dp)
                    else anchor(it, 0.dp)
                }
            placed[panel] = at
        }
        return placed
    }

    fun nearest(panel: MethanePanel, target: DpOffset, placed: Map<MethanePanel, DpOffset>,
                bottomLimit: Dp = height): DpOffset? {
        val panelHeight = heightOf(panel)
        val maxY = bottomLimit - panelHeight
        val at = DpOffset(target.x.coerceIn(0.dp, maxX), target.y.coerceIn(0.dp, maxY))
        val obstacles = buildList {
            previewBounds?.let { add(it) }
            for ((peer, pos) in placed) if (peer != panel) {
                add(DpRect(pos.x, pos.y, pos.x + panelWidth, pos.y + heightOf(peer)))
            }
        }
        // Subtracting fractional Dp heights in a different order can lose a few float ULPs.
        val clearance = (gap - 0.001.dp).coerceAtLeast(0.dp)
        fun fits(x: Dp, y: Dp) = obstacles.all { bounds ->
            x <= bounds.left - clearance - panelWidth || x >= bounds.right + clearance ||
                y <= bounds.top - clearance - panelHeight || y >= bounds.bottom + clearance
        }
        if (fits(at.x, at.y)) return at

        val xs = mutableListOf(at.x)
        val ys = mutableListOf(at.y)
        obstacles.forEach { bounds ->
            xs.addAll(listOf(bounds.left - gap - panelWidth, bounds.right + gap))
            ys.addAll(listOf(bounds.top - gap - panelHeight, bounds.bottom + gap))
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
internal fun FlightMethanePanels(showChart: Boolean, showReadings: Boolean, methanePort: PayloadIndexType?,
                                sections: MethaneWindowSections, chartTop: Dp, previews: FlightPreviewLayout) {
    var requested by remember { mutableStateOf(emptyMap<MethanePanel, DpOffset>()) }
    val visible = remember(showChart, showReadings) {
        buildSet {
            if (showChart) add(MethanePanel.Chart)
            if (showReadings) add(MethanePanel.Readings)
        }
    }
    if (visible.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val layout = previews.methanePanelLayout(maxWidth, maxHeight, visible, sections.extraHeight)
        val positions = layout.positions(requested, chartTop)
        SideEffect {
            val adjusted = positions.filter { (panel, at) -> panel in requested && requested[panel] != at }
            if (adjusted.isNotEmpty()) requested = requested + adjusted
        }
        for ((panel, at) in positions) {
            key(panel) {
                FlightFloatingPanel(at, layout.panelWidth, layout.heightOf(panel), { target ->
                    val next = layout.nearest(panel, target, positions) ?: at
                    requested = requested + positions + (panel to next)
                    next
                }) { handle ->
                    when (panel) {
                        MethanePanel.Chart -> ch4ChartBox(handle)
                        MethanePanel.Readings -> floatingWindowBox(handle, methanePort, sections)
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
    val shape = RoundedCornerShape(10.dp)
    Box(Modifier.offset(at.x, at.y).size(width, height)
        .clip(shape).background(FlightPanelColor).border(1.dp, MethanePanelOutline, shape)) {
        content(Modifier.pointerInput(width, height) {
            var from = displayed
            detectDragGestures(onDragStart = { from = displayed }) { change, delta ->
                change.consume()
                from = move(from + DpOffset(delta.x.toDp(), delta.y.toDp()))
            }
        })
    }
}
