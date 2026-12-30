package eu.siacs.conversations.ui

import android.app.Dialog
import android.app.NotificationManager
import android.content.DialogInterface
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import androidx.preference.PreferenceManager
import eu.siacs.conversations.AppSettings
import eu.siacs.conversations.R
import eu.siacs.conversations.services.NotificationService
import eu.siacs.conversations.services.XmppConnectionService
import eu.siacs.conversations.ui.glass.GlassDropCard

/** Previews the selected Impulse tone without changing the phone or channel ringtone. */
class IncomingRingtoneOffer : DialogFragment() {
    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private var audioManager: AudioManager? = null
    private var playing by mutableStateOf(false)
    private var previewMessage by mutableStateOf<Int?>(null)

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog =
        Dialog(requireContext(), android.R.style.Theme_Translucent_NoTitleBar).apply {
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window?.setDimAmount(0f)
            setCanceledOnTouchOutside(false)
            setVolumeControlStream(AudioManager.STREAM_RING)
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?,
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            ImpulseExpressiveTheme {
                GlassDropCard(
                    enabled = LiquidGlass.enabled(requireContext()),
                    // An accidental tap on the dimmed area must not consume the launch offer.
                    onDismiss = {},
                ) {
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.ic_call_24dp), null)
                            }
                        }
                        Text(
                            stringResource(R.string.ringtone_offer_title),
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            stringResource(R.string.ringtone_offer_description),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        OutlinedButton(
                            onClick = { if (playing) stopPreview() else playPreview() },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(if (playing) R.string.ringtone_offer_stop else R.string.ringtone_offer_preview))
                        }
                        val message = previewMessage
                        if (message != null) {
                            Text(
                                stringResource(message),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Button(onClick = { finish(false) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.ringtone_offer_use_impulse))
                        }
                        TextButton(onClick = { finish(true) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.ringtone_offer_keep))
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    override fun onCancel(dialog: DialogInterface) {
        if (arguments?.getBoolean(ARG_MANUAL) != true) saveChoice(null)
        super.onCancel(dialog)
    }

    override fun onPause() {
        stopPreview()
        super.onPause()
    }

    private fun finish(useOwn: Boolean) {
        stopPreview()
        saveChoice(useOwn)
        dismiss()
    }

    private fun saveChoice(useOwn: Boolean?) {
        val context = context ?: return
        val editor = PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(PREF_OFFER_SEEN, true)
        if (useOwn != null) editor.putBoolean(AppSettings.CUSTOM_INCOMING_RINGTONE, useOwn)
        editor.apply()
        if (useOwn != null) NotificationService.syncIncomingCallRingtone(context)
    }

    private fun playPreview() {
        if (XmppConnectionService.isCallBusy()) {
            previewMessage = R.string.ringtone_offer_preview_failed
            return
        }
        previewMessage = null
        val context = requireContext()
        val manager = context.getSystemService(AudioManager::class.java)
        val notifications = context.getSystemService(NotificationManager::class.java)
        // Match the actual Impulse incoming ringtone policy. Do not touch the global sound mode.
        if (manager.ringerMode != AudioManager.RINGER_MODE_NORMAL ||
            manager.getStreamVolume(AudioManager.STREAM_RING) == 0 ||
            notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        ) {
            previewMessage = R.string.ringtone_offer_preview_muted
            return
        }
        val tone = if (AppSettings(context).useCalmCallRingtone()) {
            R.raw.call_incoming_calm
        } else {
            R.raw.call_incoming_bright
        }
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change -> if (change < 0) stopPreview() }
            .build()
        if (manager.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            previewMessage = R.string.ringtone_offer_preview_failed
            return
        }
        audioManager = manager
        focus = request
        try {
            val sample = checkNotNull(MediaPlayer.create(context, tone, attributes, AudioManager.AUDIO_SESSION_ID_GENERATE))
            player = sample
            sample.setOnCompletionListener { if (player === it) stopPreview() }
            sample.setOnErrorListener { current, _, _ ->
                if (player === current) {
                    stopPreview()
                    previewMessage = R.string.ringtone_offer_preview_failed
                }
                true
            }
            sample.start()
            playing = true
        } catch (_: RuntimeException) {
            stopPreview()
            previewMessage = R.string.ringtone_offer_preview_failed
        }
    }

    private fun stopPreview() {
        val current = player
        player = null
        current?.release()
        playing = false
        focus?.let { audioManager?.abandonAudioFocusRequest(it) }
        focus = null
        audioManager = null
    }

    companion object {
        const val TAG = "IncomingRingtoneOffer"
        private const val PREF_OFFER_SEEN = "incoming_ringtone_offer_seen"
        private const val ARG_MANUAL = "manual_preview"

        @JvmStatic
        fun maybeShow(activity: FragmentActivity) {
            val fragments = activity.supportFragmentManager
            if (fragments.isStateSaved || XmppConnectionService.isCallBusy()
                || fragments.fragments.any { it is DialogFragment && it.isAdded }
            ) return
            val preferences = PreferenceManager.getDefaultSharedPreferences(activity)
            if (preferences.getBoolean(PREF_OFFER_SEEN, false)
                || !AppSettings(activity).useExperimentalCallSounds()
                || !NotificationService.hasOwnIncomingCallRingtone(activity)
            ) return
            IncomingRingtoneOffer().showNow(fragments, TAG)
        }

        // Settings is always an explicit entry point, independent of the one-time launch flag.
        @JvmStatic
        fun showFromSettings(fragments: FragmentManager): Boolean {
            if (fragments.isStateSaved || fragments.findFragmentByTag(TAG) != null) return false
            IncomingRingtoneOffer().apply {
                arguments = Bundle().apply { putBoolean(ARG_MANUAL, true) }
            }.showNow(fragments, TAG)
            return true
        }
    }
}
