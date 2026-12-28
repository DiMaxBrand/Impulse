package eu.siacs.conversations.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.siacs.conversations.R
import eu.siacs.conversations.worker.PendingScheduledMessage
import eu.siacs.conversations.worker.ScheduledReminderWorker
import java.util.Date
import kotlinx.coroutines.launch

@Composable
internal fun pendingScheduledMessages(conversationId: String?): List<PendingScheduledMessage> {
    val context = LocalContext.current.applicationContext
    if (conversationId == null) return emptyList()
    return key(conversationId) {
        val pending by remember(conversationId, context) {
            ScheduledReminderWorker.observe(context, conversationId)
        }.collectAsState(initial = emptyList())
        pending
    }
}

@Composable
internal fun ScheduledMessageBubble(item: PendingScheduledMessage, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val sendTime = remember(context, item.sendAt) {
        val date = Date(item.sendAt)
        val day = android.text.format.DateFormat.getMediumDateFormat(context).format(date)
        val time = android.text.format.DateFormat.getTimeFormat(context).format(date)
        context.getString(R.string.scheduled_send_time, day, time)
    }
    val location = stringResource(R.string.location)
    val attachments = item.attachments.joinToString("\n") { it ?: location }
    var editing by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var body by remember(item.body) { mutableStateOf(item.body) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    Box(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp), contentAlignment = Alignment.CenterEnd) {
        Surface(
            color = lerp(colors.primaryContainer, colors.surfaceContainerHighest, 0.38f),
            contentColor = colors.onPrimaryContainer,
            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(0.83f)
                .then(if (item.editable) Modifier.clickable {
                    body = item.body
                    failed = false
                    confirmingDelete = false
                    editing = true
                } else Modifier),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                if (attachments.isNotBlank()) Text(attachments, style = MaterialTheme.typography.bodyMedium)
                if (item.body.isNotBlank()) Text(item.body, style = MaterialTheme.typography.bodyLarge)
                Row(
                    Modifier.align(Alignment.End).padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_schedule_24dp), stringResource(R.string.scheduled_message),
                        modifier = Modifier.size(15.dp))
                    Text(sendTime, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
    if (editing) {
        AlertDialog(
            onDismissRequest = { if (!busy) editing = false },
            title = { Text(stringResource(if (confirmingDelete) R.string.delete_scheduled_message else R.string.scheduled_message)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!confirmingDelete) {
                        Text(sendTime)
                        if (attachments.isNotBlank()) Text(attachments)
                        OutlinedTextField(
                            value = body, onValueChange = { body = it }, enabled = !busy,
                            label = { Text(stringResource(R.string.send_message)) },
                        )
                    }
                    if (failed) Text(stringResource(R.string.scheduled_message_update_failed), color = colors.error)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && (confirmingDelete || (body != item.body && (body.isNotBlank() || item.attachments.isNotEmpty()))),
                    onClick = {
                        busy = true
                        scope.launch {
                            val changed = if (confirmingDelete) ScheduledReminderWorker.delete(context, item)
                            else ScheduledReminderWorker.edit(context, item, body)
                            if (changed) editing = false else failed = true
                            busy = false
                        }
                    },
                ) { Text(stringResource(if (confirmingDelete) R.string.delete else R.string.save)) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = {
                    if (confirmingDelete) confirmingDelete = false else confirmingDelete = true
                    failed = false
                }) { Text(stringResource(if (confirmingDelete) R.string.cancel else R.string.delete)) }
            },
        )
    }
}
