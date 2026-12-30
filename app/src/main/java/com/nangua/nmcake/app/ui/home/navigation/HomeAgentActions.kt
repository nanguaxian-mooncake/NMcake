package com.nangua.nmcake.app.ui.home.navigation

import android.content.Context
import android.net.Uri
import com.nangua.nmcake.R
import com.nangua.nmcake.app.state.ScheduleViewModel
import com.nangua.nmcake.app.ui.agentSettingsPage
import com.nangua.nmcake.app.ui.openHomeSettingsDetail
import com.nangua.nmcake.domain.agent.AgentActionHandler
import com.nangua.nmcake.domain.agent.AgentPlanExecutionResult
import com.nangua.nmcake.domain.agent.executeInOrder
import com.nangua.nmcake.domain.agent.isSettingWrite
import com.nangua.nmcake.model.ScheduleConfigEntity
import com.nangua.nmcake.model.agent.AgentValidatedActionType

/** The home host supplies the destinations for a confirmed assistant plan. */
internal fun homeAgentActions(
    context: Context,
    viewModel: ScheduleViewModel,
    importRoute: HomeImportRoute,
    openScheduleAdjustments: (ScheduleConfigEntity) -> Unit,
    openScheduleManager: () -> Unit,
    openPersonalization: () -> Unit
): AgentActionHandler = { plan, onResult ->
    plan.executeInOrder(onResult) { batch, done ->
        val actions = batch.actions
        val action = actions.first()
        when (action.type) {
            AgentValidatedActionType.ADD,
            AgentValidatedActionType.UPDATE,
            AgentValidatedActionType.REPLACE,
            AgentValidatedActionType.DELETE,
            AgentValidatedActionType.SET_SETTING,
            AgentValidatedActionType.SET_PERIOD_SETTINGS,
            AgentValidatedActionType.SET_ADJUSTMENTS -> {
                if (actions.any { it.type.isSettingWrite }) viewModel.executeAgentSettingPlan(actions, done)
                else viewModel.executeAgentPlan(actions, done)
            }
            AgentValidatedActionType.OPEN_SETTINGS -> viewModel.openAgentPage(done) { current ->
                if (action.settingsPage == "SCHEDULE_ADJUSTMENTS") {
                    openScheduleAdjustments(current.config)
                } else if (action.settingsPage == "SCHEDULE_MANAGER") {
                    openScheduleManager()
                } else if (action.settingsPage == "PERSONALIZATION") {
                    openPersonalization()
                } else agentSettingsPage(action.settingsPage)?.let { page ->
                    context.openHomeSettingsDetail(page, current.config.id)
                }
            }
            AgentValidatedActionType.OPEN_IMPORT -> {
                val opened = importRoute.open(action.importText,
                    listOfNotNull(action.importAttachmentUri?.let(Uri::parse)))
                done(
                    AgentPlanExecutionResult(
                        success = opened,
                        preview = null,
                        verified = opened,
                        message = context.getString(
                            if (opened) R.string.home_agent_import_opened else R.string.home_agent_import_open_failed
                        )
                    )
                )
            }
            AgentValidatedActionType.CREATE_SCHEDULE ->
                viewModel.createScheduleFromAgent(action.scheduleName.orEmpty(), done)
            AgentValidatedActionType.ACTIVATE_SCHEDULE ->
                action.scheduleId?.let { viewModel.activateScheduleFromAgent(it, done) }
                    ?: done(
                        AgentPlanExecutionResult(false, null, false, context.getString(R.string.home_agent_target_schedule_missing))
                    )
            AgentValidatedActionType.DELETE_SCHEDULE ->
                action.scheduleId?.let { viewModel.deleteScheduleFromAgent(it, done) }
                    ?: done(
                        AgentPlanExecutionResult(false, null, false, context.getString(R.string.home_agent_target_schedule_missing))
                    )
        }
    }
}
