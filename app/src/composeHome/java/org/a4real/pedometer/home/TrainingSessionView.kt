/*
    Privacy Friendly Pedometer is licensed under the GPLv3.
    Copyright (C) 2017  Tobias Neidig

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program. If not, see <http://www.gnu.org/licenses/>.
*/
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.TrainingSessionHost
import kotlin.math.roundToInt

class TrainingSessionView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), TrainingSessionHost {

    private var binding by mutableStateOf<TrainingSessionHost.Binding?>(null)

    @Composable
    override fun Content() {
        val current = binding
        if (current == null) {
            val palette = homePalette()
            Box(
                modifier = Modifier.fillMaxSize().background(palette.background).padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(R.string.training_session_starting),
                    style = TextStyle(color = palette.ink, fontSize = 16.sp, textAlign = TextAlign.Center),
                )
            }
        } else {
            TrainingSessionContent(binding = current)
        }
    }

    override fun bindTrainingSession(binding: TrainingSessionHost.Binding) {
        this.binding = binding
    }
}

@Composable
private fun TrainingSessionContent(binding: TrainingSessionHost.Binding) {
    val palette = homePalette()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        DurationHeader(binding = binding, palette = palette)
        Spacer(modifier = Modifier.height(20.dp))
        SessionMetrics(binding = binding, palette = palette)
        Spacer(modifier = Modifier.height(28.dp))
        FinishButton(
            onClick = binding.actions::onFinish,
            palette = palette,
        )
    }
}

@Composable
private fun DurationHeader(
    binding: TrainingSessionHost.Binding,
    palette: HomePalette,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.ic_clock_grey600_24dp),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.accent),
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        BoxWithConstraints {
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val maxWidthPx = with(density) { maxWidth.toPx() }
            val fontScale = density.fontScale.coerceAtLeast(1f)
            val durationSize = listOf(38, 34, 30, 26)
                .map { (it / fontScale).roundToInt() }
                .firstOrNull { candidate ->
                    measurer.measure(
                        text = binding.duration,
                        style = TextStyle(
                            fontSize = candidate.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                        softWrap = false,
                    ).size.width <= maxWidthPx
                }?.sp ?: 24.sp
            BasicText(
                text = binding.duration,
                style = TextStyle(
                    color = palette.ink,
                    fontSize = durationSize,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        BasicText(
            text = stringResource(R.string.training_card_duration),
            style = TextStyle(
                color = palette.muted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionMetrics(
    binding: TrainingSessionHost.Binding,
    palette: HomePalette,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SessionMetric(
            iconRes = R.drawable.ic_directions_walk_65black_30dp,
            value = binding.steps,
            unit = stringResource(R.string.steps),
            palette = palette,
        )
        SessionMetric(
            iconRes = R.drawable.ic_transfer_within_a_station_65black_30px,
            value = binding.distanceValue,
            unit = binding.distanceUnit,
            palette = palette,
        )
        SessionMetric(
            iconRes = R.drawable.ic_fire_65black_40dp,
            value = binding.caloriesValue,
            unit = binding.caloriesUnit,
            palette = palette,
        )
        SessionMetric(
            iconRes = R.drawable.ic_directions_run,
            value = binding.velocityValue,
            unit = binding.velocityUnit,
            palette = palette,
        )
    }
}

@Composable
private fun SessionMetric(
    iconRes: Int,
    value: String,
    unit: String,
    palette: HomePalette,
) {
    Column(
        modifier = Modifier
            .widthIn(min = 140.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.accent),
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))
        BasicText(
            text = value,
            style = TextStyle(
                color = palette.ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
        Spacer(modifier = Modifier.height(2.dp))
        BasicText(
            text = unit,
            style = TextStyle(
                color = palette.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

@Composable
private fun FinishButton(
    onClick: () -> Unit,
    palette: HomePalette,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.accent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = stringResource(R.string.training_stop_button),
            style = TextStyle(
                color = palette.onAccent,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}
