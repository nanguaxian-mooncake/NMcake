package com.nangua.nmcake.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.nangua.nmcake.model.AppThemeSlice
import com.nangua.nmcake.model.ScheduleConfigEntity
import com.nangua.nmcake.model.toThemeSlice

@Composable
fun appUsesDarkTheme(theme: AppThemeSlice): Boolean {
    val systemDark = isSystemInDarkTheme()
    return if (theme.followSystemDarkMode) systemDark else theme.darkMode
}

@Composable
fun appUsesDarkTheme(config: ScheduleConfigEntity): Boolean =
    appUsesDarkTheme(config.toThemeSlice())
