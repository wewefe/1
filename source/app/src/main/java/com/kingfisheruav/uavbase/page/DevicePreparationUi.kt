package com.kingfisheruav.uavbase.page

import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingfisheruav.uavbase.R

internal val PreparationBackground = Color(0xFF09121A)
internal val PreparationPanel = Color(0xFF101D28)
internal val PreparationBorder = Color(0xFF587080)
internal val PreparationMuted = Color(0xFFB0C0CA)
internal val PreparationConnected = Color(0xFF49D482)
private val PreparationAccent = Color(0xFF37CDDA)
private val PanelShape = RoundedCornerShape(6.dp)

internal fun Modifier.preparationPanel() =
    clip(PanelShape).background(PreparationPanel).border(1.dp, PreparationBorder, PanelShape)

@Composable
internal fun PreparationHeader(connection: @Composable () -> Unit, settings: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val resources = LocalContext.current.resources
        val logo = remember(resources) {
            // A 375 × 150 decode covers the header even at xxxhdpi.
            BitmapFactory.decodeResource(resources, R.drawable.logo, BitmapFactory.Options().apply {
                inScaled = false
                inSampleSize = 8
            }).asImageBitmap()
        }
        Image(bitmap = logo, contentDescription = "BLV", modifier = Modifier.size(90.dp, 36.dp))
        Spacer(Modifier.width(1.dp).height(16.dp).background(PreparationBorder))
        Text(stringResource(R.string.preparation_title), Modifier.weight(1f), color = PreparationMuted, fontSize = 14.sp)
        connection()
        settings()
    }
    HorizontalDivider(color = PreparationBorder.copy(alpha = .55f))
}

@Composable
internal fun PreparationStatus(text: String, color: Color, modifier: Modifier = Modifier, textColor: Color = Color.White) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Spacer(Modifier.size(8.dp).background(color, CircleShape))
        Text(text, color = textColor, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
internal fun PreparationPanelHeader(@DrawableRes icon: Int, title: String, status: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(painterResource(icon), null, Modifier.size(21.dp), tint = Color.White)
        Text(title, Modifier.weight(1f), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        status()
    }
    HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = PreparationBorder)
}

@Composable
internal fun AircraftPortrait(
    @DrawableRes image: Int, model: String, serial: String, modifier: Modifier = Modifier,
    pairing: @Composable () -> Unit
) {
    Column(modifier.background(Brush.verticalGradient(listOf(PreparationPanel, Color(0xFF172935))))) {
        if (model.isNotBlank() || serial.isNotBlank()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (model.isNotBlank()) Text(model, color = PreparationMuted, fontSize = 12.sp)
                if (serial.isNotBlank()) Text("SN  $serial", color = PreparationMuted, fontSize = 11.sp)
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val grid = PreparationBorder.copy(alpha = .15f)
                val horizon = size.height * .72f
                for (i in -5..5) {
                    drawLine(grid, Offset(size.width * (.5f + i * .08f), horizon),
                        Offset(size.width * (.5f + i * .24f), size.height))
                }
                for (fraction in listOf(.74f, .80f, .89f, .99f)) {
                    drawLine(grid, Offset(0f, size.height * fraction), Offset(size.width, size.height * fraction))
                }
            }
            Image(painterResource(image), stringResource(R.string.preparation_aircraft),
                Modifier.fillMaxSize().padding(horizontal = 8.dp))
        }
        pairing()
    }
}

@Composable
internal fun PreparationField(label: String, value: String, imeAction: ImeAction, onChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(4.dp)
    Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = Color.White, fontSize = 13.sp, lineHeight = 16.sp)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
            cursorBrush = SolidColor(PreparationAccent),
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = label },
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 34.dp).background(PreparationBackground, shape)
                        .border(1.dp, if (focused) PreparationAccent else PreparationBorder, shape)
                        .padding(horizontal = 9.dp, vertical = 5.dp), contentAlignment = Alignment.CenterStart
                ) { inner() }
            }
        )
    }
}

@Composable
internal fun MainPageActionButton(
    text: String, modifier: Modifier = Modifier, enabled: Boolean = true, showArrow: Boolean = false,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 36.dp),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, if (enabled) PreparationBorder else PreparationBorder.copy(alpha = .55f)),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF203444), contentColor = Color.White,
            disabledContainerColor = Color(0xFF14232E), disabledContentColor = PreparationMuted.copy(alpha = .65f)
        ), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Text(text, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
        if (showArrow) {
            Spacer(Modifier.width(10.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(17.dp))
        }
    }
}

@Composable
internal fun PreparationFooter(version: String, appUpdate: Boolean, payloadUpdate: Boolean, canEnter: Boolean,
                              openUpdates: (String) -> Unit, enter: () -> Unit) {
    HorizontalDivider(color = PreparationBorder.copy(alpha = .55f))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.commonVersion) + " " + version, Modifier.clickable { openUpdates("appUpdatePage") }
                .padding(vertical = 8.dp), color = PreparationMuted, fontSize = 12.sp)
            if (appUpdate || payloadUpdate) {
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(if (appUpdate) R.string.mainPageAppHasNewVersion else R.string.mainPagePayloadHasNewVersion),
                    Modifier.clickable { openUpdates(if (appUpdate) "appUpdatePage" else "appUpdatePage/payload") }
                        .padding(vertical = 8.dp), color = FlightOrange, fontSize = 12.sp
                )
            }
        }
        MainPageActionButton(stringResource(R.string.mainPageEntryFlight),
            Modifier.fillMaxWidth(.30f), enabled = canEnter, showArrow = true, onClick = enter)
    }
}
