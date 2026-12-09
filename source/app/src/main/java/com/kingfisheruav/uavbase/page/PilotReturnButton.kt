package com.kingfisheruav.uavbase.page

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingfisheruav.uavbase.R

@Composable
internal fun PilotReturnButton(onClick: () -> Unit) {
    var xFraction by rememberSaveable { mutableFloatStateOf(0.64f) }
    var yFraction by rememberSaveable { mutableFloatStateOf(0.012f) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = minOf(88.dp, maxWidth)
        val height = minOf(36.dp, maxHeight)
        val travelX = maxWidth - width
        val travelY = maxHeight - height
        val shape = RoundedCornerShape(18.dp)
        Box(
            Modifier.offset(travelX * xFraction, travelY * yFraction)
                .size(width, height)
                .clip(shape)
                .background(FlightPanelColor)
                .border(1.dp, Color.White.copy(alpha = 0.55f), shape)
                .pointerInput(travelX, travelY) {
                    detectDragGestures { change, delta ->
                        change.consume()
                        if (travelX > 0.dp) xFraction = (xFraction + delta.x / travelX.toPx()).coerceIn(0f, 1f)
                        if (travelY > 0.dp) yFraction = (yFraction + delta.y / travelY.toPx()).coerceIn(0f, 1f)
                    }
                }
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.return_to_pilot), color = Color.White, fontSize = 12.sp, maxLines = 1)
        }
    }
}
