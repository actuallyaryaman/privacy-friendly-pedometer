package org.a4real.pedometer.home

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import org.a4real.pedometer.R

internal data class HomePalette(
    val background: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val track: Color,
    val onAccent: Color,
)

@Composable
internal fun homePalette(): HomePalette {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val dark = remember(context, configuration) { isDarkHomeTheme(context) }
    return if (dark) {
        HomePalette(
            background = colorResource(R.color.steps_trail_dark_surface),
            surface = colorResource(R.color.home_palette_dark_surface),
            ink = colorResource(R.color.steps_trail_dark_ink),
            muted = colorResource(R.color.steps_trail_dark_muted),
            accent = colorResource(R.color.steps_trail_dark_accent),
            track = colorResource(R.color.steps_trail_dark_track),
            onAccent = colorResource(R.color.steps_trail_dark_surface),
        )
    } else {
        HomePalette(
            background = colorResource(R.color.shell_toolbar_background),
            surface = colorResource(R.color.steps_trail_surface),
            ink = colorResource(R.color.shell_toolbar_ink),
            muted = colorResource(R.color.shell_toolbar_muted),
            accent = colorResource(R.color.shell_toolbar_moss),
            track = colorResource(R.color.shell_toolbar_track),
            onAccent = colorResource(R.color.steps_trail_surface),
        )
    }
}

private fun isDarkHomeTheme(context: Context): Boolean {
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
