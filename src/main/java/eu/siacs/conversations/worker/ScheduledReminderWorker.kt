package eu.siacs.conversations.worker

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import eu.siacs.conversations.crypto.axolotl.FingerprintStatus
import eu.siacs.conversations.entities.Conversation
import eu.siacs.conversations.entities.Conversational
import eu.siacs.conversations.ui.util.Attachment
import eu.siacs.conversations.utils.MimeUtils
import java.io.File
import java.io.IOException
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import eu.siacs.conversations.entities.Message
import eu.siacs.conversations.services.XmppConnectionService
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Delivers scheduled messages and preserves work enqueued by older app versions. */
class ScheduledReminderWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val conversationId = inputData.getString(CONVERSATION) ?: return Result.failure()
        val directory = inputData.getString(PAYLOAD)?.let { payloadDirectory(applicationContext, it) }
        val manifest = directory?.let { File(it, "payload.json") }
        if (directory != null && File(directory, "sent").exists()) {
            manifest?.delete()
            return Result.success()
        }
        val payload = if (manifest != null) {
            JSONObject(manifest.readText())
        } else {
            // Keep reminders enqueued by alpha.81 readable after the update.
            JSONObject().put(BODY, inputData.getString(BODY) ?: return Result.failure())
        }
        val service = CompletableDeferred<XmppConnectionService>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                service.complete((binder as XmppConnectionService.XmppConnectionBinder).service)
            }

            override fun onServiceDisconnected(name: ComponentName) = Unit
        }
        val intent = Intent(applicationContext, XmppConnectionService::class.java)
        if (!applicationContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)) {
            return Result.retry()
        }
        try {
            val xmpp = withTimeoutOrNull(15_000) { service.await() } ?: return Result.retry()
            return withContext(Dispatchers.IO) {
                if (!xmpp.restoredFromDatabaseLatch.await(15, TimeUnit.SECONDS)) return@withContext Result.retry()
                val conversation = xmpp.findConversationByUuidReliable(conversationId)
                    ?: return@withContext Result.failure()
                if (conversation.getMode() != Conversational.MODE_SINGLE) return@withContext Result.failure()
                val encryption = conversation.nextEncryption
                if (encryption == Message.ENCRYPTION_PGP ||
                    (payload.optBoolean("encrypted") && encryption != Message.ENCRYPTION_AXOLOTL)
                ) return@withContext Result.retry()
                if (encryption == Message.ENCRYPTION_AXOLOTL && needsKeyTrust(conversation)) {
                    conversation.getAccount().axolotlService.createSessionsIfNeeded(conversation)
                    return@withContext Result.retry()
                }

                val files = payload.optJSONArray("attachments") ?: JSONArray()
                val attachmentIds = mutableSetOf<String>()
                for (index in 0 until files.length()) {
                    val item = files.getJSONObject(index)
                    val uuid = item.getString("uuid")
                    val location = item.optString("location")
                    if (location.isEmpty()) attachmentIds += uuid
                    if (xmpp.databaseBackend.getMessage(conversation, uuid) != null) continue
                    val message = Message(conversation, location, encryption)
                    message.replaceUuid(uuid)
                    if (location.isEmpty()) {
                        val file = File(requireNotNull(directory), item.getString("file"))
                        if (!file.isFile) return@withContext Result.failure()
                        message.type = Message.TYPE_FILE
                        message.setRelativeFilePath(Message.StorageLocation(file, false))
                        xmpp.fileBackend.updateFileParams(message)
                    }
                    xmpp.sendMessage(message)
                }
                val body = payload.optString(BODY)
                val uuid = if (body.isNotBlank()) id.toString() else files.getJSONObject(0).getString("uuid")
                if (body.isNotBlank() && xmpp.databaseBackend.getMessage(conversation, uuid) == null) {
                    val message = Message(conversation, body, encryption)
                    message.replaceUuid(uuid)
                    val otherMessages = conversation.snapshotMessages().mapNotNull { it.getUuid() }
                        .filterNot(attachmentIds::contains).toSet()
                    if (attachmentIds.isEmpty() || !xmpp.sendCaption(conversation, message, otherMessages)) {
                        xmpp.sendMessage(message)
                    }
                }
                if (conversation.withSelf()) xmpp.notificationService.showScheduledReminder(conversationId, uuid)
                if (directory != null) {
                    File(directory, "sent").createNewFile()
                    manifest?.delete()
                }
                Result.success()
            }
        } finally {
            applicationContext.unbindService(connection)
        }
    }

    companion object {
        private const val CONVERSATION = "conversation"
        private const val BODY = "body"

        private const val PAYLOAD = "payload"

        private fun payloadDirectory(context: Context, id: String): File =
            File(context.filesDir, "attachments/scheduled/$id")

        internal fun needsKeyTrust(conversation: Conversation): Boolean {
            val service = conversation.getAccount().axolotlService
            val targets = service.getCryptoTargets(conversation)
            val undecided = FingerprintStatus.createActiveUndecided()
            return !conversation.acceptedCryptoTargets.containsAll(targets) ||
                service.getKeysWithTrust(undecided).isNotEmpty() ||
                service.getKeysWithTrust(undecided, targets).isNotEmpty() ||
                service.findDevicesWithoutSession(conversation).isNotEmpty() ||
                service.anyTargetHasNoTrustedKeys(targets) || service.hasPendingKeyFetches(targets)
        }

        suspend fun enqueue(
            context: Context,
            conversation: Conversation,
            body: String,
            at: Long,
            attachments: List<Attachment> = emptyList(),
        ): Boolean = withContext(Dispatchers.IO) {
            if (body.isBlank() && attachments.isEmpty()) return@withContext false
            val payloadId = UUID.randomUUID().toString()
            val directory = payloadDirectory(context, payloadId)
            var enqueued = false
            try {
                if (!directory.mkdirs()) return@withContext false
                val items = JSONArray()
                for (attachment in attachments) {
                    val uuid = UUID.randomUUID().toString()
                    val item = JSONObject().put("uuid", uuid)
                    if (attachment.type == Attachment.Type.LOCATION) {
                        item.put("location", attachment.uri.toString())
                    } else {
                        val originalName = MimeUtils.getDisplayName(context, attachment.uri)
                            ?.substringAfterLast('/')?.substringAfterLast('\\')
                            ?.takeUnless { it.isBlank() || it == "." || it == ".." }
                            ?: MimeUtils.guessExtensionFromMimeType(attachment.mime)?.let { "attachment.$it" }
                            ?: "attachment"
                        val relativePath = "$uuid/$originalName"
                        val output = File(directory, relativePath)
                        if (!requireNotNull(output.parentFile).mkdirs()) throw IOException("Cannot stage attachment")
                        val input = context.contentResolver.openInputStream(attachment.uri)
                            ?: throw IOException("Cannot open attachment")
                        input.use { source -> output.outputStream().use { source.copyTo(it) } }
                        item.put("file", relativePath)
                    }
                    items.put(item)
                }
                File(directory, "payload.json").writeText(
                    JSONObject().put(BODY, body).put("attachments", items)
                        .put("encrypted", conversation.nextEncryption == Message.ENCRYPTION_AXOLOTL).toString(),
                )
                val request = OneTimeWorkRequestBuilder<ScheduledReminderWorker>()
                    .setInitialDelay((at - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf(CONVERSATION to conversation.getUuid(), PAYLOAD to payloadId))
                    .build()
                WorkManager.getInstance(context).enqueue(request).result.get()
                enqueued = true
                true
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            } catch (_: IllegalStateException) {
                false
            } catch (_: java.util.concurrent.ExecutionException) {
                false
            } finally {
                if (!enqueued) directory.deleteRecursively()
            }
        }
    }
}
