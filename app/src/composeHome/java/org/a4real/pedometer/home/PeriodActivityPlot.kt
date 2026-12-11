package org.a4real.pedometer.home

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.models.ActivityChart
import org.a4real.pedometer.models.ActivityDayChart
import org.a4real.pedometer.utils.UnitHelper
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

@Composable
fun PeriodActivityPlot(chart: ActivityChart, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = periodPalette()
    val type = chart.displayedDataType ?: ActivityDayChart.DataType.STEPS
    val source = when (type) {
        ActivityDayChart.DataType.DISTANCE -> chart.distance ?: emptyMap()
        ActivityDayChart.DataType.CALORIES -> chart.calories ?: emptyMap()
        ActivityDayChart.DataType.STEPS -> chart.steps ?: emptyMap()
    }
    val snapshot = remember(source, type, chart.goal, context) {
        periodSnapshot(source, type, chart.goal, context)
    }
    var selectedIndex by remember(snapshot) { mutableStateOf<Int?>(null) }
    val selectedEntryIndex = selectedIndex?.takeIf { snapshot.entries.getOrNull(it) != null }
    val selectedEntry = selectedEntryIndex?.let { snapshot.entries[it] }
    val goalReachedText = stringResource(R.string.period_plot_goal_reached)
    val previousAction = stringResource(R.string.activity_plot_action_previous)
    val nextAction = stringResource(R.string.activity_plot_action_next)
    val selectableIndices = remember(snapshot) {
        snapshot.entries.indices.filter { snapshot.entries[it].label.isNotBlank() }
    }
    val selectedText = when {
        selectedEntry == null -> stringResource(R.string.period_plot_selected_hint)
        selectedEntry.value == null -> stringResource(
            R.string.period_plot_selected_value,
            selectedEntry.label,
            stringResource(R.string.period_plot_no_data),
        )
        else -> stringResource(
            R.string.period_plot_selected_value,
            selectedEntry.label,
            listOfNotNull(
                selectedEntry.displayValue,
                if (selectedEntry.goalReached) goalReachedText else null,
            ).joinToString(" · "),
        )
    }
    if (snapshot.entries.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(160.dp)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = stringResource(R.string.period_plot_empty),
                style = TextStyle(
                    color = palette.muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
        return
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        PeriodLegend(snapshot = snapshot, palette = palette)
        Spacer(modifier = Modifier.height(8.dp))
        BasicText(
            text = selectedText,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 20.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = selectedText
                    if (selectedEntry != null) {
                        liveRegion = LiveRegionMode.Polite
                    }
                },
            style = TextStyle(
                color = if (selectedEntry != null) palette.ink else palette.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
            softWrap = false,
        )
        Spacer(modifier = Modifier.height(6.dp))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val measurer = rememberTextMeasurer()
            val tickTextStyle = TextStyle(
                color = palette.muted,
                fontSize = 11.sp,
                fontFeatureSettings = "tnum",
            )
            val labelTextStyle = TextStyle(
                color = palette.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            val canvasHeight = (maxWidth * 0.52f).coerceIn(160.dp, 210.dp)
            val labelCache = remember(snapshot, measurer, density, maxWidth) {
                val tickLayouts = snapshot.tickLabels.map { tick ->
                    measurer.measure(tick, tickTextStyle, maxLines = 1, softWrap = false)
                }
                val widestTick = tickLayouts.maxOfOrNull { it.size.width } ?: 0
                val gutter = widestTick + with(density) { 6.dp.toPx() }
                val labelLayouts = snapshot.entries.map { entry ->
                    if (entry.label.isBlank()) {
                        null
                    } else {
                        measurer.measure(entry.label, labelTextStyle, maxLines = 1, softWrap = false)
                    }
                }
                val plotWidthPx = with(density) {
                    maxWidth.toPx() - gutter - 10.dp.toPx()
                }
                val slotPx = if (snapshot.entries.isEmpty()) {
                    0f
                } else {
                    plotWidthPx / snapshot.entries.size
                }
                val widestPx = labelLayouts.maxOfOrNull { it?.size?.width ?: 0 } ?: 0
                val step = if (widestPx <= 0 || slotPx <= 0f) {
                    1
                } else {
                    ceil((widestPx + with(density) { 4.dp.toPx() }) / slotPx)
                        .toInt()
                        .coerceIn(1, snapshot.entries.size.coerceAtLeast(1))
                }
                PeriodLabelCache(
                    ticks = tickLayouts,
                    labels = labelLayouts,
                    step = step,
                    lastLabelIndex = snapshot.entries.indexOfLast { it.label.isNotBlank() },
                    gutter = gutter,
                )
            }
            var canvasSize by remember { mutableStateOf(IntSize.Zero) }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(canvasHeight)
                    .onSizeChanged { canvasSize = it }
                    .semantics {
                        contentDescription = selectedText
                        if (selectedEntry != null) {
                            stateDescription = selectedText
                        }
                    }
                    .plotCustomActions(
                        previousLabel = previousAction,
                        nextLabel = nextAction,
                        onPrevious = {
                            selectedIndex = stepSelectableIndex(
                                selectedIndex,
                                selectableIndices,
                                false,
                            )
                        },
                        onNext = {
                            selectedIndex = stepSelectableIndex(
                                selectedIndex,
                                selectableIndices,
                                true,
                            )
                        },
                    )
                    .pointerInput(snapshot.entries, labelCache) {
                        detectTapGestures(onTap = { offset ->
                            if (canvasSize.width > 0 && canvasSize.height > 0) {
                                val geo = periodGeometry(
                                    Size(canvasSize.width.toFloat(), canvasSize.height.toFloat()),
                                    density,
                                    labelCache.gutter,
                                )
                                if (offset.x in geo.left..geo.right &&
                                    offset.y in geo.top..geo.bottom &&
                                    geo.width > 0f
                                ) {
                                    val slotWidth = geo.width / snapshot.entries.size
                                    if (slotWidth > 0f) {
                                        val index = ((offset.x - geo.left) / slotWidth)
                                            .toInt()
                                            .coerceIn(0, snapshot.entries.lastIndex)
                                        if (snapshot.entries[index].label.isNotBlank()) {
                                            selectedIndex = index
                                        }
                                    }
                                }
                            }
                        })
                    },
            ) {
                val geo = periodGeometry(size, density, labelCache.gutter)
                if (geo.width > 0f && geo.height > 0f) {
                    val slotWidth = geo.width / snapshot.entries.size
                    val barWidth = slotWidth * 0.58f
                    var lastTickCenter = Float.NaN
                    labelCache.ticks.forEachIndexed { tickIndex, layout ->
                        val fraction = tickIndex / 4f
                        val y = geo.bottom - geo.height * fraction
                        if (tickIndex > 0) {
                            drawLine(
                                color = palette.track.copy(alpha = 0.55f),
                                start = Offset(geo.left, y),
                                end = Offset(geo.right, y),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                        if (lastTickCenter.isNaN() ||
                            abs(y - lastTickCenter) >= layout.size.height + 2.dp.toPx()
                        ) {
                            drawText(
                                textLayoutResult = layout,
                                topLeft = Offset(
                                    (geo.left - layout.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                                    y - layout.size.height / 2f,
                                ),
                            )
                            lastTickCenter = y
                        }
                    }
                    drawLine(
                        color = palette.track,
                        start = Offset(geo.left, geo.top),
                        end = Offset(geo.left, geo.bottom),
                        strokeWidth = 1.dp.toPx(),
                    )
                    snapshot.entries.forEachIndexed { index, entry ->
                        val value = entry.value
                        if (value != null) {
                            val barHeight = (value.toFloat() / snapshot.scaleMax.toFloat()) * geo.height
                            if (barHeight > 0f) {
                                val barLeft = geo.left + slotWidth * index + (slotWidth - barWidth) / 2f
                                val radius = minOf(3.dp.toPx(), barWidth / 2f, barHeight / 2f)
                                drawRoundRect(
                                    color = if (entry.goalReached) palette.reachedBar else palette.normalBar,
                                    topLeft = Offset(barLeft, geo.bottom - barHeight),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(radius, radius),
                                )
                            }
                        }
                    }
                    drawLine(
                        color = palette.ink.copy(alpha = 0.4f),
                        start = Offset(geo.left, geo.bottom),
                        end = Offset(geo.right, geo.bottom),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                    val currentSelected = selectedIndex
                    if (currentSelected != null) {
                        val entry = snapshot.entries.getOrNull(currentSelected)
                        if (entry != null) {
                            val centerX = geo.left + slotWidth * (currentSelected + 0.5f)
                            val value = entry.value
                            if (value != null && value > 0.0) {
                                val barHeight = (value.toFloat() / snapshot.scaleMax.toFloat()) * geo.height
                                val barLeft = geo.left + slotWidth * currentSelected + (slotWidth - barWidth) / 2f
                                val radius = minOf(3.dp.toPx(), barWidth / 2f, barHeight / 2f)
                                drawRoundRect(
                                    color = palette.ink,
                                    topLeft = Offset(barLeft, geo.bottom - barHeight),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(radius, radius),
                                    style = Stroke(width = 1.5.dp.toPx()),
                                )
                            } else {
                                drawCircle(
                                    color = palette.ink,
                                    radius = 3.5.dp.toPx(),
                                    center = Offset(centerX, geo.bottom),
                                )
                            }
                        }
                    }
                    if (snapshot.goalShown) {
                        val y = geo.bottom -
                            (snapshot.goalValue.toFloat() / snapshot.scaleMax.toFloat()) * geo.height
                        drawLine(
                            color = palette.goalLine,
                            start = Offset(geo.left, y),
                            end = Offset(geo.right, y),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(8.dp.toPx(), 6.dp.toPx()),
                            ),
                        )
                    }
                    var lastCenterX: Float? = null
                    labelCache.labels.forEachIndexed { index, layout ->
                        if (layout != null && (index % labelCache.step == 0 || index == labelCache.lastLabelIndex)) {
                            val centerX = geo.left + slotWidth * (index + 0.5f)
                            val previous = lastCenterX
                            if (previous == null || abs(centerX - previous) >= layout.size.width * 0.9f) {
                                val labelX = (centerX - layout.size.width / 2f)
                                    .coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
                                drawText(textLayoutResult = layout, topLeft = Offset(labelX, geo.bottom + 6.dp.toPx()))
                                lastCenterX = centerX
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class PeriodEntry(
    val label: String,
    val value: Double?,
    val displayValue: String?,
    val goalReached: Boolean,
)

private data class PeriodSnapshot(
    val entries: List<PeriodEntry>,
    val scaleMax: Double,
    val tickLabels: List<String>,
    val legendLabel: String,
    val goalShown: Boolean,
    val goalValue: Double,
)

private data class PeriodLabelCache(
    val ticks: List<TextLayoutResult>,
    val labels: List<TextLayoutResult?>,
    val step: Int,
    val lastLabelIndex: Int,
    val gutter: Float,
)

private data class PeriodPalette(
    val ink: Color,
    val muted: Color,
    val track: Color,
    val normalBar: Color,
    val reachedBar: Color,
    val goalLine: Color,
)

private data class PeriodGeometry(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float
        get() = right - left
    val height: Float
        get() = bottom - top
}

@Composable
private fun periodPalette(): PeriodPalette {
    val context = LocalContext.current
    val dark = remember(context) { isDarkPeriodPlotTheme(context) }
    val accent = colorResource(if (dark) R.color.steps_trail_dark_accent else R.color.steps_trail_accent)
    val ink = colorResource(if (dark) R.color.steps_trail_dark_ink else R.color.steps_trail_ink)
    return PeriodPalette(
        ink = ink,
        muted = colorResource(if (dark) R.color.steps_trail_dark_muted else R.color.steps_trail_muted),
        track = colorResource(if (dark) R.color.steps_trail_dark_track else R.color.steps_trail_track),
        normalBar = accent.copy(alpha = 0.48f),
        reachedBar = accent,
        goalLine = ink,
    )
}

private fun isDarkPeriodPlotTheme(context: Context): Boolean {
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
private fun PeriodLegend(snapshot: PeriodSnapshot, palette: PeriodPalette) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PeriodLegendItem(color = palette.normalBar, label = snapshot.legendLabel, palette = palette)
        if (snapshot.goalShown) {
            PeriodLegendItem(
                color = palette.reachedBar,
                label = stringResource(R.string.period_plot_goal_reached),
                palette = palette,
            )
            PeriodLegendItem(
                color = palette.goalLine,
                label = stringResource(R.string.activity_summary_chart_legend_stepgoal),
                palette = palette,
                line = true,
            )
        }
    }
}

@Composable
private fun PeriodLegendItem(
    color: Color,
    label: String,
    palette: PeriodPalette,
    line: Boolean = false,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (line) {
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(2.dp)
                    .background(color, RoundedCornerShape(1.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(10.dp)
                    .background(color, RoundedCornerShape(2.dp)),
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        BasicText(
            text = label,
            style = TextStyle(
                color = palette.ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

private fun periodSnapshot(
    source: Map<String, Double?>,
    type: ActivityDayChart.DataType,
    goal: Int,
    context: Context,
): PeriodSnapshot {
    val energy = plotEnergyScale(context)
    val unitSuffix = plotUnitLabel(context, type, energy)
    val goalShown = type == ActivityDayChart.DataType.STEPS && goal > 0
    val converted = source.entries.map { entry ->
        val raw = entry.value?.takeIf { it.isFinite() }
        val value = raw?.let {
            when (type) {
                ActivityDayChart.DataType.DISTANCE ->
                    UnitHelper.kilometerToUsersLengthUnit(UnitHelper.metersToKilometers(it), context)
                ActivityDayChart.DataType.CALORIES -> it * energy.factor
                ActivityDayChart.DataType.STEPS -> it
            }
        }?.takeIf { it.isFinite() }?.coerceAtLeast(0.0)
        entry.key.orEmpty() to value
    }
    val maxValue = converted.maxOfOrNull { it.second ?: 0.0 } ?: 0.0
    val scaleMax = niceCeiling(maxOf(maxValue, if (goalShown) goal.toDouble() else 0.0)).let {
        if (type == ActivityDayChart.DataType.STEPS) it.coerceAtLeast(4.0) else it
    }
    val format = plotNumberFormat(type, scaleMax)
    val entries = converted.map { (label, value) ->
        PeriodEntry(
            label = label,
            value = value,
            displayValue = value?.let { "${format.format(it)} $unitSuffix" },
            goalReached = goalShown && value != null && value >= goal.toDouble(),
        )
    }
    return PeriodSnapshot(
        entries = entries,
        scaleMax = scaleMax,
        tickLabels = (0..4).map { format.format(scaleMax * it / 4.0) },
        legendLabel = plotLegendLabel(context, type, unitSuffix),
        goalShown = goalShown,
        goalValue = goal.toDouble(),
    )
}

private fun niceCeiling(value: Double): Double {
    if (!value.isFinite() || value <= 0.0) {
        return 1.0
    }
    val exponent = floor(log10(value))
    val power = 10.0.pow(exponent)
    val normalized = value / power
    val nice = when {
        normalized <= 1.0 -> 1.0
        normalized <= 2.0 -> 2.0
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    return nice * power
}

private fun periodGeometry(size: Size, density: Density, gutter: Float): PeriodGeometry = with(density) {
    PeriodGeometry(
        left = gutter,
        top = 10.dp.toPx(),
        right = (size.width - 10.dp.toPx()).coerceAtLeast(gutter),
        bottom = (size.height - 26.dp.toPx()).coerceAtLeast(10.dp.toPx()),
    )
}
