package com.nangua.nmcake.feature.backup.webdav

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nangua.nmcake.R
import com.nangua.nmcake.core.ui.designsystem.*
import com.nangua.nmcake.model.ScheduleConfigEntity
import com.nangua.nmcake.ui.designsystem.LiquidAlertAction
import com.nangua.nmcake.ui.designsystem.LiquidAlertActionStyle
import com.nangua.nmcake.ui.designsystem.LiquidAlertDialog

@Composable
internal fun WebDavRestorePrompt(config: ScheduleConfigEntity, canShow: Boolean, onOpen: () -> Unit) {
    val context = LocalContext.current
    val state by WebDavAutomation.state.collectAsState()
    val entry = state.pending ?: return
    var deferred by remember(entry.changeKey(), state.lastCheckAt) { mutableStateOf(false) }
    if (deferred || !state.restoreCheck || !canShow || entry.changeKey() == state.acknowledged) return
    LiquidAlertDialog(
        title = stringResource(R.string.webdav_newer_backup_title),
        message = stringResource(R.string.webdav_newer_backup_message, entry.name),
        actions = listOf(
            LiquidAlertAction(stringResource(R.string.webdav_later), LiquidAlertActionStyle.Cancel) { deferred = true },
            LiquidAlertAction(stringResource(R.string.webdav_view_backup), LiquidAlertActionStyle.Primary) { WebDavAutomation.acknowledge(context, entry); onOpen() }
        ),
        config = config,
        onDismissRequest = { deferred = true }
    )
}
