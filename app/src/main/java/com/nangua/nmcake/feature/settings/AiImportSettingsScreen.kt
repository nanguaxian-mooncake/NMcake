package com.nangua.nmcake.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sleepdown.backdrop.Backdrop
import com.nangua.nmcake.AppState
import com.nangua.nmcake.R
import com.nangua.nmcake.ScheduleConfigEntity
import com.nangua.nmcake.core.remoteconfig.SleepDownRemoteConfig
import com.nangua.nmcake.core.ui.settings.SettingsFloatingActionArea
import com.nangua.nmcake.core.ui.theme.appUsesDarkTheme
import com.nangua.nmcake.feature.ai.chatgpt.ChatGptAuthManager
import com.nangua.nmcake.feature.ai.model.AiProviderProfile
import com.nangua.nmcake.feature.ai.model.AiReasoningEffort
import com.nangua.nmcake.feature.ai.model.StructuredOutputMode
import com.nangua.nmcake.feature.ai.provider.AiImportSettingsStore
import com.nangua.nmcake.feature.ai.provider.AiProviderModelCatalog
import com.nangua.nmcake.glass.GlassBackdropDomain
import com.nangua.nmcake.glass.glassBackdropProducer
import com.nangua.nmcake.glass.rememberGlassLayerBackdrop
import com.nangua.nmcake.ui.designsystem.LiquidAlertAction
import com.nangua.nmcake.ui.designsystem.LiquidAlertActionStyle
import com.nangua.nmcake.ui.designsystem.LiquidAlertDialog
import com.nangua.nmcake.ui.designsystem.SleepDownSecondaryPageList
import com.nangua.nmcake.ui.scaffold.detailContentBottomPadding
import com.nangua.nmcake.ui.scaffold.detailContentTopPadding
import com.nangua.nmcake.ui.scaffold.settingsPageBackground
import com.nangua.nmcake.ui.settings.GlassPreferenceSection
import com.nangua.nmcake.ui.settings.SettingsActionButton
import com.nangua.nmcake.ui.settings.SettingsActionRow
import com.nangua.nmcake.ui.settings.SettingsDivider
import com.nangua.nmcake.ui.settings.SettingsGroup
import com.nangua.nmcake.ui.settings.SettingsInfoRow
import com.nangua.nmcake.ui.settings.SettingsTextFieldRow
import com.nangua.nmcake.ui.settings.SettingsToggleRow
import com.nangua.nmcake.ui.settings.SleepDownLiquidDropdownPreference
import com.nangua.nmcake.ui.settings.settingsPreferencePadding

@Composable
fun AiImportSettingsScreen(
    state: AppState,
    backdrop: Backdrop?,
    exitCommitRequest: Int = 0,
    onExitCommitFinished: (Boolean) -> Unit = {}
) {
    AiImportSettingsSection(
        state = state,
        backdrop = backdrop,
        exitCommitRequest = exitCommitRequest,
        onExitCommitFinished = onExitCommitFinished
    )
}

@Composable
internal fun AiImportSettingsSection(
    state: AppState,
    backdrop: Backdrop?,
    exitCommitRequest: Int = 0,
    onExitCommitFinished: (Boolean) -> Unit = {},
    controller: AiImportSettingsController = rememberAiImportSettingsController(
        LocalContext.current,
        rememberCoroutineScope()
    )
) {
    val context = LocalContext.current
    val strings = context.resources
    val scope = rememberCoroutineScope()
    val chatGptAuth by ChatGptAuthManager.state.collectAsStateWithLifecycle()

    val draft = controller.draft
    val savedPresets = remember(controller.providerListRevision) {
        controller.savedSelectablePresets()
    }
    val pickerPresets = remember(
        savedPresets,
        draft.selectedProviderId,
        draft.customProviderName,
        draft.saved.profile
    ) {
        controller.selectablePresetsWithPreview(savedPresets)
    }
    val officialModelCatalog = remember(draft.selectedProviderId, draft.baseUrl, draft.modelCatalogRevision) {
        controller.cachedOfficialCatalog()
    }
    val selection = remember(
        controller.selectedPreset, draft.model, draft.availableModelsText,
        draft.supportsVision, officialModelCatalog
    ) {
        controller.modelSelection(officialModelCatalog)
    }
    val effectiveReasoningEffort = controller.effectiveReasoningEffort(selection)
    val profile = controller.buildCurrentProfile(officialModelCatalog, selection)

    LaunchedEffect(Unit) {
        SleepDownRemoteConfig.refresh(scope, force = true)
    }
    val latestPersistForExit by rememberUpdatedState<() -> Unit>(controller::persistForExit)
    DisposableEffect(Unit) {
        // Saving during disposal leaves Android's Activity back dispatcher free to
        // drive the predictive-back gesture instead of waiting for a save callback.
        onDispose { latestPersistForExit() }
    }
    LaunchedEffect(exitCommitRequest) {
        if (exitCommitRequest > 0) {
            controller.persistForExit()
            onExitCommitFinished(true)
        }
    }

    val topPadding = detailContentTopPadding()
    val pageColor = settingsPageBackground(state.config)
    val showChatGptSignOut = controller.isChatGptProvider &&
        chatGptAuth.account?.isSignedIn == true &&
        !chatGptAuth.isSigningIn
    val contentBackdrop = rememberGlassLayerBackdrop(GlassBackdropDomain.Content, "ai-settings-body") {
        drawRect(pageColor)
        drawContent()
    }

    Box(Modifier.fillMaxSize()) {
        SleepDownSecondaryPageList(
            contentTopPadding = topPadding,
            contentBottomPadding = detailContentBottomPadding() + (if (showChatGptSignOut) 60.dp else 0.dp),
            modifier = Modifier.fillMaxSize().glassBackdropProducer(contentBackdrop)
        ) {
            item(key = "ai-provider") {
                GlassPreferenceSection(strings.getString(R.string.settings_detail_provider)) {
                    SettingsGroup(backdrop = backdrop, config = state.config, modifier = Modifier.fillMaxWidth()) {
                        AiProviderPickerRow(
                            presets = pickerPresets,
                            selectedProviderId = draft.selectedProviderId,
                            backdrop = backdrop,
                            config = state.config,
                            onSelected = controller::selectProvider,
                            onAddCustomProvider = controller::addCustomProvider
                        )
                        if (controller.aiDisabled) {
                            SettingsDivider()
                            SettingsInfoRow(
                                strings.getString(R.string.settings_detail_ai_disabled),
                                strings.getString(R.string.settings_detail_ai_disabled_summary)
                            )
                        }
                    }
                }
            }
            if (!controller.aiDisabled) {
                when {
                    controller.isChatGptProvider -> item(key = "chatgpt-account") {
                        ChatGptSettingsPanel(
                            config = state.config,
                            backdrop = backdrop,
                            selectedModel = draft.model,
                            reasoningEffort = effectiveReasoningEffort,
                            signingOut = controller.chatGptSigningOut,
                            onReasoningChanged = { controller.onChatGptReasoningChanged(profile, it) },
                            onBeforeLogin = { controller.onChatGptBeforeLogin(profile) },
                            onModelsChanged = { models, selected ->
                                controller.onChatGptModelsChanged(profile, models, selected)
                            }
                        )
                    }
                    else -> aiConfigurableProviderItems(
                        config = state.config,
                        backdrop = backdrop,
                        controller = controller,
                        selection = selection,
                        effectiveReasoningEffort = effectiveReasoningEffort
                    )
                }
                if (!controller.isChatGptProvider) {
                    aiTestingAndManagementItem(
                        config = state.config,
                        backdrop = backdrop,
                        controller = controller,
                        profile = profile
                    )
                }
            }
            val currentMessage = controller.message
            if (currentMessage != null) {
                item(key = "ai-message") {
                    Text(
                        currentMessage,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (currentMessage.contains("请先") || currentMessage.contains("first", ignoreCase = true)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        if (showChatGptSignOut) {
            SettingsFloatingActionArea(pageColor, appUsesDarkTheme(state.config)) { modifier ->
                SettingsActionButton(
                    label = if (controller.chatGptSigningOut) strings.getString(R.string.settings_detail_signing_out) else strings.getString(R.string.settings_detail_sign_out),
                    backdrop = contentBackdrop,
                    enabled = !controller.chatGptSigningOut,
                    modifier = modifier,
                    destructive = true,
                    glowing = true,
                    onClick = controller::signOutChatGpt
                )
            }
        }
    }
    AiSettingsDialogs(controller = controller, config = state.config)
}

private fun LazyListScope.aiConfigurableProviderItems(
    config: ScheduleConfigEntity,
    backdrop: Backdrop?,
    controller: AiImportSettingsController,
    selection: AiSettingsModelSelection,
    effectiveReasoningEffort: AiReasoningEffort
) {
    val draft = controller.draft
    val modelProfile = selection.profile
    val modelOptions = selection.options
    val modelEditable = !controller.isChatGptProvider &&
        (modelOptions.isEmpty() || draft.modelUsesCustomInput)
    val modelSupportsResponses = selection.supportsResponses
    val reasoningOptions = selection.reasoningOptions

    item(key = "ai-connection") {
        val context = LocalContext.current
        val strings = context.resources
        val storeVersion by AiImportSettingsStore.changes.collectAsStateWithLifecycle()
        val unreadable = remember(context, draft.saved, storeVersion) {
            draft.saved.apiKey.isBlank() && AiImportSettingsStore.hasUnreadableApiKey(context, draft.saved.profile.id)
        }
        GlassPreferenceSection(strings.getString(R.string.settings_detail_connection_model)) {
            SettingsGroup(backdrop = backdrop, config = config, modifier = Modifier.fillMaxWidth()) {
                if (controller.isCustomProvider) {
                    SettingsTextFieldRow(
                        title = strings.getString(R.string.settings_detail_interface_name),
                        value = draft.customProviderName,
                        onValueChange = { draft.customProviderName = it },
                        placeholder = strings.getString(R.string.settings_detail_custom_interface)
                    )
                    SettingsDivider()
                    AiCompatibleModelsEditor(
                        config = config,
                        value = draft.availableModelsText,
                        onValueChange = controller::onCustomModelsTextChanged
                    )
                    SettingsDivider()
                }
                SettingsTextFieldRow(strings.getString(R.string.settings_detail_endpoint), draft.baseUrl, { draft.baseUrl = it }, KeyboardType.Uri)
                SettingsDivider()
                SettingsTextFieldRow(
                    strings.getString(R.string.settings_detail_model),
                    draft.model,
                    { controller.onModelTextChanged(it, modelEditable) },
                    enabled = modelEditable
                )
                SettingsDivider()
                if (modelOptions.isNotEmpty()) {
                    SleepDownLiquidDropdownPreference(
                        items = modelOptions.map { it.label } + strings.getString(R.string.settings_detail_custom),
                        selectedIndex = selection.index,
                        title = strings.getString(R.string.settings_detail_common_models),
                        backdrop = backdrop,
                        config = config,
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = settingsPreferencePadding(),
                        maxHeight = 318.dp,
                        onExpandedChange = { if (it) controller.refreshOfficialModels(modelProfile) },
                        onSelectedIndexChange = { controller.onModelOptionSelected(it, modelOptions) }
                    )
                    SettingsDivider()
                }
                if (AiProviderModelCatalog.endpoint(modelProfile.copy(baseUrl = controller.normalizedBaseUrl)) != null) {
                    SettingsActionRow(
                        title = strings.getString(R.string.settings_detail_official_models),
                        subtitle = if (draft.refreshingModels) strings.getString(R.string.settings_detail_fetching) else draft.modelCatalogMessage,
                        buttonText = strings.getString(R.string.settings_detail_refresh),
                        iconRes = R.drawable.ic_refresh,
                        backdrop = backdrop,
                        enabled = !draft.refreshingModels,
                        onClick = { controller.refreshOfficialModels(modelProfile) }
                    )
                    SettingsDivider()
                }
                SettingsTextFieldRow(
                    title = when {
                        unreadable && draft.apiKeyInput.isBlank() -> strings.getString(R.string.settings_detail_api_key_unreadable)
                        draft.saved.apiKey.isNotBlank() -> strings.getString(R.string.settings_detail_api_key_saved)
                        else -> "API Key"
                    },
                    value = draft.apiKeyInput,
                    onValueChange = { draft.apiKeyInput = it },
                    // Password mode can trigger an OEM secure keyboard and block paste/password-manager
                    // affordances. Keep the key local and encrypted, but use the normal ASCII editor.
                    keyboardType = KeyboardType.Ascii,
                    moveCursorToEndOnFocus = true
                )
            }
        }
    }
    item(key = "ai-capability") {
        val strings = LocalContext.current.resources
        GlassPreferenceSection(strings.getString(R.string.settings_detail_api_capabilities)) {
            SettingsGroup(backdrop = backdrop, config = config, modifier = Modifier.fillMaxWidth()) {
                SettingsToggleRow(
                    title = "Responses API",
                    subtitle = if (modelSupportsResponses) {
                        strings.getString(R.string.settings_detail_responses_enabled)
                    } else {
                        strings.getString(R.string.settings_detail_responses_unsupported)
                    },
                    checked = draft.responsesEnabled && modelSupportsResponses,
                    backdrop = backdrop,
                    enabled = modelSupportsResponses,
                    onCheckedChange = { draft.responsesEnabled = it }
                )
                if (draft.responsesEnabled && modelSupportsResponses) {
                    SettingsDivider()
                    SleepDownLiquidDropdownPreference(
                        items = reasoningOptions.map(AiReasoningEffort::label),
                        selectedIndex = reasoningOptions.indexOf(effectiveReasoningEffort).coerceAtLeast(0),
                        title = strings.getString(R.string.ai_reasoning_effort),
                        backdrop = backdrop,
                        config = config,
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = settingsPreferencePadding(),
                        maxHeight = 300.dp,
                        onExpandedChange = {},
                        onSelectedIndexChange = { index ->
                            draft.reasoningEffort = reasoningOptions[index.coerceIn(reasoningOptions.indices)]
                        }
                    )
                }
                if (controller.isCustomProvider) {
                    SettingsDivider()
                    SettingsToggleRow(
                        title = strings.getString(R.string.settings_detail_file_upload),
                        subtitle = strings.getString(R.string.settings_detail_file_upload_summary),
                        checked = draft.supportsFileUpload,
                        backdrop = backdrop,
                        onCheckedChange = {
                            draft.supportsFileUpload = it
                            draft.supportsVision = it
                            if (!it) draft.supportsPdfDirect = false
                        }
                    )
                    if (draft.supportsFileUpload &&
                        !com.nangua.nmcake.feature.ai.model.isOfficialOpenAIBaseUrl(controller.normalizedBaseUrl)) {
                        SettingsDivider()
                        SettingsToggleRow(
                            title = strings.getString(R.string.settings_detail_pdf_direct),
                            subtitle = strings.getString(R.string.settings_detail_pdf_direct_summary),
                            checked = draft.supportsPdfDirect,
                            backdrop = backdrop,
                            onCheckedChange = { draft.supportsPdfDirect = it },
                        )
                    }
                }
                SettingsDivider()
                val outputModes = listOf(
                    StructuredOutputMode.JSON_SCHEMA,
                    StructuredOutputMode.JSON_OBJECT,
                    StructuredOutputMode.PROMPT_ONLY
                )
                SleepDownLiquidDropdownPreference(
                    items = listOf("Schema", "JSON", "Prompt"),
                    selectedIndex = outputModes.indexOf(draft.structuredOutputMode).coerceAtLeast(0),
                    title = strings.getString(R.string.settings_detail_structured_output),
                    backdrop = backdrop,
                    config = config,
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = settingsPreferencePadding(),
                    maxHeight = 260.dp,
                    onExpandedChange = {},
                    onSelectedIndexChange = { index ->
                        draft.structuredOutputMode = outputModes[index.coerceIn(outputModes.indices)]
                    }
                )
            }
        }
    }
}

private fun LazyListScope.aiTestingAndManagementItem(
    config: ScheduleConfigEntity,
    backdrop: Backdrop?,
    controller: AiImportSettingsController,
    profile: AiProviderProfile
) {
    item(key = "ai-testing") {
        val strings = LocalContext.current.resources
        val connectionTest = controller.connectionTestUiState(profile)
        GlassPreferenceSection(strings.getString(R.string.settings_detail_testing_management)) {
            SettingsGroup(backdrop = backdrop, config = config, modifier = Modifier.fillMaxWidth()) {
                SettingsActionRow(
                    title = strings.getString(R.string.settings_detail_connection_test),
                    subtitle = connectionTest.subtitle,
                    buttonText = strings.getString(R.string.settings_detail_test),
                    iconRes = R.drawable.ic_check,
                    backdrop = backdrop,
                    enabled = !connectionTest.testing,
                    onClick = controller::testConnection
                )
                SettingsDivider()
                SettingsActionRow(
                    title = strings.getString(R.string.settings_detail_clear_api_key),
                    subtitle = null,
                    buttonText = strings.getString(R.string.settings_detail_clear),
                    iconRes = R.drawable.ic_delete_history,
                    backdrop = backdrop,
                    destructive = true,
                    onClick = controller::clearApiKey
                )
                if (controller.isCustomProvider) {
                    SettingsDivider()
                    SettingsActionRow(
                        title = strings.getString(R.string.settings_detail_delete_interface),
                        subtitle = null,
                        buttonText = strings.getString(R.string.settings_detail_delete),
                        iconRes = R.drawable.ic_delete_history,
                        backdrop = backdrop,
                        destructive = true,
                        onClick = { controller.showDeleteProviderConfirm = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun AiSettingsDialogs(
    controller: AiImportSettingsController,
    config: ScheduleConfigEntity
) {
    val strings = LocalContext.current.resources
    if (controller.showDeleteProviderConfirm) {
        LiquidAlertDialog(
            title = strings.getString(R.string.settings_detail_delete_custom_interface_title),
            message = strings.getString(R.string.settings_detail_delete_custom_interface_message),
            actions = listOf(
                LiquidAlertAction(strings.getString(R.string.action_cancel), LiquidAlertActionStyle.Cancel) {
                    controller.showDeleteProviderConfirm = false
                },
                LiquidAlertAction(strings.getString(R.string.settings_detail_delete), LiquidAlertActionStyle.Destructive, onClick = controller::confirmDeleteCustomProvider)
            ),
            config = config,
            onDismissRequest = { controller.showDeleteProviderConfirm = false }
        )
    }
}
