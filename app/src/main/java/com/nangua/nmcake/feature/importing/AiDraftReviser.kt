package com.nangua.nmcake.feature.importing

import android.content.Context
import com.nangua.nmcake.model.ImportDraft
import com.nangua.nmcake.feature.ai.model.AiImportSettings
import com.nangua.nmcake.feature.ai.transport.AiImportInteraction

/** A revision operates only on the preview draft. The host supplies the implementation. */
internal fun interface AiDraftReviser {
    suspend fun revise(
        context: Context,
        draft: ImportDraft,
        instruction: String,
        history: AiEduImportProgress,
        settings: AiImportSettings,
        interaction: AiImportInteraction?,
        onReasoning: (String) -> Unit,
        onCheckpoint: (ImportDraft, String) -> Unit,
        quotaActionId: String?
    ): AiScheduleImportResult
}
