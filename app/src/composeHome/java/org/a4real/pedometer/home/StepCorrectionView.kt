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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.StepCorrectionHost

class StepCorrectionView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), StepCorrectionHost {

    private var state by mutableStateOf<CorrectionState?>(null)

    @Composable
    override fun Content() {
        state?.let { current ->
            StepCorrectionDialog(
                state = current,
                onClose = { state = null },
            )
        }
    }

    override fun showStepCorrection(
        initialSteps: Int,
        maxDigits: Int,
        actions: StepCorrectionHost.Actions,
    ) {
        state = CorrectionState(initialSteps, maxDigits, actions)
    }
}

private data class CorrectionState(
    val initialSteps: Int,
    val maxDigits: Int,
    val actions: StepCorrectionHost.Actions,
)

@Composable
private fun StepCorrectionDialog(
    state: CorrectionState,
    onClose: () -> Unit,
) {
    val palette = homePalette()
    var value by remember(state) { mutableStateOf(state.initialSteps.toString()) }
    var errorRes by remember(state) { mutableStateOf<Int?>(null) }
    FormDialog(
        title = stringResource(R.string.correct_steps_dialog_title),
        message = stringResource(R.string.correct_steps_dialog_message),
        onDismissRequest = onClose,
        onSave = {
            val parsed = value.toIntOrNull()
            if (parsed == null || parsed < 0) {
                errorRes = R.string.correct_steps_dialog_message
                false
            } else {
                val error = state.actions.onSave(parsed)
                if (error == StepCorrectionHost.SAVE_OK) {
                    true
                } else {
                    errorRes = error
                    false
                }
            }
        },
    ) {
        FormTextField(
            value = value,
            onValueChange = { candidate ->
                if (candidate.length <= state.maxDigits && candidate.all { it.isDigit() }) {
                    value = candidate
                    errorRes = null
                }
            },
            placeholder = stringResource(R.string.hint_steps),
            keyboardType = KeyboardType.Number,
            singleLine = true,
            palette = palette,
            requestInitialFocus = true,
        )
        errorRes?.let { res ->
            Spacer(modifier = Modifier.height(6.dp))
            BasicText(
                text = stringResource(res),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = TextStyle(
                    color = colorResource(R.color.step_correction_error),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}
