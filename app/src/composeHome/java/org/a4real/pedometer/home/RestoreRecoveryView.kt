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
import android.util.AttributeSet
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.RestoreRecoveryHost

class RestoreRecoveryView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), RestoreRecoveryHost {

    private var model by mutableStateOf<RestoreRecoveryHost.Model?>(null)
    private var actions by mutableStateOf<RestoreRecoveryHost.Actions?>(null)

    @Composable
    override fun Content() {
        model?.let { current ->
            RestoreRecoveryContent(model = current, actions = actions)
        }
    }

    override fun bindRestoreRecovery(
        model: RestoreRecoveryHost.Model,
        actions: RestoreRecoveryHost.Actions,
    ) {
        this.model = model
        this.actions = actions
    }
}

private data class RestorePalette(
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val track: Color,
)

@Composable
private fun restorePalette(): RestorePalette {
    val context = LocalContext.current
    val dark = remember(context) { isDarkRestoreTheme(context) }
    return if (dark) {
        RestorePalette(
            surface = colorResource(R.color.steps_trail_dark_surface),
            ink = colorResource(R.color.steps_trail_dark_ink),
            muted = colorResource(R.color.steps_trail_dark_muted),
            accent = colorResource(R.color.steps_trail_dark_accent),
            track = colorResource(R.color.steps_trail_dark_track),
        )
    } else {
        RestorePalette(
            surface = colorResource(R.color.steps_trail_surface),
            ink = colorResource(R.color.steps_trail_ink),
            muted = colorResource(R.color.steps_trail_muted),
            accent = colorResource(R.color.steps_trail_accent),
            track = colorResource(R.color.steps_trail_track),
        )
    }
}

private fun isDarkRestoreTheme(context: Context): Boolean {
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

@Composable
private fun RestoreRecoveryContent(
    model: RestoreRecoveryHost.Model,
    actions: RestoreRecoveryHost.Actions?,
) {
    val palette = restorePalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            text = model.title,
            modifier = Modifier.fillMaxWidth(),
            style = TextStyle(
                color = palette.ink,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            ),
        )
        Spacer(modifier = Modifier.height(12.dp))
        BasicText(
            text = model.message,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
            style = TextStyle(
                color = palette.muted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            ),
        )
        if (model.progressVisible) {
            Spacer(modifier = Modifier.height(20.dp))
            RecoveryProgress(label = model.message, palette = palette)
        }
        if (model.retryVisible) {
            Spacer(modifier = Modifier.height(24.dp))
            RecoveryButton(
                label = stringResource(R.string.restore_recovery_retry),
                enabled = model.retryEnabled,
                primary = true,
                palette = palette,
                onClick = { actions?.onRetry() },
            )
        }
        if (model.restoreVisible) {
            Spacer(modifier = Modifier.height(24.dp))
            RecoveryButton(
                label = stringResource(R.string.restore_pending_restore),
                enabled = model.restoreEnabled,
                primary = true,
                palette = palette,
                onClick = { actions?.onRestore() },
            )
        }
        if (model.discardVisible) {
            Spacer(modifier = Modifier.height(12.dp))
            RecoveryButton(
                label = stringResource(R.string.restore_pending_discard),
                enabled = model.discardEnabled,
                primary = false,
                palette = palette,
                onClick = { actions?.onDiscard() },
            )
        }
    }
}

@Composable
private fun RecoveryProgress(
    label: String,
    palette: RestorePalette,
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(palette.track)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
    ) {
        drawLine(
            color = palette.accent,
            start = Offset(0f, center.y),
            end = Offset(size.width, center.y),
            strokeWidth = size.height,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12.dp.toPx(), 7.dp.toPx())),
        )
    }
}

@Composable
private fun RecoveryButton(
    label: String,
    enabled: Boolean,
    primary: Boolean,
    palette: RestorePalette,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (primary) palette.accent else Color.Transparent)
            .then(if (primary) Modifier else Modifier.border(1.dp, palette.track, shape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = (if (primary) palette.surface else palette.ink)
                    .copy(alpha = if (enabled) 1f else 0.38f),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            ),
        )
    }
}
