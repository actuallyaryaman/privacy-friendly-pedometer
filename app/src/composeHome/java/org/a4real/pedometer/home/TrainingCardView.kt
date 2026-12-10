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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.TrainingCardHost
import java.text.NumberFormat
import kotlin.math.roundToInt

class TrainingCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), TrainingCardHost {

    private var binding by mutableStateOf<TrainingCardHost.Binding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            TrainingCardContent(binding = current)
        }
    }

    override fun bindTrainingCard(binding: TrainingCardHost.Binding) {
        this.binding = binding
    }
}

private data class TrainingCardPalette(
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val track: Color,
)

@Composable
private fun trainingCardPalette(): TrainingCardPalette {
    return TrainingCardPalette(
        surface = colorResource(R.color.shell_toolbar_background),
        ink = colorResource(R.color.shell_toolbar_ink),
        muted = colorResource(R.color.shell_toolbar_muted),
        accent = colorResource(R.color.shell_toolbar_moss),
        track = colorResource(R.color.shell_toolbar_track),
    )
}

@Composable
private fun TrainingCardContent(binding: TrainingCardHost.Binding) {
    val palette = trainingCardPalette()
    val shape = RoundedCornerShape(16.dp)
    val expandLabel = stringResource(
        if (binding.expanded) R.string.training_card_a11y_collapse else R.string.training_card_a11y_expand,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .shadow(if (binding.expanded) 4.dp else 1.dp, shape)
            .background(palette.surface, shape)
            .border(
                width = 1.dp,
                color = if (binding.expanded) {
                    palette.accent.copy(alpha = 0.55f)
                } else {
                    palette.track.copy(alpha = 0.7f)
                },
                shape = shape,
            )
            .clickable(role = Role.Button, onClickLabel = expandLabel) {
                binding.actions.onCardClicked()
            }
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                BasicText(
                    text = binding.title.orEmpty(),
                    style = TextStyle(
                        color = palette.ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp,
                    ),
                )
                if (binding.expanded && binding.dateText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    BasicText(
                        text = binding.dateText,
                        style = TextStyle(
                            color = palette.muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.2.sp,
                        ),
                    )
                }
            }
            if (binding.expanded) {
                Spacer(modifier = Modifier.width(8.dp))
                TrainingCardMenuButton(
                    label = stringResource(R.string.training_card_a11y_menu),
                    tint = palette.ink,
                    onClick = binding.actions::onMenuClicked,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        TrainingCardMetrics(
            palette = palette,
            binding = binding,
            includeCalories = binding.expanded,
        )

        if (binding.expanded) {
            if (!binding.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                BasicText(
                    text = binding.description,
                    style = TextStyle(
                        color = palette.ink,
                        fontSize = 14.sp,
                    ),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            TrainingCardFeeling(feeling = binding.feeling, palette = palette)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainingCardMetrics(
    palette: TrainingCardPalette,
    binding: TrainingCardHost.Binding,
    includeCalories: Boolean,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TrainingCardMetric(
            iconRes = R.drawable.ic_directions_walk_65black_30dp,
            value = binding.stepsText,
            unit = stringResource(R.string.steps),
            palette = palette,
        )
        TrainingCardMetric(
            iconRes = R.drawable.ic_transfer_within_a_station_65black_30px,
            value = binding.distanceValue,
            unit = binding.distanceUnit,
            palette = palette,
        )
        if (includeCalories) {
            TrainingCardMetric(
                iconRes = R.drawable.ic_fire_65black_40dp,
                value = binding.caloriesValue,
                unit = binding.caloriesUnit,
                palette = palette,
            )
        }
        TrainingCardMetric(
            iconRes = R.drawable.ic_clock_grey600_24dp,
            value = binding.durationText,
            unit = stringResource(R.string.training_card_duration),
            palette = palette,
        )
    }
}

@Composable
private fun TrainingCardMetric(
    iconRes: Int,
    value: String,
    unit: String?,
    palette: TrainingCardPalette,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.muted),
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        BasicText(
            text = value,
            style = TextStyle(
                color = palette.ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
        )
        if (!unit.isNullOrEmpty()) {
            Spacer(modifier = Modifier.width(2.dp))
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
}

@Composable
private fun TrainingCardMenuButton(
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_more_vert_black_24dp),
            contentDescription = null,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun TrainingCardFeeling(
    feeling: Float,
    palette: TrainingCardPalette,
) {
    val bounded = feeling.coerceIn(0f, 5f)
    val filled = bounded.roundToInt().coerceIn(0, 5)
    val numberFormat = remember {
        NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }
    }
    val label = stringResource(R.string.training_card_a11y_feeling, numberFormat.format(bounded.toDouble()))
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(5) { index ->
            BasicText(
                text = if (index < filled) "\u2605" else "\u2606",
                style = TextStyle(
                    color = if (index < filled) palette.accent else palette.track,
                    fontSize = 16.sp,
                ),
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        BasicText(
            text = numberFormat.format(bounded.toDouble()),
            style = TextStyle(
                color = palette.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}
