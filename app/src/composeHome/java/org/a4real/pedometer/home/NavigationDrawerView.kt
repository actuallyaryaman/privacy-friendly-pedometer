package org.a4real.pedometer.home

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.NavigationDrawerHost
import kotlin.math.roundToInt

class NavigationDrawerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), NavigationDrawerHost {

    private var binding by mutableStateOf<NavigationDrawerHost.Binding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            NavigationDrawerContent(binding = current)
        }
    }

    override fun bindNavigationDrawer(binding: NavigationDrawerHost.Binding) {
        this.binding = binding
    }
}

@Composable
private fun NavigationDrawerContent(binding: NavigationDrawerHost.Binding) {
    val palette = homePalette()
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
            .verticalScroll(scrollState),
    ) {
        NavigationDrawerHeader()
        binding.entries.forEachIndexed { index, entry ->
            if (index > 0 && entry.groupId != binding.entries[index - 1].groupId) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.track.copy(alpha = 0.7f)),
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            NavigationDrawerRow(
                entry = entry,
                selected = entry.itemId == binding.selectedItemId,
                palette = palette,
                onClick = { binding.actions.onItemClicked(entry.itemId) },
            )
        }
    }
}

@Composable
private fun NavigationDrawerHeader() {
    val headerBackground = colorResource(R.color.shell_drawer_header)
    val headerText = colorResource(R.color.shell_drawer_header_text)
    val title = stringResource(R.string.app_name)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 160.dp)
            .background(headerBackground)
            .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 20.dp),
    ) {
        val titleSize = remember(title, maxWidth, density, measurer) {
            val fontScale = density.fontScale.coerceAtLeast(1f)
            val availablePx = with(density) { maxWidth.toPx() }
            listOf(28, 26, 24, 22, 20, 18)
                .map { (it / fontScale).roundToInt() }
                .firstOrNull { candidate ->
                    measurer.measure(
                        text = title,
                        style = TextStyle(
                            fontSize = candidate.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    ).size.width <= availablePx
                }?.sp ?: 18.sp
        }
        BasicText(
            text = title,
            modifier = Modifier.align(Alignment.BottomStart),
            style = TextStyle(
                color = headerText,
                fontSize = titleSize,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NavigationDrawerRow(
    entry: NavigationDrawerHost.Entry,
    selected: Boolean,
    palette: HomePalette,
    onClick: () -> Unit,
) {
    val selectedBackground = palette.accent.copy(alpha = 0.14f).compositeOver(palette.surface)
    val title = entry.title.orEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(if (selected) selectedBackground else palette.surface)
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        entry.icon?.let { bitmap ->
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                colorFilter = ColorFilter.tint(if (selected) palette.accent else palette.ink),
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(32.dp))
        }
        BasicText(
            text = title,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = if (selected) palette.accent else palette.ink,
                fontSize = 16.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
