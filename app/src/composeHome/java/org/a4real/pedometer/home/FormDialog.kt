@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package org.a4real.pedometer.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.a4real.pedometer.R

@Composable
internal fun FormDialog(
    title: String,
    message: String?,
    onDismissRequest: () -> Unit,
    onSave: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val palette = homePalette()
    val shape = RoundedCornerShape(16.dp)
    var submitting by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.padding(16.dp)) {
            Column(
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .shadow(8.dp, shape)
                    .background(palette.surface, shape)
                    .border(1.dp, palette.track, shape)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                BasicText(
                    text = title,
                    style = TextStyle(
                        color = palette.ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                if (!message.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    BasicText(
                        text = message,
                        style = TextStyle(
                            color = palette.muted,
                            fontSize = 14.sp,
                        ),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                content()
                Spacer(modifier = Modifier.height(20.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    FormDialogButton(
                        label = stringResource(android.R.string.cancel),
                        palette = palette,
                        onClick = onDismissRequest,
                    )
                    FormDialogButton(
                        label = stringResource(R.string.save),
                        palette = palette,
                        emphasized = true,
                        onClick = {
                            if (!submitting) {
                                submitting = true
                                if (onSave()) {
                                    onDismissRequest()
                                } else {
                                    submitting = false
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FormDialogButton(
    label: String,
    palette: HomePalette,
    emphasized: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = if (emphasized) palette.accent else palette.ink,
                fontSize = 16.sp,
                fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
            ),
        )
    }
}

@Composable
internal fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    singleLine: Boolean,
    palette: HomePalette,
    accessibilityLabel: String = placeholder,
    requestInitialFocus: Boolean = false,
) {
    val focusRequester = remember { FocusRequester() }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            autoCorrect = keyboardType == KeyboardType.Text,
        ),
        textStyle = TextStyle(color = palette.ink, fontSize = 16.sp),
        cursorBrush = SolidColor(palette.accent),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .focusRequester(focusRequester)
            .semantics { contentDescription = accessibilityLabel },
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .background(palette.track.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    BasicText(
                        text = placeholder,
                        style = TextStyle(color = palette.muted, fontSize = 16.sp),
                    )
                }
                innerTextField()
            }
        },
    )
    if (requestInitialFocus) {
        LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
    }
}
