package com.nangua.nmcake.feature.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sleepdown.backdrop.Backdrop
import com.nangua.nmcake.R
import com.nangua.nmcake.core.performance.GlowMaterialPreferences
import com.nangua.nmcake.core.ui.theme.appUsesDarkTheme
import com.nangua.nmcake.model.AppThemeSlice
import com.nangua.nmcake.model.toSettingsVisualConfig
import com.nangua.nmcake.ui.designsystem.SleepDownSecondaryPageList
import com.nangua.nmcake.ui.scaffold.detailContentBottomPadding
import com.nangua.nmcake.ui.scaffold.detailContentTopPadding
import com.nangua.nmcake.ui.scaffold.settingsVisualConfig
import androidx.compose.ui.draw.clip
import com.itos.coui.shape.CouiShape
import com.nangua.nmcake.ui.settings.SettingsDivider
import com.nangua.nmcake.ui.settings.SettingsGroup
import com.nangua.nmcake.ui.settings.SettingsToggleRow

/** 凝光视效设置页，独立控制视觉模糊与流光轮廓。 */
@Composable
fun GlowMaterialsSettingsScreen(
    theme: AppThemeSlice,
    backdrop: Backdrop?,
) {
    val context = LocalContext.current
    val topPadding = detailContentTopPadding()
    val visualConfig = settingsVisualConfig(theme.toSettingsVisualConfig())
    val darkTheme = appUsesDarkTheme(theme)
    val visualBlur = GlowMaterialPreferences.visualBlurEnabled
    val contourGlow = GlowMaterialPreferences.contourGlowEnabled

    SleepDownSecondaryPageList(
        contentTopPadding = topPadding,
        contentBottomPadding = detailContentBottomPadding(),
        sectionSpacing = 12.dp,
    ) {
        item(key = "glow-visual-and-contour") {
            SettingsGroup(
                backdrop = backdrop,
                config = visualConfig,
                modifier = Modifier.fillMaxWidth()
            ) {
                SettingsToggleRow(
                    title = context.getString(R.string.settings_detail_visual_blur),
                    subtitle = context.getString(R.string.settings_detail_visual_blur_summary),
                    checked = visualBlur,
                    backdrop = backdrop,
                    onCheckedChange = {
                        GlowMaterialPreferences.setVisualBlurEnabled(context, it)
                    }
                )
                SettingsDivider()
                SettingsToggleRow(
                    title = context.getString(R.string.settings_detail_contour_glow),
                    subtitle = context.getString(R.string.settings_detail_contour_glow_summary),
                    checked = contourGlow,
                    backdrop = backdrop,
                    onCheckedChange = {
                        GlowMaterialPreferences.setContourGlowEnabled(context, it)
                    }
                )
                GlowMaterialsPreviewCard(
                    darkTheme = darkTheme,
                    contourGlow = contourGlow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun GlowMaterialsPreviewCard(
    darkTheme: Boolean,
    contourGlow: Boolean,
    modifier: Modifier = Modifier,
) = GlowPreviewLayout(darkTheme, contourGlow, modifier)

/** Layered preview: the theme base image stays mounted and only the contour stroke overlay fades. */
@Composable
internal fun GlowPreviewLayout(
    darkTheme: Boolean,
    contourGlow: Boolean,
    modifier: Modifier = Modifier,
) {
    val baseRes = if (darkTheme) R.drawable.glow_material_preview_dark else R.drawable.glow_material_preview_light
    val overlayRes = if (darkTheme) R.drawable.glow_material_stroke_overlay_dark
    else R.drawable.glow_material_stroke_overlay_light
    val overlayAlpha by animateFloatAsState(
        targetValue = if (contourGlow) 1f else 0f,
        animationSpec = tween(180),
        label = "glow-preview-stroke-overlay",
    )
    val previewDescription = stringResource(R.string.settings_detail_material_preview)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(174.dp)
            .clip(CouiShape(20.dp))
            .semantics { contentDescription = previewDescription },
    ) {
        Image(
            painter = painterResource(baseRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Image(
            painter = painterResource(overlayRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = overlayAlpha }
        )
    }
}
