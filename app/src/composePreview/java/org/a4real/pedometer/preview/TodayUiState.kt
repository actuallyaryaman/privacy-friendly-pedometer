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

data class TodayDay(
    val epochMillis: Long,
    val steps: Int,
)

data class TodaySummary(
    val distanceText: String,
    val caloriesText: String,
    val speedText: String? = null,
)

data class TodayUiState(
    val todaySteps: Int,
    val goalSteps: Int,
    val days: List<TodayDay>,
    val selectedDayEpochMillis: Long,
    val summary: TodaySummary,
) {
    init {
        require(todaySteps >= 0)
        require(goalSteps >= 0)
        require(days.isNotEmpty() && days.size <= 7)
        require(days.all { it.steps >= 0 })
        require(days.any { it.epochMillis == selectedDayEpochMillis })
    }

    companion object {
        fun create(
            todaySteps: Int,
            goalSteps: Int,
            days: List<TodayDay>,
            selectedDayEpochMillis: Long,
            summary: TodaySummary,
        ): TodayUiState {
            require(days.isNotEmpty())
            val boundedDays = days.takeLast(7).toList()
            val selected = boundedDays.firstOrNull {
                it.epochMillis == selectedDayEpochMillis
            }?.epochMillis ?: boundedDays.last().epochMillis
            return TodayUiState(
                todaySteps = todaySteps.coerceAtLeast(0),
                goalSteps = goalSteps.coerceAtLeast(0),
                days = boundedDays,
                selectedDayEpochMillis = selected,
                summary = summary,
            )
        }
    }
}
