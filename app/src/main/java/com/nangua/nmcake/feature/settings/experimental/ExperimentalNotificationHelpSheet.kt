package com.nangua.nmcake.feature.settings.experimental

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nangua.nmcake.R
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetDefaults
import com.itos.coui.theme.LocalCouiMaterialEnabled
import com.sleepdown.backdrop.Backdrop
import com.nangua.nmcake.core.performance.AppMaterialPreferences
import com.nangua.nmcake.ui.designsystem.LocalCenteredDialogSceneBackdrop
import com.nangua.nmcake.ui.designsystem.SleepDownSecondaryPageList
import com.nangua.nmcake.ui.designsystem.centeredDialogSceneProducer
import com.nangua.nmcake.ui.designsystem.rememberCenteredDialogSceneBackdrop
import com.nangua.nmcake.ui.scaffold.settingsPageBackground
import com.nangua.nmcake.ui.settings.LocalCouiLiquidMaterial
import com.nangua.nmcake.ui.settings.LocalSettingsPopupBackdrop
import com.nangua.nmcake.ui.settings.SettingsEditorSheetToolbar
import com.nangua.nmcake.core.ui.theme.appUsesDarkTheme
import com.nangua.nmcake.glass.GlassBackdropDomain
import com.nangua.nmcake.glass.glassBackdropProducer
import com.nangua.nmcake.glass.rememberGlassLayerBackdrop
import com.nangua.nmcake.glass.ui.ProgressiveBackdropBlur
import com.nangua.nmcake.model.ScheduleConfigEntity

@Composable
internal fun ExperimentalNotificationHelpSheet(
    visible: Boolean,
    config: ScheduleConfigEntity,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    content: LazyListScope.(Backdrop) -> Unit,
) {
    val dark = appUsesDarkTheme(config)
    val pageColor = settingsPageBackground(config)
    val windowBackdrop = rememberCouiWindowBackdrop()
    val material = if (Build.VERSION.SDK_INT >= 33 && windowBackdrop != null &&
        LocalCouiMaterialEnabled.current && !LocalCouiLiquidMaterial.current
    ) CouiSheetDefaults.material(dark) else null
    val viewport = if (LocalConfiguration.current.smallestScreenWidthDp >= 600) Modifier.fillMaxWidth()
        else Modifier.fillMaxSize()
    val sheetVisibleState = remember { mutableStateOf(visible) }
    SideEffect { if (sheetVisibleState.value != visible) sheetVisibleState.value = visible }
    BottomSheet(
        visible = sheetVisibleState,
        onDismissRequest = onDismiss,
        dismissDescription = stringResource(R.string.exp_help_dismiss_desc),
        dark = dark,
        showDragHandle = false,
        scrollableContent = false,
        contentDrawsBehindNavigationBar = true,
        colors = CouiSheetDefaults.colors(dark).copy(surface = pageColor),
        material = material,
        backdrop = windowBackdrop,
        themeTint = Color.Transparent,
        isolateContent = false,
    ) {
        val density = LocalDensity.current
        val navigationBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val sheetScene = rememberCenteredDialogSceneBackdrop("experimental-notification-help")
        val scrollBackdrop = if (Build.VERSION.SDK_INT >= 33 &&
            com.itos.coui.theme.LocalCouiMaterialEnabled.current &&
            !AppMaterialPreferences.effectiveSuperPerformance) {
            rememberGlassLayerBackdrop(GlassBackdropDomain.Content, "experimental-notification-help-scroll") {
                drawRect(pageColor)
                drawContent()
            }
        } else null
        val scrollProducer = if (scrollBackdrop != null) Modifier.glassBackdropProducer(scrollBackdrop) else Modifier
        var toolbarHeightPx by remember { mutableIntStateOf(0) }
        val toolbarHeight = if (toolbarHeightPx > 0) {
            with(density) { toolbarHeightPx.toDp() }
        } else {
            CouiSheetDefaults.toolbarTopSpacing + CouiSheetDefaults.toolbarHeight
        }

        Box(viewport.centeredDialogSceneProducer(sheetScene)) {
            CompositionLocalProvider(
                LocalCenteredDialogSceneBackdrop provides sheetScene,
                LocalSettingsPopupBackdrop provides sheetScene,
            ) {
                SleepDownSecondaryPageList(
                    modifier = viewport.then(scrollProducer),
                    contentTopPadding = toolbarHeight + 4.dp,
                    contentBottomPadding = 16.dp + navigationBarPadding,
                ) { content(sheetScene) }
            }
            ProgressiveBackdropBlur(
                backdrop = scrollBackdrop,
                modifier = Modifier.align(Alignment.TopCenter),
                tintColor = pageColor,
                height = toolbarHeight + 11.dp,
                fallbackTintStops = listOf(
                    0f to pageColor.copy(alpha = .42f),
                    .68f to pageColor.copy(alpha = .18f),
                    1f to Color.Transparent,
                ),
            )
            Box(Modifier.fillMaxWidth().onSizeChanged { toolbarHeightPx = it.height }) {
                SettingsEditorSheetToolbar(
                    title = stringResource(R.string.exp_help_title),
                    dark = dark,
                    backdrop = scrollBackdrop ?: sheetScene,
                    enabled = visible,
                    onCancel = onDismiss,
                    actionLabel = stringResource(R.string.settings_detail_refresh),
                    onAction = onRefresh,
                    actionEnabled = !refreshing,
                    cancelLabel = stringResource(R.string.exp_close),
                )
            }
        }
    }
}
