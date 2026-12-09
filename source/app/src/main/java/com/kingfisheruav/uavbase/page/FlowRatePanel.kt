package com.kingfisheruav.uavbase.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingfisheruav.uavbase.PayloadInfoVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.MethaneFlowRate

@Composable
internal fun FlowRatePanel(dragHandle: Modifier) {
    val reading by PayloadInfoVmLocal.current.methaneFlowRate
        .collectAsStateWithLifecycle(initialValue = MethaneFlowRate.Unavailable.WAITING)
    val secondary = Color(0xFFBFCDD7)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 76.dp
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = if (compact) 2.dp else 5.dp)) {
            Row(Modifier.fillMaxWidth().then(dragHandle), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.flow_rate), color = Color.White, fontSize = 14.sp, lineHeight = 18.sp)
                Text(stringResource(R.string.flow_rate_estimate), color = secondary, fontSize = 11.sp, lineHeight = 15.sp)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                when (val value = reading) {
                    is MethaneFlowRate.Estimate -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.flow_rate_number, value.gramsPerHour),
                                Modifier.alignByBaseline(), color = Color.White, fontWeight = FontWeight.SemiBold,
                                fontSize = if (compact) 18.sp else 25.sp, lineHeight = if (compact) 21.sp else 30.sp)
                            Text("g/h", Modifier.alignByBaseline(), color = secondary, fontSize = 13.sp)
                        }
                        if (value.windSpeed < 1.0) Text(stringResource(R.string.flow_rate_low_wind, value.windSpeed),
                            color = Color(0xFFFFCF76), fontSize = 12.sp, lineHeight = 16.sp)
                    }
                    is MethaneFlowRate.Unavailable -> {
                        Text("N/A", color = Color.White, fontWeight = FontWeight.SemiBold,
                            fontSize = if (compact) 18.sp else 25.sp, lineHeight = if (compact) 21.sp else 30.sp)
                        Text(stringResource(value.message), color = secondary, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
            }
        }
    }
}
