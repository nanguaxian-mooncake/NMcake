package com.nangua.nmcake.feature.course.card

import com.nangua.nmcake.core.wallpaper.hasAnyWallpaper
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color as ComposeColor
import com.nangua.nmcake.ScheduleConfigEntity
import com.nangua.nmcake.glass.ui.LocalAdaptiveGlass

@Composable
fun homeForegroundColor(config: ScheduleConfigEntity): ComposeColor {
    if (!config.hasAnyWallpaper()) return MaterialTheme.colorScheme.onBackground
    return LocalAdaptiveGlass.current.contentColor
}
