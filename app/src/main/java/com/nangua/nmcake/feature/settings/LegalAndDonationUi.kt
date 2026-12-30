package com.nangua.nmcake.feature.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sleepdown.backdrop.Backdrop
import com.nangua.nmcake.AppState
import com.nangua.nmcake.core.legal.SleepDownPrivacyPolicy
import com.nangua.nmcake.ui.designsystem.SleepDownSecondaryPageList
import com.nangua.nmcake.ui.scaffold.detailContentBottomPadding
import com.nangua.nmcake.ui.scaffold.detailContentTopPadding
import com.nangua.nmcake.ui.settings.SettingsGroup
import com.nangua.nmcake.ui.settings.SettingsInfoRow

@Composable
fun PrivacyPolicySettingsScreen(state: AppState, backdrop: Backdrop?) {
    val resources = LocalContext.current.resources
    val sections = androidx.compose.runtime.remember(resources) { SleepDownPrivacyPolicy.sections(resources) }
    SleepDownSecondaryPageList(
        modifier = Modifier.fillMaxSize(),
        contentTopPadding = detailContentTopPadding(),
        contentBottomPadding = detailContentBottomPadding(),
    ) {
        item(key = "privacy-meta") {
            SettingsGroup(backdrop = backdrop, config = state.config, modifier = Modifier.fillMaxWidth()) {
                SettingsInfoRow(
                    SleepDownPrivacyPolicy.title(resources),
                    SleepDownPrivacyPolicy.metaHeader(resources)
                )
            }
        }
        sections.forEachIndexed { index, section ->
            item(key = "privacy-section-$index") {
                SettingsGroup(backdrop = backdrop, config = state.config, modifier = Modifier.fillMaxWidth()) {
                    SettingsInfoRow(section.title, section.body)
                }
            }
        }
    }
}
