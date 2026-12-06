package com.kelsuita.starswish.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor

internal val LocalMoreMenu = staticCompositionLocalOf<MoreMenuState> {
    error("MoreMenu requires a MoreMenuHost")
}

internal class MoreMenuState {
    var anchor by mutableStateOf<GlassPopupAnchor?>(null)
        private set
    var show by mutableStateOf(false)
        private set
    var entries: () -> List<DropdownEntry> = { emptyList() }
        private set
    var iconSize = 24.dp
        private set

    fun open(anchor: GlassPopupAnchor, iconSize: Dp, entries: () -> List<DropdownEntry>) {
        this.entries = entries
        this.iconSize = iconSize
        this.anchor = anchor
        show = true
    }

    fun dismiss() {
        show = false
    }

    fun remove(anchor: GlassPopupAnchor) {
        if (this.anchor !== anchor) return
        show = false
        this.anchor = null
        entries = { emptyList() }
    }
}

@Composable
internal fun BoxScope.MoreMenuHost(state: MoreMenuState, backdrop: Backdrop?) {
    val anchor = state.anchor ?: return
    // Keep the popup composed during its exit animation and outside the scrolling lists.
    Box(Modifier.matchParentSize()) {
        key(anchor) {
            GlassIconDropdownMenu(
                show = state.show,
                onDismissRequest = state::dismiss,
                anchor = anchor,
                anchorContent = { Icon(iconMore, contentDescription = null, modifier = Modifier.size(state.iconSize)) },
                entries = state.entries(),
                backdrop = backdrop,
                collapseOnSelection = true,
            )
        }
    }
}

@Composable
internal fun MoreMenu(
    description: String,
    entries: List<DropdownEntry>,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    glassButton: Boolean = false,
    floating: Boolean = glassButton,
) {
    val menu = LocalMoreMenu.current
    val anchor = rememberGlassPopupAnchor()
    val currentEntries = rememberUpdatedState(entries)
    DisposableEffect(menu, anchor) {
        onDispose { menu.remove(anchor) }
    }
    val buttonModifier = modifier.glassPopupAnchor(anchor, cornerRadius = AppCardRadius, floating = floating)
    val onClick = { menu.open(anchor, iconSize) { currentEntries.value } }
    val icon: @Composable () -> Unit = {
        Icon(iconMore, contentDescription = description, modifier = Modifier.size(iconSize).glassPopupAnchorContent(anchor))
    }
    if (glassButton) {
        GlassIconButton(onClick = onClick, modifier = buttonModifier, size = 40.dp, content = icon)
    } else {
        IconButton(onClick = onClick, modifier = buttonModifier, content = icon)
    }
}
