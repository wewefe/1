package com.kingfisheruav.uavbase.page

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val FlightOrange = Color(0xFFFF901F)
internal val FlightPanelColor = Color(0xEC101D28)
internal val FlightToolWidth = 54.dp

internal fun Modifier.flightButtonShade() = drawWithCache {
    val radius = size.minDimension / 2f
    val brush = Brush.radialGradient(
        0f to Color(0xF0101922), 0.42f to Color(0xE0101922),
        0.75f to Color(0x84101922), 1f to Color.Transparent,
        radius = radius.coerceAtLeast(1f)
    )
    onDrawBehind { drawCircle(brush, radius) }
}

@Composable
internal fun FlightToolButton(
    label: String,
    @DrawableRes icon: Int,
    active: Boolean = false,
    enabled: Boolean = true,
    originalIconColors: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Column(
        Modifier.size(FlightToolWidth, FlightActionHeight).flightButtonShade()
            .clickable(interactionSource = interaction, indication = null, enabled = enabled,
                role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(if (originalIconColors) 27.dp else 21.dp),
            tint = when {
                pressed -> FlightOrange
                originalIconColors -> Color.Unspecified
                active -> FlightOrange
                enabled -> Color.White
                else -> Color.LightGray
            })
        Text(label, color = if (enabled) Color.White else Color.LightGray,
            fontSize = 10.sp, lineHeight = 11.sp, maxLines = 2, textAlign = TextAlign.Center)
    }
}
