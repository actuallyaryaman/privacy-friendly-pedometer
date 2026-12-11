package org.a4real.pedometer.home

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.a4real.pedometer.R

data class NotificationSettingsBinding(
    val showSteps: Boolean,
    val showDistance: Boolean,
    val showCalories: Boolean,
    val motivationEnabled: Boolean,
    val timeSummary: String,
    val criterionSummary: String,
    val criterionValue: String,
    val criterionEntries: List<String>,
    val criterionValues: List<String>,
    val onShowStepsChanged: (Boolean) -> Unit,
    val onShowDistanceChanged: (Boolean) -> Unit,
    val onShowCaloriesChanged: (Boolean) -> Unit,
    val onMotivationEnabledChanged: (Boolean) -> Unit,
    val onTimeClicked: () -> Unit,
    val onCriterionSelected: (String) -> Unit,
    val onMotivationTextsClicked: () -> Unit,
)

class NotificationSettingsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr) {

    private var binding by mutableStateOf<NotificationSettingsBinding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            NotificationSettingsContent(binding = current)
        }
    }

    fun bindNotificationSettings(binding: NotificationSettingsBinding) {
        this.binding = binding
    }
}

@Composable
private fun NotificationSettingsContent(binding: NotificationSettingsBinding) {
    val palette = homePalette()
    val scrollState = rememberScrollState()
    var showCriterionDialog by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(scrollState),
    ) {
        NotificationCategoryHeader(title = stringResource(R.string.pref_group_title_permanent_notification))
        BasicText(
            text = stringResource(R.string.pref_summary_notification_permanent),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            style = TextStyle(color = palette.muted, fontSize = 14.sp),
        )
        NotificationSwitchRow(
            title = stringResource(R.string.pref_title_notification_permanent_show_steps),
            checked = binding.showSteps,
            palette = palette,
            onCheckedChange = binding.onShowStepsChanged,
        )
        NotificationSwitchRow(
            title = stringResource(R.string.pref_title_notification_permanent_show_distance),
            checked = binding.showDistance,
            palette = palette,
            onCheckedChange = binding.onShowDistanceChanged,
        )
        NotificationSwitchRow(
            title = stringResource(R.string.pref_title_notification_permanent_show_calories),
            checked = binding.showCalories,
            palette = palette,
            onCheckedChange = binding.onShowCaloriesChanged,
        )
        NotificationCategoryHeader(title = stringResource(R.string.pref_group_title_motivation_alert))
        NotificationSwitchRow(
            title = stringResource(R.string.pref_title_notification_motivation_alert_enabled),
            checked = binding.motivationEnabled,
            palette = palette,
            onCheckedChange = binding.onMotivationEnabledChanged,
        )
        NotificationNavRow(
            title = stringResource(R.string.pref_title_notification_motivation_alert_time),
            summary = binding.timeSummary,
            palette = palette,
            onClick = binding.onTimeClicked,
        )
        NotificationNavRow(
            title = stringResource(R.string.pref_title_notification_motivation_alert_criterion),
            summary = binding.criterionSummary,
            palette = palette,
            onClick = { showCriterionDialog = true },
        )
        NotificationNavRow(
            title = stringResource(R.string.pref_title_notification_motivation_alert_texts),
            summary = null,
            palette = palette,
            onClick = binding.onMotivationTextsClicked,
        )
    }
    if (showCriterionDialog) {
        NotificationCriterionDialog(
            binding = binding,
            onDismiss = { showCriterionDialog = false },
        )
    }
}

@Composable
private fun NotificationCategoryHeader(title: String) {
    val palette = homePalette()
    BasicText(
        text = title,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading() }
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        style = TextStyle(
            color = palette.accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        ),
        maxLines = 2,
    )
}

@Composable
private fun NotificationSwitchRow(
    title: String,
    checked: Boolean,
    palette: HomePalette,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = title,
            modifier = Modifier.weight(1f),
            style = TextStyle(color = palette.ink, fontSize = 16.sp),
        )
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (checked) palette.accent else palette.track)
                .padding(4.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (checked) palette.onAccent else palette.surface),
            )
        }
    }
    NotificationDivider(palette = palette)
}

@Composable
private fun NotificationNavRow(
    title: String,
    summary: String?,
    palette: HomePalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(color = palette.ink, fontSize = 16.sp),
            )
            if (!summary.isNullOrEmpty()) {
                BasicText(
                    text = summary,
                    modifier = Modifier.padding(top = 2.dp),
                    style = TextStyle(color = palette.muted, fontSize = 14.sp),
                )
            }
        }
    }
    NotificationDivider(palette = palette)
}

@Composable
private fun NotificationDivider(palette: HomePalette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.track.copy(alpha = 0.7f)),
    )
}

@Composable
private fun NotificationCriterionDialog(
    binding: NotificationSettingsBinding,
    onDismiss: () -> Unit,
) {
    val palette = homePalette()
    val shape = RoundedCornerShape(16.dp)
    Dialog(
        onDismissRequest = onDismiss,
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
                    .padding(20.dp)
                    .selectableGroup(),
            ) {
                BasicText(
                    text = stringResource(R.string.pref_title_notification_motivation_alert_criterion),
                    style = TextStyle(
                        color = palette.ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Spacer(modifier = Modifier.height(12.dp))
                binding.criterionEntries.forEachIndexed { index, label ->
                    val value = binding.criterionValues.getOrNull(index) ?: return@forEachIndexed
                    val isSelected = value == binding.criterionValue
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = isSelected, role = Role.RadioButton) {
                                binding.onCriterionSelected(value)
                                onDismiss()
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .border(
                                    2.dp,
                                    if (isSelected) palette.accent else palette.muted,
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.padding(start = 12.dp))
                        BasicText(
                            text = label,
                            modifier = Modifier.weight(1f),
                            style = TextStyle(
                                color = if (isSelected) palette.accent else palette.ink,
                                fontSize = 16.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                        )
                    }
                }
            }
        }
    }
}
