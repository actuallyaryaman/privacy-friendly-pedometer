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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.models.ActivityChartDataSet
import org.a4real.pedometer.models.ActivityDayChart
import org.a4real.pedometer.utils.UnitHelper
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

@Composable
fun DayActivityPlot(
    chart: ActivityDayChart,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val type = chart.displayedDataType ?: ActivityDayChart.DataType.STEPS
    val dataMap = when (type) {
        ActivityDayChart.DataType.DISTANCE -> chart.distance
        ActivityDayChart.DataType.CALORIES -> chart.calories
        else -> chart.steps
    } ?: emptyMap()
    val model = buildDayPlotModel(type, dataMap, chart.goal, context)
    val palette = DayPlotPalette(
        line = colorResource(R.color.day_plot_line),
        grid = colorResource(R.color.day_plot_grid),
        axis = colorResource(R.color.day_plot_axis),
        text = colorResource(R.color.day_plot_text),
        muted = colorResource(R.color.day_plot_muted),
        goal = colorResource(R.color.day_plot_goal),
        selection = colorResource(R.color.day_plot_selection),
    )
    val metrics = remember(density) { DayPlotMetrics(density) }
    val metricLabel = when (type) {
        ActivityDayChart.DataType.DISTANCE -> stringResource(R.string.action_distance)
        ActivityDayChart.DataType.CALORIES -> stringResource(R.string.action_calories)
        else -> stringResource(R.string.steps)
    }
    val unitLabel = when (type) {
        ActivityDayChart.DataType.DISTANCE -> UnitHelper.usersLengthDescriptionShort(context)
        ActivityDayChart.DataType.CALORIES -> stringResource(R.string.summary_card_kilocalories)
        else -> stringResource(R.string.steps)
    }
    val valueFormat = remember(type) { plotValueFormat(type) }
    var selected by remember(model) { mutableStateOf<DayPlotPoint?>(null) }
    val summaryDescription = stringResource(R.string.day_plot_a11y_summary, metricLabel)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .semantics { contentDescription = summaryDescription }
                .pointerInput(model, metrics) {
                    detectTapGestures { position ->
                        if (model.points.isEmpty()) {
                            return@detectTapGestures
                        }
                        val left = metrics.leftInset
                        val right = (size.width - metrics.rightInset).coerceAtLeast(left)
                        val plotWidth = (right - left).coerceAtLeast(1f)
                        val labelCount = model.labels.size
                        val x = position.x.coerceIn(left, right)
                        val target = if (labelCount <= 1) {
                            0f
                        } else {
                            (x - left) / plotWidth * (labelCount - 1)
                        }
                        selected = model.points.minByOrNull { abs(it.position - target) }
                    }
                }
                .drawWithCache {
                    val geometry = DayPlotGeometry(size, model.labels.size, metrics)
                    val drawing = buildDayPlotDrawing(model, geometry, measurer, palette, valueFormat)
                    onDrawBehind {
                        drawing.yLabels.forEach { entry ->
                            drawLine(
                                color = palette.grid,
                                start = Offset(geometry.left, entry.second),
                                end = Offset(geometry.right, entry.second),
                                strokeWidth = metrics.gridWidth,
                            )
                        }
                        drawing.xLabels.forEach { entry ->
                            drawLine(
                                color = palette.grid.copy(alpha = 0.6f),
                                start = Offset(entry.second, geometry.top),
                                end = Offset(entry.second, geometry.bottom),
                                strokeWidth = metrics.gridWidth,
                            )
                        }
                        drawing.fills.forEach { fill ->
                            drawPath(path = fill.first, color = fill.second)
                        }
                        drawPath(
                            path = drawing.line,
                            color = palette.line,
                            style = Stroke(
                                width = metrics.lineWidth,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                        drawing.points.forEach { point ->
                            drawCircle(
                                color = palette.line,
                                radius = metrics.pointRadius,
                                center = point,
                            )
                        }
                        drawing.goalY?.let { goalY ->
                            drawLine(
                                color = palette.goal,
                                start = Offset(geometry.left, goalY),
                                end = Offset(geometry.right, goalY),
                                strokeWidth = metrics.goalWidth,
                                pathEffect = PathEffect.dashPathEffect(metrics.dash),
                            )
                        }
                        drawLine(
                            color = palette.axis,
                            start = Offset(geometry.left, geometry.bottom),
                            end = Offset(geometry.right, geometry.bottom),
                            strokeWidth = metrics.gridWidth,
                        )
                        drawLine(
                            color = palette.axis,
                            start = Offset(geometry.left, geometry.top),
                            end = Offset(geometry.left, geometry.bottom),
                            strokeWidth = metrics.gridWidth,
                        )
                        drawing.yLabels.forEach { entry ->
                            drawText(
                                textLayoutResult = entry.first,
                                topLeft = Offset(
                                    geometry.left - metrics.yLabelGap - entry.first.size.width,
                                    entry.second - entry.first.size.height / 2f,
                                ),
                            )
                        }
                        drawing.xLabels.forEach { entry ->
                            drawText(
                                textLayoutResult = entry.first,
                                topLeft = Offset(
                                    (entry.second - entry.first.size.width / 2f).coerceIn(0f, (size.width - entry.first.size.width).coerceAtLeast(0f)),
                                    geometry.bottom + metrics.xLabelGap,
                                ),
                            )
                        }
                        val current = selected
                        if (current != null) {
                            val x = geometry.x(current.position)
                            val y = geometry.y(current.value, model.axisMax)
                            drawLine(
                                color = palette.selection.copy(alpha = 0.5f),
                                start = Offset(x, geometry.top),
                                end = Offset(x, geometry.bottom),
                                strokeWidth = metrics.selectionWidth,
                            )
                            drawCircle(
                                color = palette.selection,
                                radius = metrics.selectionRadius,
                                center = Offset(x, y),
                            )
                        }
                    }
                },
        ) {}
        Spacer(modifier = Modifier.height(8.dp))
        LegendRow(
            entries = buildLegendEntries(model, metricLabel, palette, context),
            palette = palette,
        )
        selected?.let { point ->
            Spacer(modifier = Modifier.height(8.dp))
            val valueText = stringResource(
                R.string.day_plot_value_unit,
                valueFormat.format(point.value),
                unitLabel,
            )
            val info = stringResource(R.string.day_plot_separator, point.label, valueText)
            val infoWithMode = point.modeName?.let {
                stringResource(R.string.day_plot_separator, info, it)
            } ?: info
            BasicText(
                text = infoWithMode,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = TextStyle(
                    color = palette.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}

private class DayPlotMetrics(density: Density) {
    val leftInset = with(density) { 42.dp.toPx() }
    val rightInset = with(density) { 8.dp.toPx() }
    val topInset = with(density) { 10.dp.toPx() }
    val bottomInset = with(density) { 22.dp.toPx() }
    val gridWidth = with(density) { 1.dp.toPx() }
    val lineWidth = with(density) { 2.5f.dp.toPx() }
    val goalWidth = with(density) { 1.5f.dp.toPx() }
    val pointRadius = with(density) { 2.dp.toPx() }
    val selectionWidth = with(density) { 1.dp.toPx() }
    val selectionRadius = with(density) { 4.dp.toPx() }
    val xLabelGap = with(density) { 4.dp.toPx() }
    val yLabelGap = with(density) { 6.dp.toPx() }
    val dash = with(density) { floatArrayOf(6.dp.toPx(), 4.dp.toPx()) }
}

private class DayPlotGeometry(
    size: Size,
    private val labelCount: Int,
    metrics: DayPlotMetrics,
) {
    val left = metrics.leftInset
    val right = (size.width - metrics.rightInset).coerceAtLeast(left)
    val top = metrics.topInset
    val bottom = (size.height - metrics.bottomInset).coerceAtLeast(top)
    private val plotWidth = (right - left).coerceAtLeast(1f)
    private val plotHeight = (bottom - top).coerceAtLeast(1f)

    fun x(index: Int): Float =
        if (labelCount <= 1) left + plotWidth / 2f
        else left + plotWidth * index / (labelCount - 1)

    fun y(value: Double, axisMax: Double): Float {
        val ratio = if (axisMax > 0) (value / axisMax).toFloat() else 0f
        return bottom - ratio.coerceIn(0f, 1f) * plotHeight
    }
}

private data class DayPlotPoint(
    val position: Int,
    val label: String,
    val value: Double,
    val modeName: String?,
    val modeColor: Int?,
)

private data class DayPlotModel(
    val type: ActivityDayChart.DataType,
    val labels: List<String>,
    val points: List<DayPlotPoint>,
    val goal: Int,
    val axisMax: Double,
    val yTicks: List<Double>,
)

private data class DayPlotPalette(
    val line: Color,
    val grid: Color,
    val axis: Color,
    val text: Color,
    val muted: Color,
    val goal: Color,
    val selection: Color,
)

private class DayPlotDrawing(
    val line: Path,
    val fills: List<Pair<Path, Color>>,
    val points: List<Offset>,
    val yLabels: List<Pair<TextLayoutResult, Float>>,
    val xLabels: List<Pair<TextLayoutResult, Float>>,
    val goalY: Float?,
)

private fun buildDayPlotModel(
    type: ActivityDayChart.DataType,
    dataMap: Map<String, ActivityChartDataSet?>,
    goal: Int,
    context: Context,
): DayPlotModel {
    val labels = ArrayList<String>(dataMap.size)
    val points = ArrayList<DayPlotPoint>()
    var lastValue = 0.0
    var maxValue = 0.0
    var position = 0
    for (entry in dataMap) {
        labels.add(entry.key)
        val dataSet = entry.value
        if (dataSet != null) {
            var value = dataSet.value
            if (type == ActivityDayChart.DataType.DISTANCE) {
                value = UnitHelper.kilometerToUsersLengthUnit(
                    UnitHelper.metersToKilometers(value),
                    context,
                )
            }
            if (value.isFinite()) {
                if (lastValue > value) {
                    value = lastValue
                }
                val walkingMode = dataSet.stepCount?.walkingMode
                points.add(
                    DayPlotPoint(
                        position = position,
                        label = entry.key,
                        value = value,
                        modeName = walkingMode?.name,
                        modeColor = walkingMode?.color,
                    ),
                )
                lastValue = value
                if (value > maxValue) {
                    maxValue = value
                }
            }
        }
        position++
    }
    val goalForAxis = if (type == ActivityDayChart.DataType.STEPS) goal.toDouble() else 0.0
    var padded = maxOf(maxValue, goalForAxis)
    if (padded > 0) {
        padded *= 1.03
    } else {
        padded = 1.0
    }
    if (!padded.isFinite()) {
        padded = maxOf(maxValue, goalForAxis).coerceAtLeast(1.0)
    }
    val step = niceStep(padded / 4.0)
    var axisMax = if (step > 0) ceil(padded / step) * step else padded
    if (!axisMax.isFinite() || axisMax <= 0) {
        axisMax = padded
    }
    val yTicks = ArrayList<Double>()
    var tick = 0.0
    while (tick <= axisMax + step * 0.001 && yTicks.size < 8) {
        yTicks.add(tick)
        tick += step
    }
    return DayPlotModel(type, labels, points, goal, axisMax, yTicks)
}

private fun buildDayPlotDrawing(
    model: DayPlotModel,
    geometry: DayPlotGeometry,
    measurer: TextMeasurer,
    palette: DayPlotPalette,
    valueFormat: NumberFormat,
): DayPlotDrawing {
    val line = Path()
    val fills = ArrayList<Pair<Path, Color>>()
    val points = ArrayList<Offset>()
    var previousPoint: DayPlotPoint? = null
    model.points.forEachIndexed { index, point ->
        val x = geometry.x(point.position)
        val y = geometry.y(point.value, model.axisMax)
        if (index == 0) {
            line.moveTo(x, y)
        } else {
            line.lineTo(x, y)
            val before = previousPoint
            val modeColor = point.modeColor
            if (before != null && modeColor != null) {
                val fill = Path()
                val x0 = geometry.x(before.position)
                val y0 = geometry.y(before.value, model.axisMax)
                fill.moveTo(x0, geometry.bottom)
                fill.lineTo(x0, y0)
                fill.lineTo(x, y)
                fill.lineTo(x, geometry.bottom)
                fill.close()
                fills.add(fill to Color(modeColor).copy(alpha = 85f / 255f))
            }
        }
        previousPoint = point
        points.add(Offset(x, y))
    }
    val axisStyle = TextStyle(color = palette.muted, fontSize = 10.sp)
    val yLabels = model.yTicks.map { tick ->
        measurer.measure(valueFormat.format(tick), axisStyle) to geometry.y(tick, model.axisMax)
    }
    val xIndices = xLabelIndices(model.labels.size)
    val xLabels = xIndices.map { index ->
        measurer.measure(model.labels[index], axisStyle) to geometry.x(index)
    }
    val goalY = if (model.type == ActivityDayChart.DataType.STEPS && model.labels.isNotEmpty()) {
        geometry.y(model.goal.toDouble(), model.axisMax)
    } else {
        null
    }
    return DayPlotDrawing(line, fills, points, yLabels, xLabels, goalY)
}

private fun xLabelIndices(count: Int): List<Int> {
    if (count <= 1) {
        return if (count == 1) listOf(0) else emptyList()
    }
    val labelCount = minOf(count, 6)
    val indices = ArrayList<Int>(labelCount)
    for (i in 0 until labelCount) {
        val index = (i * (count - 1) / (labelCount - 1).toFloat()).toInt()
        if (!indices.contains(index)) {
            indices.add(index)
        }
    }
    return indices
}

private fun niceStep(raw: Double): Double {
    if (!raw.isFinite() || raw <= 0) {
        return 1.0
    }
    val exponent = floor(log10(raw))
    val magnitude = 10.0.pow(exponent)
    if (magnitude <= 0 || !magnitude.isFinite()) {
        return raw
    }
    val normalized = raw / magnitude
    val nice = when {
        normalized <= 1.0 -> 1.0
        normalized <= 2.0 -> 2.0
        normalized <= 2.5 -> 2.5
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    return nice * magnitude
}

private fun plotValueFormat(type: ActivityDayChart.DataType): NumberFormat =
    NumberFormat.getNumberInstance().apply {
        maximumFractionDigits = if (type == ActivityDayChart.DataType.DISTANCE) 2 else 0
        minimumFractionDigits = 0
    }

private data class LegendEntry(val label: String, val color: Color)

private fun buildLegendEntries(
    model: DayPlotModel,
    metricLabel: String,
    palette: DayPlotPalette,
    context: Context,
): List<LegendEntry> {
    val entries = ArrayList<LegendEntry>()
    entries.add(LegendEntry(metricLabel, palette.line))
    if (model.type == ActivityDayChart.DataType.STEPS) {
        entries.add(LegendEntry(context.getString(R.string.activity_summary_chart_legend_stepgoal), palette.goal))
    }
    val seen = HashSet<Int>()
    model.points.forEach { point ->
        val color = point.modeColor
        val name = point.modeName
        if (color != null && name != null && seen.add(color)) {
            entries.add(LegendEntry(name, Color(color).copy(alpha = 85f / 255f)))
        }
    }
    return entries
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LegendRow(
    entries: List<LegendEntry>,
    palette: DayPlotPalette,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        entries.forEach { entry ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(entry.color),
                )
                Spacer(modifier = Modifier.width(4.dp))
                BasicText(
                    text = entry.label,
                    style = TextStyle(
                        color = palette.muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
    }
}
