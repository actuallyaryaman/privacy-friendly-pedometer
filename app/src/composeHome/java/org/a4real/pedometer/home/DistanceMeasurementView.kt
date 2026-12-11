package org.a4real.pedometer.home

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.DistanceMeasurementHost
import kotlin.math.roundToInt

class DistanceMeasurementView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), DistanceMeasurementHost {

    private var binding by mutableStateOf<DistanceMeasurementHost.Binding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            DistanceMeasurementContent(binding = current)
        }
    }

    override fun bindDistanceMeasurement(binding: DistanceMeasurementHost.Binding) {
        this.binding = binding
    }
}

@Composable
private fun DistanceMeasurementContent(binding: DistanceMeasurementHost.Binding) {
    val palette = homePalette()
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val scrollState = rememberScrollState()
    val showStop = binding.measuring || binding.starting
    val statusText = when {
        binding.starting -> stringResource(R.string.distance_measurement_starting)
        binding.measuring && binding.detectorConnected ->
            stringResource(R.string.distance_measurement_measuring)
        binding.measuring ->
            stringResource(R.string.distance_measurement_measuring_saved_only)
        else -> stringResource(R.string.distance_measurement_idle)
    }
    val unitTextStyle = TextStyle(
        color = palette.muted,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
    )
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val availableHeight = maxHeight
        val valueFontSize = remember(binding.distanceValue, binding.distanceUnit, maxWidth, density, measurer) {
            val fontScale = density.fontScale.coerceAtLeast(1f)
            val unitWidth = measurer.measure(
                text = binding.distanceUnit.orEmpty(),
                style = unitTextStyle,
                maxLines = 1,
                softWrap = false,
            ).size.width
            val reservedPx = with(density) { 34.dp.toPx() } + unitWidth
            val availablePx = with(density) { maxWidth.toPx() - 28.dp.toPx() }
            listOf(40, 36, 32, 28, 24)
                .map { (it / fontScale).roundToInt() }
                .firstOrNull { candidate ->
                    measurer.measure(
                        text = binding.distanceValue.orEmpty(),
                        style = TextStyle(
                            fontSize = candidate.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                        softWrap = false,
                    ).size.width + reservedPx <= availablePx
                }?.sp ?: 22.sp
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(if (showStop) palette.accent else palette.muted, CircleShape),
                )
                Spacer(modifier = Modifier.width(6.dp))
                BasicText(
                    text = statusText,
                    style = TextStyle(
                        color = if (showStop) palette.accent else palette.muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp,
                    ),
                )
            }
            Spacer(modifier = Modifier.height((availableHeight * 0.20f).coerceIn(20.dp, 180.dp)))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription =
                            "${binding.distanceValue.orEmpty()} ${binding.distanceUnit.orEmpty()}"
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_transfer_within_a_station_65black_30px),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(palette.muted),
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                BasicText(
                    text = binding.distanceValue.orEmpty(),
                    style = TextStyle(
                        color = palette.ink,
                        fontSize = valueFontSize,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(modifier = Modifier.width(4.dp))
                BasicText(
                    text = binding.distanceUnit.orEmpty(),
                    style = unitTextStyle,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(modifier = Modifier.height((availableHeight * 0.18f).coerceIn(20.dp, 150.dp)))
            if (showStop) {
                DistanceActionButton(
                    label = stringResource(R.string.distance_measurement_stop_button),
                    palette = palette,
                    onClick = binding.actions::onStopClicked,
                )
            } else {
                DistanceActionButton(
                    label = stringResource(R.string.distance_measurement_start_button),
                    palette = palette,
                    onClick = binding.actions::onStartClicked,
                )
            }
        }
    }
}

@Composable
private fun DistanceActionButton(
    label: String,
    palette: HomePalette,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.accent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = palette.onAccent,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            ),
        )
    }
}
