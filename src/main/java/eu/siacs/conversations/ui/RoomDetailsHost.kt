package eu.siacs.conversations.ui

import android.graphics.Bitmap
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp

internal class RoomDetailsHost {
    private var editing by mutableStateOf(false)

    fun updateEditorVisibility(value: Boolean) { editing = value }

    private var room by mutableStateOf<Room?>(null)

    private data class Room(val name: String, val type: String, val connectionStatus: String, val avatarKey: String?)

    fun update(name: String, type: String, connectionStatus: String, avatarKey: String?) {
        room = Room(name, type, connectionStatus, avatarKey)
    }

    fun setup(view: ComposeView, controls: View, avatar: () -> Bitmap?, onAvatar: () -> Unit, onBack: () -> Unit) {
        view.setContent {
            ImpulseExpressiveTheme {
                val current = room
                ProfileDetailsLayout(current?.name, current?.avatarKey, avatar, onAvatar, onBack,
                    allowPredictive = !editing) { titleAlpha, nameModifier, _ ->
                    if (current != null) {
                        Column(Modifier.fillMaxWidth()) {
                            RoomDetailsHeading(current.name, current.type, current.connectionStatus, titleAlpha, nameModifier)
                            AndroidView(factory = { controls }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun RoomDetailsHeading(name: String, type: String, connectionStatus: String, alpha: Float, nameModifier: Modifier) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(name, modifier = nameModifier, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
        Text(type, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(connectionStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
