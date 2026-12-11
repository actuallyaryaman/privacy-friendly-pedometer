package org.a4real.pedometer.home

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.WalkingModeLearningHost

class WalkingModeLearningView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), WalkingModeLearningHost {

    private var binding by mutableStateOf<WalkingModeLearningHost.Binding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            WalkingModeLearningContent(binding = current)
        }
    }

    override fun bindLearning(binding: WalkingModeLearningHost.Binding) {
        this.binding = binding
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalkingModeLearningContent(binding: WalkingModeLearningHost.Binding) {
    val palette = homePalette()
    val scrollState = rememberScrollState()
    val stopLabel = stringResource(R.string.walking_mode_learning_stop)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(scrollState)
            .padding(16.dp),
    ) {
        BasicText(
            text = stringResource(R.string.walking_mode_learning_description),
            modifier = Modifier.padding(top = 20.dp),
            style = TextStyle(color = palette.ink, fontSize = 16.sp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BasicText(
                text = stringResource(R.string.walking_mode_learning_distance_description),
                style = TextStyle(color = palette.ink, fontSize = 16.sp),
            )
            BasicText(
                text = binding.distanceValue.orEmpty(),
                style = TextStyle(color = palette.ink, fontSize = 16.sp),
            )
            BasicText(
                text = binding.distanceTitle.orEmpty(),
                style = TextStyle(color = palette.ink, fontSize = 16.sp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BasicText(
                text = stringResource(R.string.walking_mode_learning_steps_description),
                style = TextStyle(color = palette.ink, fontSize = 16.sp),
            )
            BasicText(
                text = binding.stepsText.orEmpty(),
                style = TextStyle(
                    color = palette.ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.accent)
                .clickable(role = Role.Button) { binding.actions.onStopClicked() }
                .semantics { contentDescription = stopLabel }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = stopLabel,
                style = TextStyle(
                    color = palette.onAccent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                ),
            )
        }
    }
}
