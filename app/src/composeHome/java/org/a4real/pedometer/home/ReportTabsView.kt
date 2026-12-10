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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.ReportTabsHost

class ReportTabsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), ReportTabsHost {

    private var titles by mutableStateOf<List<String>>(emptyList())
    private var selectedIndex by mutableStateOf(0)
    private var actions by mutableStateOf<ReportTabsHost.Actions?>(null)

    @Composable
    override fun Content() {
        ReportTabsContent(
            titles = titles,
            selectedIndex = selectedIndex,
            actions = actions,
        )
    }

    override fun bindReportTabs(
        titles: List<String>,
        selectedIndex: Int,
        actions: ReportTabsHost.Actions,
    ) {
        this.titles = titles
        this.selectedIndex = selectedIndex
        this.actions = actions
    }

    override fun setSelectedTab(selectedIndex: Int) {
        this.selectedIndex = selectedIndex
    }
}

private data class ShellPalette(
    val background: Color,
    val muted: Color,
    val accent: Color,
    val track: Color,
)

@Composable
private fun shellPalette(): ShellPalette {
    return ShellPalette(
        background = colorResource(R.color.shell_toolbar_background),
        muted = colorResource(R.color.shell_toolbar_muted),
        accent = colorResource(R.color.shell_toolbar_moss),
        track = colorResource(R.color.shell_toolbar_track),
    )
}

@Composable
private fun ReportTabsContent(
    titles: List<String>,
    selectedIndex: Int,
    actions: ReportTabsHost.Actions?,
) {
    val palette = shellPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
        ) {
            titles.forEachIndexed { index, title ->
                val isSelected = index == selectedIndex
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { actions?.onTabSelected(index) },
                        )
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    BasicText(
                        text = title,
                        style = TextStyle(
                            color = if (isSelected) palette.accent else palette.muted,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        ),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(2.dp)
                            .background(
                                if (isSelected) palette.accent else Color.Transparent,
                                RoundedCornerShape(1.dp),
                            ),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.track.copy(alpha = 0.6f)),
        )
    }
}
