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
import android.preference.PreferenceManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import org.a4real.pedometer.R
import org.a4real.pedometer.models.ActivityDayChart
import org.a4real.pedometer.utils.UnitHelper
import java.text.NumberFormat
import kotlin.math.ceil
import kotlin.math.log10

internal class PlotEnergyScale(val factor: Double, val unit: String)

internal fun plotEnergyScale(context: Context): PlotEnergyScale {
    val preference = PreferenceManager.getDefaultSharedPreferences(context)
        .getString(context.getString(R.string.pref_unit_of_energy), "cal")
    return if (preference == "J") {
        PlotEnergyScale(
            factor = 4.184,
            unit = context.getString(R.string.kilojoules),
        )
    } else {
        PlotEnergyScale(
            factor = 1.0,
            unit = context.getString(R.string.summary_card_kilocalories),
        )
    }
}

internal fun plotMetricLabel(context: Context, type: ActivityDayChart.DataType): String = when (type) {
    ActivityDayChart.DataType.DISTANCE -> context.getString(R.string.action_distance)
    ActivityDayChart.DataType.CALORIES -> context.getString(R.string.action_calories)
    ActivityDayChart.DataType.STEPS -> context.getString(R.string.steps)
}

internal fun plotUnitLabel(
    context: Context,
    type: ActivityDayChart.DataType,
    energy: PlotEnergyScale,
): String = when (type) {
    ActivityDayChart.DataType.DISTANCE -> UnitHelper.usersLengthDescriptionShort(context)
    ActivityDayChart.DataType.CALORIES -> energy.unit
    ActivityDayChart.DataType.STEPS -> context.getString(R.string.steps)
}

internal fun plotLegendLabel(
    context: Context,
    type: ActivityDayChart.DataType,
    unit: String,
): String = if (type == ActivityDayChart.DataType.STEPS) {
    plotMetricLabel(context, type)
} else {
    context.getString(
        R.string.activity_plot_metric_unit,
        plotMetricLabel(context, type),
        unit,
    )
}

internal fun plotNumberFormat(type: ActivityDayChart.DataType, maxValue: Double): NumberFormat {
    val digits = when (type) {
        ActivityDayChart.DataType.DISTANCE -> maxOf(2, plotFractionDigits(maxValue))
        ActivityDayChart.DataType.CALORIES -> maxOf(1, plotFractionDigits(maxValue))
        ActivityDayChart.DataType.STEPS -> 0
    }
    return NumberFormat.getNumberInstance().apply {
        maximumFractionDigits = digits
        minimumFractionDigits = 0
    }
}

private fun plotFractionDigits(maxValue: Double): Int {
    if (maxValue <= 0.0 || !maxValue.isFinite()) {
        return 0
    }
    return (ceil(-log10(maxValue) + log10(4.0)).toInt() + 1).coerceIn(0, 6)
}

internal fun stepSelectableIndex(current: Int?, selectable: List<Int>, forward: Boolean): Int? {
    if (selectable.isEmpty()) {
        return null
    }
    val position = current?.let { selectable.indexOf(it) } ?: -1
    if (position < 0) {
        return if (forward) selectable.first() else selectable.last()
    }
    val target = if (forward) position + 1 else position - 1
    return selectable[target.coerceIn(0, selectable.lastIndex)]
}

internal fun Modifier.plotCustomActions(
    previousLabel: String,
    nextLabel: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
): Modifier = semantics {
    customActions = listOf(
        CustomAccessibilityAction(previousLabel) {
            onPrevious()
            true
        },
        CustomAccessibilityAction(nextLabel) {
            onNext()
            true
        },
    )
}
