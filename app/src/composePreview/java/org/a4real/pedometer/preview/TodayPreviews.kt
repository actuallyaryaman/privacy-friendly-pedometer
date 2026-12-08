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

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

@Preview(name = "Today light", showBackground = true)
@Composable
private fun TodayLightPreview() {
    PedometerPreviewTheme(darkTheme = false) {
        TodayScreen(
            state = PreviewFixtures.today(),
            onDaySelected = {},
        )
    }
}

@Preview(name = "Today dark", showBackground = true)
@Composable
private fun TodayDarkPreview() {
    PedometerPreviewTheme(darkTheme = true) {
        TodayScreen(
            state = PreviewFixtures.today(),
            onDaySelected = {},
        )
    }
}

@Preview(name = "Today wide", showBackground = true, widthDp = 900, heightDp = 640)
@Composable
private fun TodayWidePreview() {
    PedometerPreviewTheme(darkTheme = false) {
        TodayScreen(
            state = PreviewFixtures.today(),
            onDaySelected = {},
        )
    }
}

@Preview(name = "Today earlier selection", showBackground = true)
@Composable
private fun TodayEarlierSelectionPreview() {
    PedometerPreviewTheme(darkTheme = false) {
        TodayScreen(
            state = PreviewFixtures.earlierSelection(),
            onDaySelected = {},
        )
    }
}

@Preview(name = "Today no speed", showBackground = true)
@Composable
private fun TodayNoSpeedPreview() {
    PedometerPreviewTheme(darkTheme = false) {
        TodayScreen(
            state = PreviewFixtures.noSpeed(),
            onDaySelected = {},
        )
    }
}

@Preview(name = "Today no goal", showBackground = true)
@Composable
private fun TodayNoGoalPreview() {
    PedometerPreviewTheme(darkTheme = false) {
        TodayScreen(
            state = PreviewFixtures.zeroGoal(),
            onDaySelected = {},
        )
    }
}

@Preview(name = "Today over goal", showBackground = true)
@Composable
private fun TodayOverGoalPreview() {
    PedometerPreviewTheme(darkTheme = false) {
        TodayScreen(
            state = PreviewFixtures.overGoal(),
            onDaySelected = {},
        )
    }
}
