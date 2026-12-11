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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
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
    val energy = plotEnergyScale(context)
    val model = buildDayPlotModel(type, dataMap, chart.goal, context, energy)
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
    val metricLabel = plotMetricLabel(context, type)
    val unitLabel = plotUnitLabel(context, type, energy)
    val legendLabel = plotLegendLabel(context, type, unitLabel)
    val valueFormat = plotNumberFormat(type, model.axisMax)
    val axisStyle = TextStyle(color = palette.muted, fontSize = 10.sp)
    val yTickLayouts = model.yTicks.map { tick ->
        measurer.measure(valueFormat.format(tick), axisStyle)
    }
    val widestYLabel = yTickLayouts.maxOfOrNull { it.size.width } ?: 0
    val gutter = (widestYLabel + metrics.yLabelGap).coerceAtLeast(metrics.minLeftInset)
    val selectablePositions = model.points.map { it.position }
    var selectedPosition by remember(model) { mutableStateOf<Int?>(null) }
    val selectedPoint = selectedPosition?.let { position ->
        model.points.firstOrNull { it.position == position }
    }
    val selectedText = selectedPoint?.let { point ->
        val valueText = stringResource(
            R.string.day_plot_value_unit,
            valueFormat.format(point.value),
            unitLabel,
        )
        val info = stringResource(R.string.day_plot_separator, point.label, valueText)
        point.modeName?.let {
            stringResource(R.string.day_plot_separator, info, it)
        } ?: info
    }
    val summaryDescription = stringResource(R.string.day_plot_a11y_summary, metricLabel)
    val previousAction = stringResource(R.string.activity_plot_action_previous)
    val nextAction = stringResource(R.string.activity_plot_action_next)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .semantics {
                    contentDescription = summaryDescription
                    if (selectedText != null) {
                        stateDescription = selectedText
                    }
                }
                .pointerInput(model, metrics, gutter) {
                    detectTapGestures { position ->
                        if (model.points.isEmpty()) {
                            return@detectTapGestures
                        }
                        val left = gutter
                        val right = (size.width - metrics.rightInset).coerceAtLeast(left)
                        val plotWidth = (right - left).coerceAtLeast(1f)
                        val labelCount = model.labels.size
                        val x = position.x.coerceIn(left, right)
                        val target = if (labelCount <= 1) {
                            0f
                        } else {
                            (x - left) / plotWidth * (labelCount - 1)
                        }
                        selectedPosition = model.points.minByOrNull {
                            abs(it.position - target)
                        }?.position
                    }
                }
                .plotCustomActions(
                    previousLabel = previousAction,
                    nextLabel = nextAction,
                    onPrevious = {
                        selectedPosition = stepSelectableIndex(
                            selectedPosition,
                            selectablePositions,
                            false,
                        )
                    },
                    onNext = {
                        selectedPosition = stepSelectableIndex(
                            selectedPosition,
                            selectablePositions,
                            true,
                        )
                    },
                )
                .drawWithCache {
                    val drawing = buildDayPlotDrawing(
                        model = model,
                        size = size,
                        metrics = metrics,
                        gutter = gutter,
                        yTickLayouts = yTickLayouts,
                        measurer = measurer,
                        palette = palette,
                        valueFormat = valueFormat,
                    )
                    onDrawBehind {
                        val geometry = drawing.geometry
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
                        var lastLabelCenter = Float.NaN
                        drawing.yLabels.forEach { entry ->
                            val layout = entry.first
                            val center = entry.second
                            if (lastLabelCenter.isNaN() ||
                                abs(center - lastLabelCenter) >= layout.size.height + metrics.yLabelSpacing
                            ) {
                                drawText(
                                    textLayoutResult = layout,
                                    topLeft = Offset(
                                        geometry.left - metrics.yLabelGap - layout.size.width,
                                        center - layout.size.height / 2f,
                                    ),
                                )
                                lastLabelCenter = center
                            }
                        }
                        drawing.xLabels.forEach { entry ->
                            val layout = entry.first
                            drawText(
                                textLayoutResult = layout,
                                topLeft = Offset(
                                    (entry.second - layout.size.width / 2f).coerceIn(
                                        0f,
                                        (size.width - layout.size.width).coerceAtLeast(0f),
                                    ),
                                    geometry.bottom + metrics.xLabelGap,
                                ),
                            )
                        }
                        val currentPosition = selectedPosition
                        val current = currentPosition?.let { position ->
                            model.points.firstOrNull { it.position == position }
                        }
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
            entries = buildLegendEntries(model, legendLabel, palette, context),
            palette = palette,
        )
        selectedText?.let { text ->
            Spacer(modifier = Modifier.height(8.dp))
            BasicText(
                text = text,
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
    val minLeftInset = with(density) { 12.dp.toPx() }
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
    val yLabelSpacing = with(density) { 2.dp.toPx() }
    val dash = with(density) { floatArrayOf(6.dp.toPx(), 4.dp.toPx()) }
}

private class DayPlotGeometry(
    size: Size,
    private val labelCount: Int,
    metrics: DayPlotMetrics,
    leftInset: Float,
) {
    val left = leftInset
    val right = (size.width - metrics.rightInset).coerceAtLeast(left)
    val top = metrics.topInset
    val bottom = (size.height - metrics.bottomInset).coerceAtLeast(top)
    val plotWidth = (right - left).coerceAtLeast(1f)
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
    val geometry: DayPlotGeometry,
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
    energy: PlotEnergyScale,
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
            } else if (type == ActivityDayChart.DataType.CALORIES) {
                value *= energy.factor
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
    val step = niceStep(padded / 4.0).let {
        if (type == ActivityDayChart.DataType.STEPS) it.coerceAtLeast(1.0) else it
    }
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
    size: Size,
    metrics: DayPlotMetrics,
    gutter: Float,
    yTickLayouts: List<TextLayoutResult>,
    measurer: TextMeasurer,
    palette: DayPlotPalette,
    valueFormat: NumberFormat,
): DayPlotDrawing {
    val geometry = DayPlotGeometry(
        size = size,
        labelCount = model.labels.size,
        metrics = metrics,
        leftInset = gutter,
    )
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
    val yLabels = yTickLayouts.mapIndexed { index, layout ->
        layout to geometry.y(model.yTicks[index], model.axisMax)
    }
    val axisStyle = TextStyle(color = palette.muted, fontSize = 10.sp)
    val measuredXLabels = model.labels.mapIndexed { index, label ->
        index to measurer.measure(label, axisStyle)
    }
    val slot = if (model.labels.size > 1) {
        geometry.plotWidth / (model.labels.size - 1)
    } else {
        geometry.plotWidth
    }
    val widestXLabel = measuredXLabels.maxOfOrNull { it.second.size.width } ?: 0
    val xStep = if (slot <= 0f) {
        1
    } else {
        ceil((widestXLabel + metrics.xLabelGap * 2f) / slot).toInt().coerceAtLeast(1)
    }
    val xLabels = measuredXLabels
        .filter { (index, _) -> index % xStep == 0 || index == model.labels.lastIndex }
        .map { (index, layout) -> layout to geometry.x(index) }
    val goalY = if (model.type == ActivityDayChart.DataType.STEPS && model.labels.isNotEmpty()) {
        geometry.y(model.goal.toDouble(), model.axisMax)
    } else {
        null
    }
    return DayPlotDrawing(geometry, line, fills, points, yLabels, xLabels, goalY)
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
        entries.add(
            LegendEntry(
                context.getString(R.string.activity_summary_chart_legend_stepgoal),
                palette.goal,
            ),
        )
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
