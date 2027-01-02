package com.nangua.nmcake.feature.settings.about

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.sleepdown.backdrop.Backdrop
import com.nangua.nmcake.AppState
import com.nangua.nmcake.ui.settings.SettingsDivider
import com.nangua.nmcake.ui.settings.SettingsGroup
import com.nangua.nmcake.ui.settings.SettingsGroupPosition
import com.nangua.nmcake.ui.designsystem.SleepDownSecondaryPageList
import com.nangua.nmcake.ui.scaffold.detailContentTopPadding
import com.nangua.nmcake.ui.scaffold.detailContentBottomPadding

/** 历史日志使用独立全屏页面，保留每个版本的完整内容。 */
@Composable
fun ChangelogSettingsScreen(
    state: AppState,
    backdrop: Backdrop?,
) {
    val bundledNotes = BundledHistoryVersions.map { rememberBundledReleaseNotes(it) }
    val history = remember(bundledNotes) {
        BundledHistoryVersions.zip(bundledNotes) { version, sections ->
            ReleaseHistoryEntry(version, sections.flatMap { it.entries }.joinToString("\n"))
        }
    }
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        SleepDownSecondaryPageList(contentTopPadding = detailContentTopPadding(),
            contentBottomPadding = detailContentBottomPadding(),
            modifier = (if (wide) Modifier.widthIn(max = 708.dp) else Modifier).fillMaxSize()) {
            itemsIndexed(history, key = { _, release -> release.version }) { index, release ->
                val position = when (index) {
                    0 -> SettingsGroupPosition.First
                    history.lastIndex -> SettingsGroupPosition.Last
                    else -> SettingsGroupPosition.Middle
                }
                SettingsGroup(backdrop, state.config, topSpacing = 0.dp.takeIf { index > 0 }, position = position) {
                    CollapsibleChangelogRow(release.version, release.body)
                    if (index < history.lastIndex) SettingsDivider()
                }
            }
        }
    }
}

/** 历史日志只展示 NMcake课程表 自己的版本，不合并原项目 SleepDown 的更新历史。 */
private val NmcakeReleaseHistory = listOf("1.0.7", "1.0.6", "1.0.5", "1.0.4", "1.0.3", "1.0.2", "1.0.1", "1.0.0")
internal val BundledHistoryVersions = (listOf(CurrentReleaseVersion) + NmcakeReleaseHistory).distinct()
private data class ReleaseHistoryEntry(val version: String, val body: String)
