package com.nangua.nmcake.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.res.stringResource
import com.nangua.nmcake.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sleepdown.backdrop.Backdrop
import com.nangua.nmcake.ScheduleConfigEntity
import com.nangua.nmcake.feature.ai.model.AiProviderProfile
import com.nangua.nmcake.ui.designsystem.DialogCapsuleField
import com.nangua.nmcake.ui.settings.SleepDownLiquidDropdownPreference
import kotlin.math.max

@Composable
internal fun AiCompatibleModelsEditor(
    config: ScheduleConfigEntity,
    value: String,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        com.itos.coui.text.Text(text = stringResource(R.string.settings_detail_compat_models), kind = com.itos.coui.text.CouiTextKind.ItemTitle)
        com.itos.coui.text.Text(
            text = stringResource(R.string.settings_detail_compat_models_summary),
            kind = com.itos.coui.text.CouiTextKind.ItemSummary,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        DialogCapsuleField(
            value = value,
            onValueChange = onValueChange,
            placeholder = stringResource(R.string.settings_detail_model_id),
            config = config,
            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
            minLines = 4,
        )
    }
}

@Composable
internal fun AiProviderPickerRow(
    presets: List<AiProviderProfile>,
    selectedProviderId: String,
    backdrop: Backdrop?,
    config: ScheduleConfigEntity,
    onSelected: (String) -> Unit,
    onAddCustomProvider: () -> Unit
) {
    val selectedIndex = presets.indexOfFirst { it.id == selectedProviderId }.coerceAtLeast(0)
    SleepDownLiquidDropdownPreference(
        items = presets.map { it.displayName } + stringResource(R.string.settings_detail_add_custom_provider),
        selectedIndex = selectedIndex,
        title = stringResource(R.string.settings_detail_provider),
        summary = stringResource(R.string.settings_detail_provider_summary),
        backdrop = backdrop,
        config = config,
        modifier = Modifier.fillMaxWidth(),
        onSelectedIndexChange = { index ->
            if (index == presets.size) {
                onAddCustomProvider()
            } else {
                presets.getOrNull(index)?.let { onSelected(it.id) }
            }
        }
    )
}
