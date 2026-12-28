package eu.siacs.conversations.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import eu.siacs.conversations.BuildConfig
import eu.siacs.conversations.R
import eu.siacs.conversations.ui.activity.UpdatesActivity

/**
 * "Help and support", opened from the three-dot menu on the main screen and in every chat. For
 * the people who get stuck and don't know where to look: each row fixes a common problem
 * directly (a permission the phone switched off, notification sounds, a stuck update) instead of
 * explaining it, plus one button that copies the app and phone details to send to whoever helps.
 */
class HelpSupportSheetFragment : BottomSheetDialogFragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                ImpulseExpressiveTheme {
                    var showReport by rememberSaveable { mutableStateOf(false) }
                    if (showReport) ReportProblemDialog(
                        onClose = { showReport = false },
                        onSend = { written ->
                            showReport = false
                            reportProblem(written)
                        },
                    )
                    Column(
                        modifier =
                            Modifier.fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Hero icon and title.
                        Icon(
                            painterResource(R.drawable.ic_help_24dp),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.height(48.dp).padding(bottom = 4.dp),
                        )
                        Text(
                            text = stringResource(R.string.help_and_support),
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.help_sheet_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            HelpRow(
                                GroupPosition.TOP,
                                R.drawable.ic_call_24dp,
                                R.string.help_calls_title,
                                R.string.help_calls_summary,
                                ::fixCalls,
                            )
                            HelpRow(
                                GroupPosition.MIDDLE,
                                R.drawable.ic_notifications_24dp,
                                R.string.help_sounds_title,
                                R.string.help_sounds_summary,
                                ::openSoundSetup,
                            )
                            HelpRow(
                                GroupPosition.MIDDLE,
                                R.drawable.ic_system_update_24dp,
                                R.string.help_updates_title,
                                R.string.help_updates_summary,
                                ::openUpdates,
                            )
                            HelpRow(
                                GroupPosition.MIDDLE,
                                R.drawable.ic_info_outline_24dp,
                                R.string.help_copy_title,
                                R.string.help_copy_summary,
                                ::copyDeviceInfo,
                            )
                            HelpRow(
                                GroupPosition.MIDDLE,
                                R.drawable.ic_error_24dp,
                                R.string.help_report_title,
                                R.string.help_report_summary,
                                { showReport = true },
                            )
                            HelpRow(
                                GroupPosition.BOTTOM,
                                R.drawable.ic_chat_24dp,
                                R.string.help_contact_title,
                                R.string.help_contact_summary,
                                ::contactDeveloper,
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }

    @Composable
    private fun HelpRow(
        position: GroupPosition,
        @DrawableRes icon: Int,
        @StringRes title: Int,
        @StringRes summary: Int,
        onClick: () -> Unit,
    ) {
        ExpressiveGroupRow(position) {
            ListItem(
                leadingContent = {
                    Icon(
                        painterResource(icon),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                headlineContent = { Text(stringResource(title)) },
                supportingContent = { Text(stringResource(summary)) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable {
                    onClick()
                },
            )
        }
    }

    private fun fixCalls() {
        val intent = CallPermissions.fixIntent(requireContext())
        if (intent == null) {
            Toast.makeText(requireContext(), R.string.help_calls_all_good, Toast.LENGTH_LONG).show()
            return
        }
        try {
            startActivity(intent)
            dismiss()
        } catch (_: RuntimeException) {
            startActivity(Intent(requireContext(), NotificationSetupActivity::class.java))
            dismiss()
        }
    }

    // Opens a chat with the support address inside Impulse itself (the app handles xmpp: links;
    // with several accounts it asks which one to write from).
    private fun contactDeveloper() {
        val intent =
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse("xmpp:$SUPPORT_JID?message"))
                .setPackage(requireContext().packageName)
        try {
            startActivity(intent)
            dismiss()
        } catch (_: RuntimeException) {
            Toast.makeText(requireContext(), SUPPORT_JID, Toast.LENGTH_LONG).show()
        }
    }

    @Composable
    private fun ReportProblemDialog(onClose: () -> Unit, onSend: (String) -> Unit) {
        var description by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onClose,
            icon = { Icon(painterResource(R.drawable.ic_error_24dp), contentDescription = null) },
            title = { Text(stringResource(R.string.help_report_title)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.help_report_dialog_message))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.help_report_hint)) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = { Button(onClick = { onSend(description.trim()) }) { Text(stringResource(R.string.send_now)) } },
            dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.not_now)) } },
        )
    }

    // "Report a problem": the person describes what went wrong, and it goes to the support chat
    // like a crash report does -- with a tracking ID (BUG-XXXX) so they are told when it is fixed.
    private fun reportProblem(written: String) {
        val context = requireContext()
        val activity = activity as? XmppActivity
        val service = activity?.xmppConnectionService
        val account = service?.let { eu.siacs.conversations.utils.AccountUtils.getFirstEnabled(it) }
        if (service == null || account == null) {
            Toast.makeText(context, R.string.help_report_no_account, Toast.LENGTH_LONG).show()
            return
        }
        val body =
            "User report:\n" +
                (written.ifEmpty { "(no description)" }) +
                "\n\nVersion: ${BuildConfig.APP_NAME} ${BuildConfig.VERSION_NAME}\n" +
                "Manufacturer: ${Build.MANUFACTURER}\n" +
                "Device: ${Build.DEVICE} (${Build.MODEL})\n" +
                "Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        val (id, text) =
            eu.siacs.conversations.utils.ExceptionHelper.trackedReportWithId(context, body)
        val conversation =
            service.findOrCreateConversation(
                account,
                eu.siacs.conversations.Config.BUG_REPORTS,
                false,
                true,
            )
        service.sendMessage(
            eu.siacs.conversations.entities.Message(
                conversation,
                text,
                eu.siacs.conversations.entities.Message.ENCRYPTION_NONE,
            )
        )
        Toast.makeText(context, getString(R.string.help_report_sent, id), Toast.LENGTH_LONG)
            .show()
        dismiss()
    }

    private fun openSoundSetup() {
        startActivity(Intent(requireContext(), NotificationSetupActivity::class.java))
        dismiss()
    }

    private fun openUpdates() {
        startActivity(Intent(requireContext(), UpdatesActivity::class.java))
        dismiss()
    }

    private fun copyDeviceInfo() {
        // If the silent-update test has been run, its report goes along: it is exactly what is
        // needed to say why an update could not install by itself on this phone.
        val silentReport =
            eu.siacs.conversations.update.UpdatePreferences(requireContext()).lastInstallReport
        val info =
            "Impulse ${BuildConfig.VERSION_NAME}\n" +
                "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})\n" +
                "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" +
                (silentReport?.let { "\n\nLast silent-update test:\n$it" } ?: "") +
                "\n\nSound mode: ${soundModeReport(requireContext())}" +
                (eu.siacs.conversations.ui.glass.GlassEdgeToEdge.report(requireActivity())
                    ?.let { "\n\nGlass chat layout:\n$it" } ?: "") +
                (eu.siacs.conversations.update.SupportDiagnostics.report(requireContext())
                    ?.let { "\n\nSupport commands received:\n$it" } ?: "")
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Impulse", info))
        Toast.makeText(requireContext(), R.string.help_copy_done, Toast.LENGTH_SHORT).show()
    }

    /** What decides whether the phone tells contacts it is busy (Do not disturb): the ringer mode and the filter. */
    private fun soundModeReport(context: Context): String {
        val ringer = context.getSystemService(android.media.AudioManager::class.java)?.ringerMode
        val filter = context.getSystemService(android.app.NotificationManager::class.java)?.currentInterruptionFilter
        val settings = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
        return "ringer=$ringer (2 normal, 1 vibrate, 0 silent), interruption filter=$filter (1 all, 2 priority, 3 none, 4 alarms), " +
            "dnd sync=${settings.getBoolean(eu.siacs.conversations.AppSettings.DND_SYNC_SYSTEM, true)}, " +
            "vibrate as silent=${settings.getBoolean(eu.siacs.conversations.AppSettings.DND_INCLUDE_SILENT_MODES, true)}, " +
            "this phone counts as silenced=${eu.siacs.conversations.android.Device(context).isPhoneSilenced(
                settings.getBoolean(eu.siacs.conversations.AppSettings.DND_INCLUDE_SILENT_MODES, true))}" +
            ownPresences()
    }

    /** Every resource of the account itself that the server shows: a contact is shown as "on silent" if ANY of them is. */
    private fun ownPresences(): String {
        val service = (activity as? XmppActivity)?.xmppConnectionService ?: return ""
        return try {
            service.accounts.joinToString("") { account ->
                val own = account.xmppConnection
                    .getManager(eu.siacs.conversations.xmpp.manager.PresenceManager::class.java)
                    .getPresences(account.jid.asBareJid())
                "\n${account.jid.asBareJid()} presences: " +
                    (own.joinToString { "${it.from?.resource}=${it.availability}" }.ifBlank { "none" })
            }
        } catch (e: Exception) {
            ""
        }
    }

    companion object {
        const val TAG = "HelpSupportSheet"
        const val SUPPORT_JID = "support@on-chat.ru"
    }
}
