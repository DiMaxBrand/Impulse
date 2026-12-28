package eu.siacs.conversations.ui

import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.compose.ui.geometry.Rect
import eu.siacs.conversations.entities.Account
import eu.siacs.conversations.entities.Conversation
import eu.siacs.conversations.entities.Conversational
import eu.siacs.conversations.entities.Message
import eu.siacs.conversations.entities.Transferable
import eu.siacs.conversations.xmpp.Jid
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = android.app.Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class ChatStyleParityTest {
    @get:Rule val files = TemporaryFolder()

    @Test fun nativeEditorClearsAtSendAndEachLaunchKeepsItsOwnText() {
        val state = ConversationScreenState()
        val editor = EditText(RuntimeEnvironment.getApplication()).apply {
            layoutParams = ViewGroup.LayoutParams(240, 64)
        }
        state.composerEditor = editor
        state.sendLaunches.textOrigin = Rect(30f, 700f, 330f, 760f)
        for (body in listOf("One", "Two")) {
            state.setInput(body)
            editor.setText(body)
            editor.measure(View.MeasureSpec.makeMeasureSpec(240, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(64, View.MeasureSpec.EXACTLY))
            editor.layout(0, 0, 240, 64)
            state.onTextSent(body, body, "chat", fullEffects = true)
            assertTrue(editor.text.isEmpty())
            assertTrue(state.getInput().isEmpty())
        }
        val (one, two) = state.sendLaunches.flights
        assertNotNull(one.textPicture)
        assertNotNull(two.textPicture)
        assertNotSame(one.textPicture, two.textPicture)
        editor.setText("New draft")
        state.sendLaunches.clear()
        assertEquals("New draft", editor.text.toString())
    }

    @Test fun repliesCorrectionsAndDemoChatsCannotOpenAnUnusableSchedulePicker() {
        val state = ConversationScreenState()
        val account = Account(Jid.of("local@example.org"), "")
        val recipient = Jid.of("friend@example.org")
        val chat = object : Conversation("Friend", account, recipient, Conversational.MODE_SINGLE) {
            // No connection or server-side roster is needed to test the picker.
            override fun getNextEncryption() = Message.ENCRYPTION_NONE
        }
        val message = Message(chat, "old", Message.ENCRYPTION_NONE)
        assertTrue(state.canSchedule(chat))
        state.replyingTo.value = message
        assertFalse(state.canSchedule(chat))
        state.replyingTo.value = null
        state.correcting.value = message
        assertFalse(state.canSchedule(chat))
        state.sendLaunches.textOrigin = Rect(30f, 700f, 330f, 760f)
        state.setInput("edited")
        state.onTextSent("edited", "id", "chat", fullEffects = true)
        assertTrue(state.sendLaunches.flights.isEmpty())
        state.correcting.value = null
        assertTrue(state.canSchedule(chat))
        assertFalse(state.canSchedule(DemoConversation(account, "Friend", recipient)))
    }

    @Test fun choosingOrClearingAStatusClosesBothMenusOnEveryUse() {
        val state = ConversationScreenState()
        repeat(2) { index ->
            state.setInput(if (index == 0) "..." else "My next draft")
            state.attachCardOpen.value = true
            state.replyStatusPickerVisible.value = true
            state.onReplyStatusChosen(if (index == 0) "working" else "clear")
            assertEquals(if (index == 0) "" else "My next draft", state.getInput())
            assertFalse(state.attachCardOpen.value)
            assertFalse(state.replyStatusPickerVisible.value)
            assertEquals(index + 1, state.replyStatusChoiceEpoch.intValue)
        }
    }

    @Test fun videoActionUsesLocalDataAndTransferStateIndependentlyOfTheThumbnail() {
        val file = files.newFile("video.mp4")
        assertFalse(file.hasLocalVideoData())
        assertFalse(files.root.hasLocalVideoData())
        file.writeBytes(byteArrayOf(1, 2, 3))
        assertTrue(file.hasLocalVideoData())
        assertTrue(file.delete())
        assertFalse(file.hasLocalVideoData())
        for (status in listOf(Transferable.STATUS_CHECKING, Transferable.STATUS_COMPRESSING,
            Transferable.STATUS_UPLOADING, Transferable.STATUS_DOWNLOADING)) {
            assertTrue(mediaTransferInProgress(status))
        }
        assertFalse(mediaTransferInProgress(null))
        assertFalse(mediaTransferInProgress(Transferable.STATUS_FAILED))
    }
}
