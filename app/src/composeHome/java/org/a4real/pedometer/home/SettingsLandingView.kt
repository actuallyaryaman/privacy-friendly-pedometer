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
import android.os.Bundle
import android.util.AttributeSet
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.SettingsLandingHost

class SettingsLandingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), SettingsLandingHost {

    private var model by mutableStateOf<SettingsLandingHost.Model?>(null)
    private var actions by mutableStateOf<SettingsLandingHost.Actions?>(null)
    private var stateOwner: LandingStateOwner? = null

    @Composable
    override fun Content() {
        model?.let { current ->
            SettingsLandingContent(model = current, actions = actions)
        }
    }

    override fun hostCreate(savedInstanceState: Bundle?) {
        if (stateOwner != null) {
            return
        }
        val owner = LandingStateOwner(savedInstanceState)
        setViewTreeLifecycleOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        stateOwner = owner
    }

    override fun hostStart() {
        stateOwner?.start()
    }

    override fun hostResume() {
        stateOwner?.resume()
    }

    override fun hostPause() {
        stateOwner?.pause()
    }

    override fun hostStop() {
        stateOwner?.stop()
    }

    override fun hostSaveInstanceState(outState: Bundle) {
        stateOwner?.save(outState)
    }

    override fun hostDestroy() {
        stateOwner?.destroy()
        stateOwner = null
    }

    override fun bindSettingsLanding(
        model: SettingsLandingHost.Model,
        actions: SettingsLandingHost.Actions,
    ) {
        this.model = model
        this.actions = actions
    }
}

private class LandingStateOwner(savedInstanceState: Bundle?) : LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    init {
        savedStateController.performAttach()
        savedStateController.performRestore(savedInstanceState)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    fun save(outState: Bundle) {
        savedStateController.performSave(outState)
    }

    fun start() {
        if (lifecycleRegistry.currentState == Lifecycle.State.CREATED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }
    }

    fun resume() {
        if (lifecycleRegistry.currentState == Lifecycle.State.STARTED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
    }

    fun pause() {
        if (lifecycleRegistry.currentState == Lifecycle.State.RESUMED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
    }

    fun stop() {
        if (lifecycleRegistry.currentState == Lifecycle.State.STARTED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    fun destroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}

@Composable
private fun SettingsLandingContent(
    model: SettingsLandingHost.Model,
    actions: SettingsLandingHost.Actions?,
) {
    val palette = homePalette()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        model.items.forEachIndexed { index, item ->
            SettingsEntry(
                item = item,
                palette = palette,
                onClick = { actions?.onHeaderSelected(index) },
            )
        }
    }
}

@Composable
private fun SettingsEntry(
    item: SettingsLandingHost.Item,
    palette: HomePalette,
    onClick: () -> Unit,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.iconRes != 0) {
            Image(
                painter = painterResource(item.iconRes),
                contentDescription = null,
                colorFilter = ColorFilter.tint(palette.accent),
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = item.title,
                style = TextStyle(
                    color = palette.ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            item.summary?.let { summary ->
                BasicText(
                    text = summary,
                    style = TextStyle(
                        color = palette.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                )
            }
        }
        Image(
            painter = painterResource(R.drawable.ic_chevron_right_black_24dp),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.muted),
            modifier = Modifier
                .size(20.dp)
                .scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f),
        )
    }
}
