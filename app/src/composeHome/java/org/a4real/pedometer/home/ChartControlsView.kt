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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.models.ActivityDayChart
import org.a4real.pedometer.ui.ChartControlsHost
import org.a4real.pedometer.utils.UnitHelper

class ChartControlsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), ChartControlsHost {

    private var binding by mutableStateOf<ChartControlsHost.Binding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            ChartControlsContent(binding = current)
        }
    }

    override fun bindChartControls(binding: ChartControlsHost.Binding) {
        this.binding = binding
    }
}

private data class ChartPalette(
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val track: Color,
)

@Composable
private fun chartPalette(): ChartPalette {
    val context = LocalContext.current
    val dark = remember(context) { isDarkChartHostTheme(context) }
    return if (dark) {
        ChartPalette(
            surface = colorResource(R.color.steps_trail_dark_surface),
            ink = colorResource(R.color.steps_trail_dark_ink),
            muted = colorResource(R.color.steps_trail_dark_muted),
            accent = colorResource(R.color.steps_trail_dark_accent),
            track = colorResource(R.color.steps_trail_dark_track),
        )
    } else {
        ChartPalette(
            surface = colorResource(R.color.steps_trail_surface),
            ink = colorResource(R.color.steps_trail_ink),
            muted = colorResource(R.color.steps_trail_muted),
            accent = colorResource(R.color.steps_trail_accent),
            track = colorResource(R.color.steps_trail_track),
        )
    }
}

private fun isDarkChartHostTheme(context: Context): Boolean {
    val typed = context.obtainStyledAttributes(intArrayOf(android.R.attr.colorBackground))
    val background = try {
        typed.getColor(0, android.graphics.Color.WHITE)
    } finally {
        typed.recycle()
    }
    val luminance = (
            0.299 * android.graphics.Color.red(background) +
                    0.587 * android.graphics.Color.green(background) +
                    0.114 * android.graphics.Color.blue(background)
            ) / 255.0
    return luminance < 0.5
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartControlsContent(binding: ChartControlsHost.Binding) {
    val palette = chartPalette()
    val context = LocalContext.current
    val selected = binding.displayedDataType ?: ActivityDayChart.DataType.STEPS
    val distanceUnit = remember(context) { UnitHelper.usersLengthDescriptionShort(context) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    ) {
        BasicText(
            text = binding.title.orEmpty(),
            style = TextStyle(
                color = palette.ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
            ),
        )
        Spacer(modifier = Modifier.height(4.dp))
        BasicText(
            text = stringResource(R.string.activity_chart_summary_subtitle),
            style = TextStyle(
                color = palette.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
            ),
        )
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricChip(
                label = stringResource(R.string.action_steps),
                unit = null,
                selected = selected == ActivityDayChart.DataType.STEPS,
                palette = palette,
                onClick = { binding.actions.onDataTypeClicked(ActivityDayChart.DataType.STEPS) },
            )
            MetricChip(
                label = stringResource(R.string.action_distance),
                unit = distanceUnit,
                selected = selected == ActivityDayChart.DataType.DISTANCE,
                palette = palette,
                onClick = { binding.actions.onDataTypeClicked(ActivityDayChart.DataType.DISTANCE) },
            )
            MetricChip(
                label = stringResource(R.string.action_calories),
                unit = null,
                selected = selected == ActivityDayChart.DataType.CALORIES,
                palette = palette,
                onClick = { binding.actions.onDataTypeClicked(ActivityDayChart.DataType.CALORIES) },
            )
        }
    }
}

@Composable
private fun MetricChip(
    label: String,
    unit: String?,
    selected: Boolean,
    palette: ChartPalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) palette.accent else palette.track.copy(alpha = 0.35f))
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = if (selected) palette.surface else palette.ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
        unit?.let {
            Spacer(modifier = Modifier.width(3.dp))
            BasicText(
                text = it,
                style = TextStyle(
                    color = if (selected) palette.surface.copy(alpha = 0.8f) else palette.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}
