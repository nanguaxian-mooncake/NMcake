package com.nangua.nmcake.ui.chrome

import com.nangua.nmcake.core.ui.chrome.homeChromeGlassSurfaceAlpha
import com.sleepdown.backdrop.effects.blur
import com.nangua.nmcake.DefaultHomeChromeBlurScale
import com.nangua.nmcake.glass.ui.GlassTokens
import com.nangua.nmcake.normalizedHomeChromeBlurScale

internal fun homeHeaderGlassTokens(lightGlass: Boolean, blurScale: Float = DefaultHomeChromeBlurScale): GlassTokens {
    val base = GlassTokens.pill(intensity = 0.95f).copy(
        surfaceAlpha = homeChromeGlassSurfaceAlpha(lightGlass)
    )
    return base.copy(blur = base.blur * normalizedHomeChromeBlurScale(blurScale))
}
