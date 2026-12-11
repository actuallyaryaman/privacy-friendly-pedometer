package org.a4real.pedometer.home

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.WalkingModesHost
import kotlin.math.abs

class WalkingModesView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), WalkingModesHost {

    private var binding by mutableStateOf<WalkingModesHost.Binding?>(null)
    private var dialogBinding by mutableStateOf<WalkingModesHost.DialogBinding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            Box(modifier = Modifier.fillMaxSize()) {
                WalkingModesContent(binding = current)
                dialogBinding?.let { dialog ->
                    key(dialog.dialogToken) {
                        WalkingModeDialog(
                            dialog = dialog,
                            actions = current.actions,
                            onClose = { dialogBinding = null },
                        )
                    }
                }
            }
        }
    }

    override fun bindWalkingModes(binding: WalkingModesHost.Binding) {
        this.binding = binding
    }

    override fun showWalkingModeDialog(binding: WalkingModesHost.DialogBinding) {
        dialogBinding = binding
    }
}

@Composable
private fun WalkingModesContent(binding: WalkingModesHost.Binding) {
    val palette = homePalette()
    val scrollState = rememberScrollState()
    val addDescription = stringResource(R.string.a11y_add)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface),
    ) {
        if (binding.entries.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
            ) {
                binding.entries.forEach { entry ->
                    WalkingModeRow(entry = entry, binding = binding, palette = palette)
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .size(56.dp)
                .clip(CircleShape)
                .background(palette.accent)
                .clickable(role = Role.Button) { binding.actions.onAddClicked() }
                .semantics { contentDescription = addDescription },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_plus_white_24dp),
                contentDescription = null,
                colorFilter = ColorFilter.tint(palette.onAccent),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun WalkingModeRow(
    entry: WalkingModesHost.Entry,
    binding: WalkingModesHost.Binding,
    palette: HomePalette,
) {
    val density = LocalDensity.current
    var menuOpen by remember(entry.id) { mutableStateOf(false) }
    var offsetX by remember(entry.id) { mutableFloatStateOf(0f) }
    val swipeThresholdPx = with(density) { 96.dp.toPx() }
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offsetX }
                .pointerInput(entry.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (abs(offsetX) > swipeThresholdPx) {
                                binding.actions.onRemoveClicked(entry.id)
                            }
                            offsetX = 0f
                        },
                        onDragCancel = { offsetX = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            offsetX += dragAmount
                            change.consume()
                        },
                    )
                }
                .clickable(role = Role.Button) { binding.actions.onItemClicked(entry.id) }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                BasicText(
                    text = entry.nameText.orEmpty(),
                    style = TextStyle(
                        color = palette.ink,
                        fontSize = 16.sp,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = stringResource(R.string.step_length),
                        style = TextStyle(
                            color = palette.ink,
                            fontSize = 16.sp,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    BasicText(
                        text = entry.stepLengthText.orEmpty(),
                        modifier = Modifier.width(68.dp),
                        style = TextStyle(
                            color = palette.ink,
                            fontSize = 16.sp,
                            textAlign = TextAlign.End,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    BasicText(
                        text = stringResource(R.string.walking_modes_unit_meters),
                        style = TextStyle(
                            color = palette.ink,
                            fontSize = 16.sp,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            WalkingModeOverflowButton(
                palette = palette,
                onClick = { menuOpen = true },
            )
        }
        if (menuOpen) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, with(density) { 48.dp.roundToPx() }),
                onDismissRequest = { menuOpen = false },
                properties = PopupProperties(focusable = true),
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 200.dp, max = 280.dp)
                        .shadow(8.dp, RoundedCornerShape(12.dp))
                        .background(palette.surface, RoundedCornerShape(12.dp))
                        .border(1.dp, palette.track, RoundedCornerShape(12.dp))
                        .padding(vertical = 8.dp),
                ) {
                    WalkingModeMenuRow(
                        label = stringResource(R.string.walking_mode_set_active),
                        checked = entry.active,
                        checkable = true,
                        palette = palette,
                        onClick = {
                            menuOpen = false
                            binding.actions.onSetActiveClicked(entry.id)
                        },
                    )
                    WalkingModeMenuRow(
                        label = stringResource(R.string.walking_mode_menu_learn),
                        checked = false,
                        checkable = false,
                        palette = palette,
                        onClick = {
                            menuOpen = false
                            binding.actions.onLearnClicked(entry.id)
                        },
                    )
                    WalkingModeMenuRow(
                        label = stringResource(R.string.edit),
                        checked = false,
                        checkable = false,
                        palette = palette,
                        onClick = {
                            menuOpen = false
                            binding.actions.onEditClicked(entry.id)
                        },
                    )
                    WalkingModeMenuRow(
                        label = stringResource(R.string.delete),
                        checked = false,
                        checkable = false,
                        palette = palette,
                        onClick = {
                            menuOpen = false
                            binding.actions.onRemoveClicked(entry.id)
                        },
                    )
                }
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.track.copy(alpha = 0.55f)),
    )
}

@Composable
private fun WalkingModeOverflowButton(
    palette: HomePalette,
    onClick: () -> Unit,
) {
    val optionsDescription = stringResource(R.string.a11y_options)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = optionsDescription },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_more_vert_black_24dp),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.muted),
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun WalkingModeMenuRow(
    label: String,
    checked: Boolean,
    checkable: Boolean,
    palette: HomePalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = palette.ink,
                fontSize = 16.sp,
                fontWeight = if (checkable && checked) FontWeight.SemiBold else FontWeight.Normal,
            ),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            softWrap = false,
        )
        if (checkable && checked) {
            BasicText(
                text = "\u2713",
                style = TextStyle(
                    color = palette.accent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

@Composable
private fun WalkingModeDialog(
    dialog: WalkingModesHost.DialogBinding,
    actions: WalkingModesHost.Actions,
    onClose: () -> Unit,
) {
    val palette = homePalette()
    var name by remember(dialog.dialogToken) { mutableStateOf(dialog.initialName.orEmpty()) }
    var stepLength by remember(dialog.dialogToken) { mutableStateOf(dialog.initialStepLengthText.orEmpty()) }
    FormDialog(
        title = stringResource(R.string.walking_mode_input_title),
        message = stringResource(R.string.walking_mode_input_message),
        onDismissRequest = onClose,
        onSave = { actions.onSaveWalkingMode(dialog.walkingModeId, name, stepLength) },
    ) {
        FormTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = stringResource(R.string.hint_walking_mode_name),
            keyboardType = KeyboardType.Text,
            singleLine = true,
            palette = palette,
            requestInitialFocus = true,
        )
        Spacer(modifier = Modifier.height(12.dp))
        FormTextField(
            value = stepLength,
            onValueChange = { stepLength = it },
            placeholder = stringResource(R.string.hint_walking_mode_step_length),
            keyboardType = KeyboardType.Decimal,
            singleLine = true,
            palette = palette,
        )
    }
}
