package com.nangua.nmcake.feature.settings.about

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.sleepdown.backdrop.Backdrop
import com.nangua.nmcake.R
import com.nangua.nmcake.feature.update.GiteeAppUpdater
import com.nangua.nmcake.model.AutoUpdateSettingsSlice
import com.nangua.nmcake.ui.designsystem.SleepDownSecondaryPageList
import com.nangua.nmcake.ui.scaffold.detailContentBottomPadding
import com.nangua.nmcake.ui.scaffold.detailContentTopPadding
import com.nangua.nmcake.ui.settings.SettingsDivider
import com.nangua.nmcake.ui.settings.SettingsGroup
import com.nangua.nmcake.ui.settings.SettingsToggleRow

@Composable
internal fun AutoUpdateSettingsScreen(
    slice: AutoUpdateSettingsSlice,
    backdrop: Backdrop?,
    onUpdateAutoCheck: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var automaticCheck by remember(slice.autoCheckUpdates) { mutableStateOf(slice.autoCheckUpdates) }
    var includeBeta by remember(context) { mutableStateOf(GiteeAppUpdater.includesBeta(context)) }
    SleepDownSecondaryPageList(
        contentTopPadding = detailContentTopPadding(),
        contentBottomPadding = detailContentBottomPadding(),
    ) {
        item(key = "app-update-preferences") {
            SettingsGroup(backdrop, slice.toVisualConfig()) {
                SettingsToggleRow(
                    title = stringResource(R.string.update_auto_check_title),
                    subtitle = stringResource(R.string.update_auto_check_summary),
                    checked = automaticCheck,
                    backdrop = backdrop,
                    onCheckedChange = {
                        automaticCheck = it
                        onUpdateAutoCheck(it)
                    },
                )
                SettingsDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.update_beta_title),
                    subtitle = stringResource(
                        if (includeBeta) R.string.update_beta_summary_on
                        else R.string.update_beta_summary_off
                    ),
                    checked = includeBeta,
                    backdrop = backdrop,
                    onCheckedChange = {
                        includeBeta = it
                        GiteeAppUpdater.setIncludesBeta(context, it)
                    },
                )
            }
        }
    }
}
