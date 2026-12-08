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

import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

object PreviewFixtures {
    private val steps = intArrayOf(5_120, 8_640, 7_280, 4_910, 10_320, 6_780, 6_420)

    fun today(): TodayUiState {
        val firstDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val days = steps.mapIndexed { index, stepCount ->
            val day = (firstDay.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, index - (steps.size - 1))
            }
            TodayDay(
                epochMillis = day.timeInMillis,
                steps = stepCount,
            )
        }
        val todaySteps = days.last().steps
        return TodayUiState.create(
            todaySteps = todaySteps,
            goalSteps = 8_000,
            days = days,
            selectedDayEpochMillis = days.last().epochMillis,
            summary = summaryFor(todaySteps),
        )
    }

    fun earlierSelection(): TodayUiState = today().let { state ->
        state.copy(selectedDayEpochMillis = state.days.first().epochMillis)
    }

    fun zeroGoal(): TodayUiState = today().copy(goalSteps = 0)

    fun noSpeed(): TodayUiState = today().let { state ->
        state.copy(summary = state.summary.copy(speedText = null))
    }

    fun overGoal(): TodayUiState {
        val state = today()
        val lastDay = state.days.last().copy(steps = 12_480)
        return state.copy(
            todaySteps = lastDay.steps,
            days = state.days.dropLast(1) + lastDay,
            summary = summaryFor(lastDay.steps),
        )
    }

    private fun summaryFor(steps: Int): TodaySummary = TodaySummary(
        distanceText = String.format(Locale.US, "%.2f km", steps * 0.00072),
        caloriesText = String.format(Locale.US, "%d kcal", (steps * 0.036).roundToInt()),
        speedText = "5.20 km/h",
    )
}
