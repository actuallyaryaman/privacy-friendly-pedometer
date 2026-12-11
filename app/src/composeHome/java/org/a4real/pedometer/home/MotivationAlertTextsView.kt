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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.MotivationAlertTextsHost
import kotlin.math.abs

class MotivationAlertTextsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), MotivationAlertTextsHost {

    private var binding by mutableStateOf<MotivationAlertTextsHost.Binding?>(null)
    private var dialogBinding by mutableStateOf<MotivationAlertTextsHost.DialogBinding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            Box(modifier = Modifier.fillMaxSize()) {
                MotivationAlertTextsContent(binding = current)
                dialogBinding?.let { dialog ->
                    key(dialog.dialogToken) {
                        MotivationTextDialog(
                            dialog = dialog,
                            actions = current.actions,
                            onClose = { dialogBinding = null },
                        )
                    }
                }
            }
        }
    }

    override fun bindMotivationAlertTexts(binding: MotivationAlertTextsHost.Binding) {
        this.binding = binding
    }

    override fun showMotivationDialog(binding: MotivationAlertTextsHost.DialogBinding) {
        dialogBinding = binding
    }
}

@Composable
private fun MotivationAlertTextsContent(binding: MotivationAlertTextsHost.Binding) {
    val palette = homePalette()
    val scrollState = rememberScrollState()
    val addDescription = stringResource(R.string.a11y_add)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        if (binding.entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.accent),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_bell_plus_white_24dp),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(palette.onAccent),
                        modifier = Modifier.size(100.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    BasicText(
                        text = stringResource(R.string.motivation_alert_empty),
                        style = TextStyle(
                            color = palette.onAccent,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
            ) {
                binding.entries.forEachIndexed { index, text ->
                    MotivationAlertTextRow(
                        index = index,
                        text = text.orEmpty(),
                        binding = binding,
                        palette = palette,
                    )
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
                painter = painterResource(R.drawable.ic_bell_plus_white_24dp),
                contentDescription = null,
                colorFilter = ColorFilter.tint(palette.onAccent),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun MotivationAlertTextRow(
    index: Int,
    text: String,
    binding: MotivationAlertTextsHost.Binding,
    palette: HomePalette,
) {
    val density = LocalDensity.current
    var menuOpen by remember(index, text) { mutableStateOf(false) }
    var offsetX by remember(index, text) { mutableFloatStateOf(0f) }
    val swipeThresholdPx = with(density) { 96.dp.toPx() }
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .graphicsLayer { translationX = offsetX }
                .pointerInput(index, text) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (abs(offsetX) > swipeThresholdPx) {
                                binding.actions.onRemoveClicked(index)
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
                .clickable(role = Role.Button) { binding.actions.onItemClicked(index) }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = text,
                modifier = Modifier.weight(1f),
                style = TextStyle(color = palette.ink, fontSize = 16.sp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            MotivationAlertTextOverflowButton(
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
                        .widthIn(min = 160.dp, max = 260.dp)
                        .shadow(8.dp, RoundedCornerShape(12.dp))
                        .background(palette.surface, RoundedCornerShape(12.dp))
                        .border(1.dp, palette.track, RoundedCornerShape(12.dp))
                        .padding(vertical = 8.dp),
                ) {
                    MotivationAlertTextMenuRow(
                        label = stringResource(R.string.edit),
                        palette = palette,
                        onClick = {
                            menuOpen = false
                            binding.actions.onEditClicked(index)
                        },
                    )
                    MotivationAlertTextMenuRow(
                        label = stringResource(R.string.delete),
                        palette = palette,
                        onClick = {
                            menuOpen = false
                            binding.actions.onRemoveClicked(index)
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
private fun MotivationAlertTextOverflowButton(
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
private fun MotivationAlertTextMenuRow(
    label: String,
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
                fontWeight = FontWeight.Normal,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun MotivationTextDialog(
    dialog: MotivationAlertTextsHost.DialogBinding,
    actions: MotivationAlertTextsHost.Actions,
    onClose: () -> Unit,
) {
    val palette = homePalette()
    var text by remember(dialog.dialogToken) { mutableStateOf(dialog.initialText.orEmpty()) }
    FormDialog(
        title = stringResource(R.string.motivation_alert_input_title),
        message = stringResource(R.string.motivation_alert_input_message),
        onDismissRequest = onClose,
        onSave = { actions.onSaveMotivationText(dialog.initialPosition, dialog.initialText, text) },
    ) {
        FormTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = "",
            keyboardType = KeyboardType.Text,
            singleLine = false,
            palette = palette,
            accessibilityLabel = stringResource(R.string.pref_title_notification_motivation_alert_texts),
            requestInitialFocus = true,
        )
    }
}
