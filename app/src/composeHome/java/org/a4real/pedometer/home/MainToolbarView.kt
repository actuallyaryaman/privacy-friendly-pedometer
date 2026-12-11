package org.a4real.pedometer.home

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.MainToolbarHost

class MainToolbarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), MainToolbarHost {

    private var binding by mutableStateOf<MainToolbarHost.Binding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            MainToolbarContent(binding = current)
        }
    }

    override fun bindMainToolbar(binding: MainToolbarHost.Binding?) {
        this.binding = binding
    }
}

@Composable
private fun MainToolbarContent(binding: MainToolbarHost.Binding) {
    val foreground = colorResource(R.color.shell_toolbar_ink)
    val actionLabel = stringResource(
        if (binding.trackingEnabled) R.string.pause_step_detection else R.string.continue_step_detection,
    )
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = binding.title.orEmpty(),
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp, end = 8.dp),
            style = TextStyle(
                color = foreground,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) {
                    if (binding.trackingEnabled) {
                        binding.actions.onPauseClicked()
                    } else {
                        binding.actions.onContinueClicked()
                    }
                }
                .semantics { contentDescription = actionLabel },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(
                    if (binding.trackingEnabled) {
                        R.drawable.shell_toolbar_ic_pause
                    } else {
                        R.drawable.shell_toolbar_ic_play
                    },
                ),
                contentDescription = null,
                colorFilter = ColorFilter.tint(foreground),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
