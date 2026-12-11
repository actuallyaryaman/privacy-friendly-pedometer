package org.a4real.pedometer.home

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.HelpHost

class HelpView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), HelpHost {

    private var binding by mutableStateOf<HelpHost.Binding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            HelpContent(binding = current)
        }
    }

    override fun bindHelp(binding: HelpHost.Binding) {
        this.binding = binding
    }
}

@Composable
private fun HelpContent(binding: HelpHost.Binding) {
    val palette = homePalette()
    val scrollState = rememberScrollState()
    var expandedState by rememberSaveable { mutableStateOf("") }
    val expanded = remember(expandedState) {
        if (expandedState.isEmpty()) {
            emptySet()
        } else {
            expandedState.split(",").mapNotNull { it.toIntOrNull() }.toSet()
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(scrollState)
            .padding(vertical = 16.dp),
    ) {
        binding.entries.forEachIndexed { index, entry ->
            val isExpanded = expanded.contains(index)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) {
                        expandedState = (if (isExpanded) expanded - index else expanded + index)
                            .sorted()
                            .joinToString(",")
                    }
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_chevron_right_black_24dp),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(palette.muted),
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer { rotationZ = if (isExpanded) 90f else 0f },
                )
                Spacer(modifier = Modifier.width(8.dp))
                BasicText(
                    text = entry.title.orEmpty(),
                    modifier = Modifier.weight(1f),
                    style = TextStyle(
                        color = palette.ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
            if (isExpanded) {
                entry.paragraphs?.forEach { paragraph ->
                    BasicText(
                        text = paragraph.orEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 32.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                        style = TextStyle(
                            color = palette.ink,
                            fontSize = 16.sp,
                        ),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.track.copy(alpha = 0.7f)),
            )
        }
    }
}
