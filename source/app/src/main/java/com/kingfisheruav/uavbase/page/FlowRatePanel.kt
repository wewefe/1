package com.kingfisheruav.uavbase.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.MethaneFlowRate

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FlowRateRow(reading: MethaneFlowRate) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 3.dp)) {
        HorizontalDivider(Modifier.padding(vertical = 3.dp), color = MethanePanelOutline.copy(alpha = 0.45f))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.padding(end = 4.dp)) {
                Text(stringResource(R.string.flow_rate), color = Color.White, fontSize = 12.sp, lineHeight = 15.sp)
                Text(stringResource(R.string.flow_rate_estimate), color = MethanePanelSecondary, fontSize = 10.sp, lineHeight = 13.sp)
            }
            val value = buildAnnotatedString {
                if (reading is MethaneFlowRate.Estimate) {
                    append(stringResource(R.string.flow_rate_number, reading.gramsPerHour))
                    withStyle(SpanStyle(color = MethanePanelSecondary, fontWeight = FontWeight.Normal, fontSize = 12.sp)) {
                        append(" g/h")
                    }
                } else append("N/A")
            }
            Text(value, color = Color(0xFFFFFAF2), fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 22.sp)
        }
        when (reading) {
            is MethaneFlowRate.Estimate -> if (reading.windSpeed < 1.0) {
                Text(stringResource(R.string.flow_rate_low_wind, reading.windSpeed),
                    color = Color(0xFFFFCF76), fontSize = 11.sp, lineHeight = 15.sp)
            }
            is MethaneFlowRate.Unavailable -> Text(stringResource(reading.message),
                color = MethanePanelSecondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}
