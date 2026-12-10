package eu.siacs.conversations.worker

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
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

/** Delivers a local, durable reminder to the account's own conversation. */
class ScheduledReminderWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val conversationId = inputData.getString(CONVERSATION) ?: return Result.failure()
        val body = inputData.getString(BODY) ?: return Result.failure()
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
                if (!conversation.withSelf()) return@withContext Result.failure()

                val uuid = id.toString()
                if (xmpp.databaseBackend.getMessage(conversation, uuid) == null) {
                    val encryption = conversation.nextEncryption
                    if (encryption == Message.ENCRYPTION_PGP) return@withContext Result.retry()
                    val message = Message(conversation, body, encryption)
                    message.replaceUuid(uuid)
                    xmpp.sendMessage(message)
                }
                xmpp.notificationService.showScheduledReminder(conversationId, uuid)
                Result.success()
            }
        } finally {
            applicationContext.unbindService(connection)
        }
    }

    companion object {
        private const val CONVERSATION = "conversation"
        private const val BODY = "body"

        suspend fun enqueue(context: Context, conversationId: String, body: String, at: Long): Boolean =
            withContext(Dispatchers.IO) {
                try {
                    val request = OneTimeWorkRequestBuilder<ScheduledReminderWorker>()
                        .setInitialDelay((at - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS)
                        .setInputData(workDataOf(CONVERSATION to conversationId, BODY to body))
                        .build()
                    WorkManager.getInstance(context).enqueue(request).result.get()
                    true
                } catch (error: IllegalArgumentException) {
                    false
                } catch (error: IllegalStateException) {
                    false
                } catch (error: java.util.concurrent.ExecutionException) {
                    false
                }
            }
    }
}
