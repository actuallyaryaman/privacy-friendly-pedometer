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
import android.view.View
import android.widget.PopupMenu
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.a4real.pedometer.R
import org.a4real.pedometer.compose.TrailProgress
import org.a4real.pedometer.ui.StepsTrailHost
import org.a4real.pedometer.utils.UnitHelper
import java.text.NumberFormat
import kotlin.math.roundToInt

class StepsTrailView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), StepsTrailHost {

    private var binding by mutableStateOf<StepsTrailHost.Binding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            StepsTrailContent(anchor = this, binding = current)
        }
    }

    override fun bindStepsTrail(binding: StepsTrailHost.Binding) {
        this.binding = binding
    }
}

private data class StepsTrailPalette(
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val track: Color,
)

@Composable
private fun stepsTrailPalette(): StepsTrailPalette {
    val context = LocalContext.current
    val dark = remember(context) { isDarkHostTheme(context) }
    return if (dark) {
        StepsTrailPalette(
            surface = colorResource(R.color.steps_trail_dark_surface),
            ink = colorResource(R.color.steps_trail_dark_ink),
            muted = colorResource(R.color.steps_trail_dark_muted),
            accent = colorResource(R.color.steps_trail_dark_accent),
            track = colorResource(R.color.steps_trail_dark_track),
        )
    } else {
        StepsTrailPalette(
            surface = colorResource(R.color.steps_trail_surface),
            ink = colorResource(R.color.steps_trail_ink),
            muted = colorResource(R.color.steps_trail_muted),
            accent = colorResource(R.color.steps_trail_accent),
            track = colorResource(R.color.steps_trail_track),
        )
    }
}

private fun isDarkHostTheme(context: Context): Boolean {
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

@Composable
private fun StepsTrailContent(
    anchor: View,
    binding: StepsTrailHost.Binding,
) {
    val palette = stepsTrailPalette()
    val numbers = remember { NumberFormat.getIntegerInstance() }
    val steps = binding.steps.coerceAtLeast(0)
    val goal = binding.goal
    val safeGoal = goal?.coerceAtLeast(0)
    val fraction = if (safeGoal != null && safeGoal > 0) steps.toFloat() / safeGoal else 0f
    val percent = (fraction * 100f).roundToInt()
    val goalText = when {
        safeGoal == null -> stringResource(R.string.report_period_total_steps)
        safeGoal > 0 -> stringResource(R.string.steps_trail_goal, numbers.format(safeGoal.toLong()))
        else -> stringResource(R.string.steps_trail_no_goal)
    }
    val progressDescription = if (safeGoal != null && safeGoal > 0) {
        stringResource(
            R.string.steps_trail_progress_description,
            numbers.format(steps.toLong()),
            numbers.format(safeGoal.toLong()),
            percent,
        )
    } else {
        stringResource(R.string.steps_trail_no_goal)
    }
    val countText = numbers.format(steps.toLong())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    ) {
        SummaryHeader(anchor = anchor, binding = binding, palette = palette)
        Spacer(modifier = Modifier.height(12.dp))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val maxWidthPx = with(density) { maxWidth.toPx() }
            val fontScale = density.fontScale.coerceAtLeast(1f)
            val countSize = listOf(56, 52, 48, 44, 40)
                .map { (it / fontScale).roundToInt() }
                .firstOrNull { candidate ->
                    measurer.measure(
                        text = countText,
                        style = TextStyle(
                            fontSize = candidate.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-1.5).sp,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    ).size.width <= maxWidthPx
                }?.sp ?: 36.sp
            BasicText(
                text = countText,
                style = TextStyle(
                    color = palette.ink,
                    fontSize = countSize,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    letterSpacing = (-1.5).sp,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        BasicText(
            text = goalText,
            style = TextStyle(
                color = palette.muted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
            ),
        )
        if (goal != null) {
            Spacer(modifier = Modifier.height(8.dp))
            TrailProgress(
                goalSteps = safeGoal ?: 0,
                fraction = fraction,
                accent = palette.accent,
                track = palette.track,
                progressDescription = progressDescription,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        MetricsRow(binding = binding, palette = palette)
    }
}

@Composable
private fun SummaryHeader(
    anchor: View,
    binding: StepsTrailHost.Binding,
    palette: StepsTrailPalette,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrailActionButton(
            iconRes = R.drawable.ic_chevron_left_black_24dp,
            label = stringResource(R.string.a11y_prev),
            enabled = binding.hasPrevious,
            tint = palette.ink,
            onClick = binding.actions::onPreviousClicked,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { binding.actions.onDateClicked() }
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.Center,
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
            BasicText(
                text = stringResource(R.string.activity_summary_subtitle),
                style = TextStyle(
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp,
                ),
            )
        }
        TrailActionButton(
            iconRes = R.drawable.ic_chevron_right_black_24dp,
            label = stringResource(R.string.a11y_next),
            enabled = binding.hasNext,
            tint = palette.ink,
            onClick = binding.actions::onNextClicked,
        )
        OverflowMenu(
            anchor = anchor,
            actions = binding.actions,
            palette = palette,
        )
    }
}

@Composable
private fun TrailActionButton(
    iconRes: Int,
    label: String,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(
                if (enabled) tint else tint.copy(alpha = 0.38f),
            ),
            modifier = Modifier.size(24.dp),
        )
    }
}

private data class MenuEntry(
    val id: Int,
    val title: String,
    val checkable: Boolean,
    val checked: Boolean,
)

@Composable
private fun OverflowMenu(
    anchor: View,
    actions: StepsTrailHost.Actions,
    palette: StepsTrailPalette,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var entries by remember { mutableStateOf<List<MenuEntry>>(emptyList()) }
    var expanded by remember { mutableStateOf(false) }
    Box {
        TrailActionButton(
            iconRes = R.drawable.ic_more_vert_black_24dp,
            label = stringResource(R.string.a11y_walking_modes),
            enabled = true,
            tint = palette.ink,
            onClick = {
                val popup = PopupMenu(context, anchor)
                actions.inflateWalkingModeMenu(popup.menu)
                entries = (0 until popup.menu.size()).map { index ->
                    val item = popup.menu.getItem(index)
                    MenuEntry(
                        id = item.itemId,
                        title = item.title?.toString().orEmpty(),
                        checkable = item.isCheckable,
                        checked = item.isChecked,
                    )
                }
                expanded = true
            },
        )
        if (expanded) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, with(density) { 48.dp.roundToPx() }),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true),
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 200.dp, max = 300.dp)
                        .shadow(8.dp, RoundedCornerShape(12.dp))
                        .background(palette.surface, RoundedCornerShape(12.dp))
                        .border(1.dp, palette.track, RoundedCornerShape(12.dp))
                        .padding(vertical = 8.dp),
                ) {
                    entries.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) {
                                    expanded = false
                                    actions.onWalkingModeClicked(entry.id)
                                }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BasicText(
                                text = entry.title,
                                style = TextStyle(
                                    color = if (entry.checked) palette.accent else palette.ink,
                                    fontSize = 16.sp,
                                    fontWeight = if (entry.checked) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            if (entry.checkable && entry.checked) {
                                BasicText(
                                    text = "\u2713",
                                    style = TextStyle(
                                        color = palette.accent,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetricsRow(
    binding: StepsTrailHost.Binding,
    palette: StepsTrailPalette,
) {
    val context = LocalContext.current
    val distance = UnitHelper.formatKilometers(
        UnitHelper.metersToKilometers(binding.distanceMeters),
        context,
    )
    val calories = UnitHelper.formatCalories(binding.calories.toDouble(), context)
    val speedText = binding.speedMetersPerSecond?.let { speed ->
        UnitHelper.formatKilometersPerHour(
            UnitHelper.metersPerSecondToKilometersPerHour(speed.toDouble()),
            context,
        )
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MetricItem(
            iconRes = R.drawable.ic_transfer_within_a_station_65black_30px,
            value = distance.value,
            unit = distance.unit,
            palette = palette,
        )
        MetricItem(
            iconRes = R.drawable.ic_fire_65black_40dp,
            value = calories.value,
            unit = calories.unit,
            palette = palette,
        )
        speedText?.let { text ->
            MetricItem(
                iconRes = R.drawable.ic_directions_run,
                value = text,
                unit = null,
                palette = palette,
            )
        }
    }
}

@Composable
private fun MetricItem(
    iconRes: Int,
    value: String,
    unit: String?,
    palette: StepsTrailPalette,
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
        unit?.let {
            Spacer(modifier = Modifier.width(2.dp))
            BasicText(
                text = it,
                style = TextStyle(
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}
