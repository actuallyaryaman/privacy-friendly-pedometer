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

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class TodayPalette(
    val background: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val track: Color,
    val chartMuted: Color,
)

private val LightTodayPalette = TodayPalette(
    background = Color(0xFFF5F0E6),
    ink = Color(0xFF1F1D18),
    muted = Color(0xFF6E695E),
    accent = Color(0xFF50683C),
    track = Color(0xFFC6CDB4),
    chartMuted = Color(0xFFC4CDAA),
)

private val DarkTodayPalette = TodayPalette(
    background = Color(0xFF151A13),
    ink = Color(0xFFF3EEE4),
    muted = Color(0xFFA8A294),
    accent = Color(0xFFA2B790),
    track = Color(0xFF37402F),
    chartMuted = Color(0xFF637057),
)

internal val LocalTodayPalette = staticCompositionLocalOf { LightTodayPalette }

@Composable
fun PedometerPreviewTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalTodayPalette provides if (darkTheme) DarkTodayPalette else LightTodayPalette,
        content = content,
    )
}
