package org.a4real.pedometer.home

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.RatingBar
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.TrainingOverviewHost
import kotlin.math.roundToInt

class TrainingOverviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), TrainingOverviewHost {

    private var state by mutableStateOf<TrainingOverviewUiState?>(null)
    private var editorBinding by mutableStateOf<TrainingOverviewHost.DialogBinding?>(null)
    private var startActions: TrainingOverviewHost.Actions? = null

    @Composable
    override fun Content() {
        Box(modifier = Modifier.fillMaxSize()) {
            when (val current = state) {
                is TrainingOverviewUiState.Summary -> TrainingOverviewSummaryContent(binding = current.binding)
                is TrainingOverviewUiState.Month -> TrainingOverviewMonthContent(headline = current.headline)
                is TrainingOverviewUiState.Empty -> {
                    if (current.empty) {
                        TrainingOverviewEmptyContent()
                    }
                }
                is TrainingOverviewUiState.Start -> TrainingOverviewStartContent(actions = current.actions)
                null -> Unit
            }
            editorBinding?.let { dialog ->
                key(dialog.dialogToken) {
                    TrainingEditorDialog(
                        dialog = dialog,
                        actions = startActions,
                        onClose = { editorBinding = null },
                    )
                }
            }
        }
    }

    override fun bindSummary(binding: TrainingOverviewHost.SummaryBinding) {
        state = TrainingOverviewUiState.Summary(binding)
    }

    override fun bindMonthHeadline(headline: String) {
        state = TrainingOverviewUiState.Month(headline)
    }

    override fun bindEmptyState(empty: Boolean) {
        state = TrainingOverviewUiState.Empty(empty)
    }

    override fun bindStartAffordance(actions: TrainingOverviewHost.Actions) {
        startActions = actions
        state = TrainingOverviewUiState.Start(actions)
    }

    override fun showTrainingEditor(binding: TrainingOverviewHost.DialogBinding) {
        editorBinding = binding
    }
}

private sealed interface TrainingOverviewUiState {
    data class Summary(val binding: TrainingOverviewHost.SummaryBinding) : TrainingOverviewUiState
    data class Month(val headline: String) : TrainingOverviewUiState
    data class Empty(val empty: Boolean) : TrainingOverviewUiState
    data class Start(val actions: TrainingOverviewHost.Actions) : TrainingOverviewUiState
}

@Composable
private fun TrainingOverviewSummaryContent(binding: TrainingOverviewHost.SummaryBinding) {
    val palette = homePalette()
    val shape = RoundedCornerShape(16.dp)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .shadow(1.dp, shape)
            .background(palette.background, shape)
            .border(1.dp, palette.track.copy(alpha = 0.7f), shape)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stepsFontSize = remember(binding.stepsText, maxWidth, density, measurer) {
                val fontScale = density.fontScale.coerceAtLeast(1f)
                val availablePx = with(density) { maxWidth.toPx() }
                listOf(39, 36, 32, 28, 24)
                    .map { (it / fontScale).roundToInt() }
                    .firstOrNull { candidate ->
                        measurer.measure(
                            text = binding.stepsText.orEmpty(),
                            style = TextStyle(
                                fontSize = candidate.sp,
                                fontWeight = FontWeight.Normal,
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                            softWrap = false,
                        ).size.width <= availablePx
                    }?.sp ?: 22.sp
            }
            BasicText(
                text = binding.stepsText.orEmpty(),
                modifier = Modifier.align(Alignment.TopCenter),
                style = TextStyle(
                    color = palette.ink,
                    fontSize = stepsFontSize,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_directions_walk_65black_30dp),
                contentDescription = null,
                colorFilter = ColorFilter.tint(palette.muted),
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            BasicText(
                text = stringResource(R.string.steps),
                style = TextStyle(
                    color = palette.muted,
                    fontSize = 14.sp,
                ),
                maxLines = 1,
                softWrap = false,
            )
            Spacer(modifier = Modifier.width(2.dp))
            BasicText(
                text = stringResource(R.string.since),
                style = TextStyle(
                    color = palette.muted,
                    fontSize = 14.sp,
                ),
                maxLines = 1,
                softWrap = false,
            )
            Spacer(modifier = Modifier.width(2.dp))
            BasicText(
                text = binding.sinceText.orEmpty(),
                style = TextStyle(
                    color = palette.muted,
                    fontSize = 14.sp,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        TrainingOverviewSummaryMetrics(binding = binding, palette = palette)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainingOverviewSummaryMetrics(
    binding: TrainingOverviewHost.SummaryBinding,
    palette: HomePalette,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TrainingOverviewMetric(
            iconRes = R.drawable.ic_fire_65black_40dp,
            value = binding.caloriesValue,
            unit = binding.caloriesUnit,
            palette = palette,
        )
        TrainingOverviewMetric(
            iconRes = R.drawable.ic_transfer_within_a_station_65black_30px,
            value = binding.distanceValue,
            unit = binding.distanceUnit,
            palette = palette,
        )
        TrainingOverviewMetric(
            iconRes = R.drawable.ic_clock_grey600_24dp,
            value = binding.durationText,
            unit = stringResource(R.string.training_card_duration),
            palette = palette,
        )
    }
}

@Composable
private fun TrainingOverviewMetric(
    iconRes: Int,
    value: String,
    unit: String?,
    palette: HomePalette,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.muted),
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        BasicText(
            text = value.orEmpty(),
            style = TextStyle(
                color = palette.ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
        )
        if (!unit.isNullOrEmpty()) {
            Spacer(modifier = Modifier.width(2.dp))
            BasicText(
                text = unit,
                style = TextStyle(
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}

@Composable
private fun TrainingOverviewMonthContent(headline: String) {
    val palette = homePalette()
    BasicText(
        text = headline.orEmpty(),
        modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp),
        style = TextStyle(
            color = palette.muted,
            fontSize = 16.sp,
        ),
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun TrainingOverviewEmptyContent() {
    val palette = homePalette()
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
                painter = painterResource(R.drawable.ic_directions_run),
                contentDescription = null,
                colorFilter = ColorFilter.tint(palette.onAccent),
                modifier = Modifier.size(100.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            BasicText(
                text = stringResource(R.string.training_overview_empty),
                style = TextStyle(
                    color = palette.onAccent,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                ),
            )
        }
    }
}

@Composable
private fun TrainingOverviewStartContent(actions: TrainingOverviewHost.Actions) {
    val palette = homePalette()
    val startDescription = stringResource(R.string.a11y_start_training)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(palette.accent)
                .clickable(role = Role.Button) { actions.onStartTrainingClicked() }
                .semantics { contentDescription = startDescription },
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
private fun TrainingEditorDialog(
    dialog: TrainingOverviewHost.DialogBinding,
    actions: TrainingOverviewHost.Actions?,
    onClose: () -> Unit,
) {
    val palette = homePalette()
    var name by remember(dialog.dialogToken) { mutableStateOf(dialog.initialName.orEmpty()) }
    var description by remember(dialog.dialogToken) { mutableStateOf(dialog.initialDescription.orEmpty()) }
    var feeling by remember(dialog.dialogToken) {
        val original = dialog.initialFeeling.takeUnless { it.isNaN() } ?: 0f
        mutableStateOf((original.coerceIn(0f, 5f) * 2f).roundToInt() / 2f)
    }
    val feelingLabel = stringResource(R.string.hint_training_feeling)
    FormDialog(
        title = stringResource(R.string.training_input_title),
        message = stringResource(R.string.training_input_message),
        onDismissRequest = onClose,
        onSave = {
            actions?.onSaveTraining(dialog.trainingId, name, description, feeling) ?: false
        },
    ) {
        FormTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = stringResource(R.string.hint_training_title),
            keyboardType = KeyboardType.Text,
            singleLine = true,
            palette = palette,
            requestInitialFocus = true,
        )
        Spacer(modifier = Modifier.height(12.dp))
        FormTextField(
            value = description,
            onValueChange = { description = it },
            placeholder = stringResource(R.string.hint_training_description),
            keyboardType = KeyboardType.Text,
            singleLine = false,
            palette = palette,
        )
        Spacer(modifier = Modifier.height(16.dp))
        BasicText(
            text = feelingLabel,
            style = TextStyle(
                color = palette.ink,
                fontSize = 16.sp,
            ),
        )
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { context ->
                    RatingBar(context).apply {
                        numStars = 5
                        stepSize = 0.5f
                        rating = feeling
                        contentDescription = feelingLabel
                        setOnRatingBarChangeListener { _, rating, fromUser ->
                            if (fromUser) {
                                feeling = rating
                            }
                        }
                    }
                },
                update = { ratingBar ->
                    if (ratingBar.rating != feeling) {
                        ratingBar.rating = feeling
                    }
                },
            )
        }
    }
}
