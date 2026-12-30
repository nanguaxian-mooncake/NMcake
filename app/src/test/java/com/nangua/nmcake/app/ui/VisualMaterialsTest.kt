package com.nangua.nmcake.app.ui

import android.app.Application
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createComposeRule
import com.nangua.nmcake.core.ui.designsystem.LocalGlowMaterialSurfaceRenderer
import com.nangua.nmcake.core.ui.designsystem.LocalNativeCourseCardMode
import com.nangua.nmcake.core.ui.material.LocalVisualEffects
import com.nangua.nmcake.core.ui.material.VisualEffectsState
import com.nangua.nmcake.data.preferences.VisualEffectsPreferences
import com.nangua.nmcake.model.VisualEffectMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class VisualMaterialsTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var visual: VisualEffectsState
    private lateinit var page: Any
    private var glowCard = false
    private var glowDialog = false

    private fun openWithSavedGlow() {
        ShadowBuild.setManufacturer("Google")
        VisualEffectsPreferences.get(RuntimeEnvironment.getApplication()).select(VisualEffectMode.Glow)
        compose.setContent {
            ProvideVisualEffects {
                visual = LocalVisualEffects.current
                glowCard = LocalNativeCourseCardMode.current != null
                glowDialog = LocalGlowMaterialSurfaceRenderer.current != null
                page = remember { Any() }
            }
        }
    }

    @Test
    fun android14UsesGlowAcrossBrandsAndKeepsPageMountedDuringSwitch() {
        openWithSavedGlow()
        val initial = compose.runOnIdle {
            assertEquals(VisualEffectMode.Glow, visual.effectiveMode)
            assertTrue(visual.usesGlowMaterials && glowCard && glowDialog)
            visual.selectMode(VisualEffectMode.LiquidGlass)
            page
        }
        compose.runOnIdle {
            assertEquals(VisualEffectMode.LiquidGlass, visual.effectiveMode)
            assertFalse(visual.usesGlowMaterials || glowCard)
            assertTrue(glowDialog)
            assertSame(initial, page)
            visual.selectMode(VisualEffectMode.Glow)
        }
        compose.runOnIdle {
            assertTrue(visual.usesGlowMaterials && glowCard)
            assertSame(initial, page)
        }
    }

    @Test
    @Config(sdk = [33])
    fun android13KeepsSavedGlowButUsesLiquidGlass() {
        openWithSavedGlow()
        compose.runOnIdle {
            assertEquals(VisualEffectMode.Glow, visual.selectedMode)
            assertEquals(VisualEffectMode.LiquidGlass, visual.effectiveMode)
            assertFalse(visual.usesGlowMaterials || glowCard || glowDialog)
        }
    }
}
