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
package org.a4real.pedometer.preview

import org.a4real.pedometer.R
import org.a4real.pedometer.compose.TrailProgress
import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TodayScreen(
    state: TodayUiState,
    onDaySelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTodayPalette.current
    val locale = Locale.getDefault()
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val fullDate = remember(locale) { SimpleDateFormat("EEEE d MMMM", locale) }
    val shortDay = remember(locale) { SimpleDateFormat("EEE", locale) }
    val selected = state.days.first { it.epochMillis == state.selectedDayEpochMillis }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            val contentWidth = maxWidth.coerceAtMost(560.dp)
            val trailHeight = minOf(
                (contentWidth * 0.42f).coerceIn(128.dp, 200.dp),
                (maxHeight - 460.dp).coerceAtLeast(96.dp),
            )
            val chartHeight = (contentWidth * 0.42f).coerceIn(112.dp, 168.dp)

            Column(
                modifier = Modifier
                    .align(if (maxWidth >= 600.dp) Alignment.Center else Alignment.TopCenter)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                TotalBlock(
                    state = state,
                    width = contentWidth,
                    trailHeight = trailHeight,
                    numbers = numbers,
                )
                Spacer(modifier = Modifier.height(24.dp))
                SummaryRow(summary = state.summary)
                Spacer(modifier = Modifier.height(28.dp))
                DetailBlock(
                    days = state.days,
                    selected = selected,
                    shortDay = shortDay,
                    fullDate = fullDate,
                    numbers = numbers,
                    chartHeight = chartHeight,
                    onDaySelected = onDaySelected,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun TotalBlock(
    state: TodayUiState,
    width: Dp,
    trailHeight: Dp,
    numbers: NumberFormat,
) {
    val palette = LocalTodayPalette.current
    val goalSteps = state.goalSteps
    val fraction = if (goalSteps > 0) {
        (state.todaySteps.toFloat() / goalSteps).coerceIn(0f, 1f)
    } else {
        0f
    }
    val percent = if (goalSteps > 0) {
        ((state.todaySteps.toFloat() / goalSteps) * 100f).roundToInt()
    } else {
        0
    }
    val goalText = if (goalSteps > 0) {
        stringResource(R.string.today_goal, numbers.format(goalSteps.toLong()))
    } else {
        stringResource(R.string.today_no_goal)
    }
    val progressDescription = if (goalSteps > 0) {
        stringResource(
            R.string.today_progress_description,
            numbers.format(state.todaySteps.toLong()),
            numbers.format(goalSteps.toLong()),
            percent,
        )
    } else {
        stringResource(R.string.today_no_goal)
    }

    val countText = numbers.format(state.todaySteps.toLong())
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val maxCountWidth = with(density) { (width * 0.9f).toPx() }
    val fontScale = density.fontScale.coerceAtLeast(1f)
    val countSize = listOf(76, 72, 68, 64, 60, 56, 52)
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
            ).size.width <= maxCountWidth
        }?.sp ?: 44.sp

    Column(modifier = Modifier.fillMaxWidth()) {
        BasicText(
            text = stringResource(R.string.today_title),
            style = TextStyle(
                color = palette.ink,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(modifier = Modifier.height(6.dp))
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
        Spacer(modifier = Modifier.height(4.dp))
        BasicText(
            text = stringResource(R.string.today_steps_label),
            style = TextStyle(
                color = palette.ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Spacer(modifier = Modifier.height(8.dp))
        BasicText(
            text = goalText,
            style = TextStyle(
                color = palette.muted,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
            ),
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(16.dp))
        TrailProgress(
            goalSteps = goalSteps,
            fraction = fraction,
            accent = palette.accent,
            track = palette.track,
            progressDescription = progressDescription,
            modifier = Modifier
                .fillMaxWidth()
                .height(trailHeight),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryRow(
    summary: TodaySummary,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SummaryItem(
            label = stringResource(R.string.today_distance),
            value = summary.distanceText,
        )
        SummaryItem(
            label = stringResource(R.string.today_calories),
            value = summary.caloriesText,
        )
        summary.speedText?.let { speed ->
            SummaryItem(
                label = stringResource(R.string.today_speed),
                value = speed,
            )
        }
    }
}

@Composable
private fun SummaryItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTodayPalette.current
    Column(modifier = modifier.widthIn(min = 84.dp)) {
        BasicText(
            text = label,
            style = TextStyle(
                color = palette.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
            ),
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(3.dp))
        BasicText(
            text = value,
            style = TextStyle(
                color = palette.ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun DetailBlock(
    days: List<TodayDay>,
    selected: TodayDay,
    shortDay: SimpleDateFormat,
    fullDate: SimpleDateFormat,
    numbers: NumberFormat,
    chartHeight: Dp,
    onDaySelected: (Long) -> Unit,
) {
    val palette = LocalTodayPalette.current
    val maxSteps = days.maxOf { it.steps }.coerceAtLeast(1)
    val configuration = LocalConfiguration.current
    val fontScale = LocalDensity.current.fontScale
    val needsScroll = configuration.screenWidthDp < 360 || fontScale > 1.3f

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = stringResource(R.string.today_last_seven_days),
                style = TextStyle(
                    color = palette.ink,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.1.sp,
                ),
            )
            Spacer(modifier = Modifier.weight(1f))
            BasicText(
                text = stringResource(
                    R.string.today_steps_count,
                    numbers.format(selected.steps.toLong()),
                ),
                style = TextStyle(
                    color = palette.muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        if (needsScroll) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                days.forEach { day ->
                    DayColumn(
                        day = day,
                        isSelected = day.epochMillis == selected.epochMillis,
                        maxSteps = maxSteps,
                        shortDay = shortDay,
                        fullDate = fullDate,
                        numbers = numbers,
                        chartHeight = chartHeight,
                        onDaySelected = onDaySelected,
                        modifier = Modifier.width(52.dp),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
            ) {
                days.forEach { day ->
                    DayColumn(
                        day = day,
                        isSelected = day.epochMillis == selected.epochMillis,
                        maxSteps = maxSteps,
                        shortDay = shortDay,
                        fullDate = fullDate,
                        numbers = numbers,
                        chartHeight = chartHeight,
                        onDaySelected = onDaySelected,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayColumn(
    day: TodayDay,
    isSelected: Boolean,
    maxSteps: Int,
    shortDay: SimpleDateFormat,
    fullDate: SimpleDateFormat,
    numbers: NumberFormat,
    chartHeight: Dp,
    onDaySelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTodayPalette.current
    val daySpec: AnimationSpec<Float> = if (animationsEnabled()) {
        spring(dampingRatio = 0.78f, stiffness = 900f)
    } else {
        snap()
    }
    val animatedSelection by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = daySpec,
        label = "daySelection",
    )
    val selection = animatedSelection.coerceIn(0f, 1f)
    val barFraction = (day.steps.toFloat() / maxSteps).coerceIn(0f, 1f)
    val description = stringResource(
        R.string.today_day_content_description,
        fullDate.format(Date(day.epochMillis)),
        numbers.format(day.steps.toLong()),
    )

    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .selectable(
                selected = isSelected,
                role = Role.Tab,
                onClick = { onDaySelected(day.epochMillis) },
            )
            .clearAndSetSemantics {
                contentDescription = description
                this.selected = isSelected
                role = Role.Tab
                onClick {
                    onDaySelected(day.epochMillis)
                    true
                }
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val barWidth = (maxWidth * 0.66f).coerceAtMost(40.dp)
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height((chartHeight * barFraction).coerceAtLeast(4.dp))
                    .clip(
                        RoundedCornerShape(
                            topStart = 3.dp,
                            topEnd = 3.dp,
                            bottomStart = 1.dp,
                            bottomEnd = 1.dp,
                        ),
                    )
                    .background(
                        lerp(
                            palette.chartMuted,
                            palette.accent,
                            selection,
                        ),
                    ),
            )
        }
        Spacer(modifier = Modifier.height(9.dp))
        BasicText(
            text = shortDay.format(Date(day.epochMillis)),
            style = TextStyle(
                color = lerp(palette.muted, palette.ink, selection),
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.4.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun animationsEnabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(
            resolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) > 0f
    }
}
