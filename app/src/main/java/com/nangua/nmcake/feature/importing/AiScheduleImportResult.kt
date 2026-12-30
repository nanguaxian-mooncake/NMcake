package com.nangua.nmcake.feature.importing

data class AiScheduleImportResult(
    val output: String,
    val routeMessage: String,
    val rawOutput: String = output,
    val reasoningOutput: String = "",
    val managedRouteId: String? = null,
    val verifiedEduDraft: com.nangua.nmcake.model.ImportDraft? = null
)
