package com.nangua.nmcake.feature.onboarding

import com.nangua.nmcake.R
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.Group as CouiGroup
import com.nangua.nmcake.data.preferences.DayAgentPreferences
import com.nangua.nmcake.feature.ai.model.AiImportSettings
import com.nangua.nmcake.feature.ai.model.AiProviderPresets
import com.nangua.nmcake.feature.ai.provider.AiImportSettingsStore

/**
 * Step 6: Dedicated AI Assistant switch and usage-habit preferences
 * (Today AI card and long-term memory).
 */
@Composable
internal fun OnboardingAiSetupPage(
    title: String,
    reducedMotion: Boolean,
    onHeaderCollapseChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
    preparing: Boolean = false,
) {
    val strings = LocalContext.current.resources
    val context = LocalContext.current
    val pageColors = onboardingCouiPageColors()

    var aiEnabled by remember(context, preparing) {
        val configured = !preparing && AiImportSettingsStore.load(context).profile.id != AiProviderPresets.none.id
        mutableStateOf(configured)
    }
    var memoryEnabled by remember(context) { mutableStateOf(DayAgentPreferences.isMemoryEnabled(context)) }

    OnboardingScrollableStepPage(
        step = OnboardingStep.AiSetup,
        title = title,
        reducedMotion = reducedMotion,
        onHeaderCollapseChanged = onHeaderCollapseChanged,
        modifier = modifier,
    ) {
        CouiGroup(
            title = strings.getString(R.string.guide_ai_service),
            footer = strings.getString(R.string.guide_ai_service_info),
            colors = pageColors,
            shape = OnboardingTokens.CardShape,
            topSpacing = 4.dp,
        ) {
            OnboardingCouiSwitchItem(
                icon = {
                    Icon(
                        imageVector = CouiIcons.Filled.AI,
                        contentDescription = null,
                        tint = OnboardingTokens.AccentBlue,
                        modifier = Modifier.size(22.dp),
                    )
                },
                title = strings.getString(R.string.guide_ai_enable),
                summary = if (aiEnabled) {
                    strings.getString(R.string.guide_ai_enabled)
                } else {
                    strings.getString(R.string.guide_ai_disabled)
                },
                checked = aiEnabled,
                onCheckedChange = { enabled ->
                    aiEnabled = enabled
                    if (enabled) {
                        if (AiImportSettingsStore.hasUserConfiguredApiKey(context)) {
                            AiImportSettingsStore.activateAvailableSettings(context)
                        }
                    } else {
                        AiImportSettingsStore.save(context, AiImportSettings(AiProviderPresets.none, ""))
                    }
                },
            )
        }

        CouiGroup(
            title = strings.getString(R.string.guide_ai_preferences),
            footer = strings.getString(R.string.guide_ai_preferences_info),
            colors = pageColors,
            shape = OnboardingTokens.CardShape,
        ) {
            OnboardingCouiSwitchItem(
                title = strings.getString(R.string.guide_ai_memory),
                summary = strings.getString(R.string.guide_ai_memory_info),
                checked = memoryEnabled,
                enabled = aiEnabled,
                onCheckedChange = { enabled ->
                    memoryEnabled = enabled
                    DayAgentPreferences.setMemoryEnabled(context, enabled)
                },
            )
        }
    }
}
