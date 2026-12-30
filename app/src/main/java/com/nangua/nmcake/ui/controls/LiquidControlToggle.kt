package com.nangua.nmcake.ui.controls

import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import com.nangua.nmcake.ui.settings.LocalCouiSettingsEnabled
import androidx.compose.material3.MaterialTheme
import com.sleepdown.backdrop.Backdrop
import com.nangua.nmcake.glass.components.LiquidToggle
import com.nangua.nmcake.core.ui.designsystem.LocalNativeSwitchRenderer
import com.nangua.nmcake.core.ui.designsystem.NativeSwitchRequest

@Composable
fun LiquidControlToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    backdrop: Backdrop?,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    if (com.nangua.nmcake.core.ui.designsystem.LocalNativeSwitchRenderer.current?.invoke(
            com.nangua.nmcake.core.ui.designsystem.NativeSwitchRequest(
                checked, onCheckedChange, modifier, enabled, compact
            )) == true) return
    val alpha = if (enabled) 1f else 0.40f
    if (backdrop != null) {
        LiquidToggle(
            selected = { checked },
            onSelect = { if (enabled) onCheckedChange(it) },
            backdrop = backdrop,
            compact = compact,
            enabled = enabled,
            accentTint = com.nangua.nmcake.core.ui.material.personalizedAccentColorOrNull(),
            lightStyle = (MaterialTheme.colorScheme.background.luminance() >= .5f).takeIf { LocalCouiSettingsEnabled.current },
            modifier = modifier.graphicsLayer { this.alpha = alpha }
        )
    } else {
        Switch(
            checked = checked,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
            modifier = modifier.graphicsLayer {
                this.alpha = alpha
                scaleX = if (compact) 0.8f else 1f
                scaleY = if (compact) 0.8f else 1f
            }
        )
    }
}
