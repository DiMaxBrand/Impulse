package eu.siacs.conversations.ui

import android.content.Context
import android.content.SharedPreferences
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.preference.PreferenceManager

/** How much the app is allowed to move. Stored as the pref string [key]. */
enum class AnimationLevel(val key: String) {
    FULL("full"),
    AUTOMATIC("auto"),
    REDUCED("reduced"),
    OFF("off");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: FULL
    }
}

enum class ChatBackground(val key: String) {
    PLAIN("plain"),
    TONAL("tonal"),
    IMAGE("image");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: PLAIN
    }
}

/**
 * Compose-observable view of the "Appearance" preferences that the chat and call screens read.
 * Backed by the default SharedPreferences (same store as every other setting); a listener keeps the
 * snapshot state in sync, so a change made in the Appearance screen shows up in an already-open
 * chat without restarting anything.
 */
object AppearanceState {
    const val TEXT_SCALE = "message_text_scale"
    const val DATE_PILLS = "show_date_pills"
    const val DATE_LABEL_WEEKDAY = "date_label_weekday"
    const val HAPTICS = "haptic_feedback"
    const val CHAT_BACKGROUND = "chat_background"
    const val CHAT_BACKGROUND_DIM = "chat_background_dim"
    const val CHAT_BACKGROUND_IMAGE = "chat_background_image"
    const val ANIMATION_LEVEL = "animation_level"
    const val PROFILE_FORCE_TOP_EDGE = "profile_force_top_edge"
    const val PROFILE_WHITE_TOP_EDGE = "profile_white_top_edge"
    const val ALIGN_START = "align_start"
    const val AVATARS_11 = "show_avatars"
    const val AVATARS_ACCOUNTS = "show_avatars_accounts"
    const val GROUP_INCOMING_AVATARS = "show_group_incoming_avatars"
    const val GROUP_OUTGOING_AVATARS = "show_group_outgoing_avatars"

    var textScale by mutableFloatStateOf(1f)
        private set
    var showDatePills by mutableStateOf(true)
        private set
    var showDateLabelWeekday by mutableStateOf(false)
        private set
    var haptics by mutableStateOf(true)
        private set
    var chatBackground by mutableStateOf(ChatBackground.PLAIN)
        private set
    /** 0..100 percent of black laid over a background image. */
    var backgroundDim by mutableIntStateOf(30)
        private set
    var backgroundImagePath by mutableStateOf<String?>(null)
        private set
    internal var predictiveBackStyle by mutableStateOf(PredictiveBackStyle.DEFAULT)
        private set
    internal var profileForceTopEdge by mutableStateOf(false)
        private set
    internal var profileWhiteTopEdge by mutableStateOf(false)
        private set
    var animationLevel by mutableStateOf(AnimationLevel.FULL)
        private set
    /** "Align messages to the left": our own messages sit on the left like everyone's. */
    var alignStart by mutableStateOf(false)
        private set
    /** Contact avatar next to incoming messages in one-to-one chats. */
    var avatars11 by mutableStateOf(false)
        private set
    /** Our own avatar next to our messages. Off while [alignStart] is on. */
    var accountAvatars by mutableStateOf(false)
        private set
    var groupIncomingAvatars by mutableStateOf(true)
        private set
    var groupOutgoingAvatars by mutableStateOf(false)
        private set

    /** True when the rubber band / bubble size animations should run (level Full, or Automatic
     * on a device that is neither in battery saver nor has system animations switched off). */
    var fullEffects by mutableStateOf(true)
        private set
    /** Level Off (or Automatic with system animations disabled): also drop decorative springs. */
    var noMotion by mutableStateOf(false)
        private set

    private var appContext: Context? = null
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, _ -> load(p) }

    @JvmStatic
    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        val prefs = PreferenceManager.getDefaultSharedPreferences(app)
        // The old "Larger font" switch becomes the first notch of the new text size slider.
        if (!prefs.getBoolean("text_scale_migrated_v1", false)) {
            val edit = prefs.edit().putBoolean("text_scale_migrated_v1", true)
            if (prefs.getBoolean("large_font", false) && !prefs.contains(TEXT_SCALE)) {
                edit.putFloat(TEXT_SCALE, 1.15f)
            }
            edit.apply()
        }
        if (!prefs.contains(GROUP_OUTGOING_AVATARS)) {
            // Outgoing used to be one switch. When aligned left its preferred value
            // lived in a backup key while the old UI forced the real toggle off.
            val outgoingDefault = app.resources.getBoolean(eu.siacs.conversations.R.bool.show_avatars_accounts)
            val legacyOutgoing = prefs.getBoolean(AVATARS_ACCOUNTS, outgoingDefault)
            val outgoing = if (prefs.getBoolean(ALIGN_START, false)) {
                prefs.getBoolean("show_avatars_accounts_before_align", legacyOutgoing)
            } else legacyOutgoing
            prefs.edit()
                .putBoolean(AVATARS_ACCOUNTS, outgoing)
                .putBoolean(GROUP_OUTGOING_AVATARS, outgoing)
                .apply()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        load(prefs)
    }

    /** Re-evaluates the "Automatic" level (call when the app comes to the foreground). */
    fun refresh() {
        appContext?.let { load(PreferenceManager.getDefaultSharedPreferences(it)) }
    }

    private fun load(p: SharedPreferences) {
        textScale = p.getFloat(TEXT_SCALE, 1f).coerceIn(0.85f, 1.6f)
        showDatePills = p.getBoolean(DATE_PILLS, true)
        showDateLabelWeekday = p.getBoolean(DATE_LABEL_WEEKDAY, false)
        haptics = p.getBoolean(HAPTICS, true)
        chatBackground = ChatBackground.fromKey(p.getString(CHAT_BACKGROUND, null))
        backgroundDim = p.getInt(CHAT_BACKGROUND_DIM, 30).coerceIn(0, 80)
        backgroundImagePath = p.getString(CHAT_BACKGROUND_IMAGE, null)
        predictiveBackStyle = PredictiveBackStyle.fromKey(p.getString(PredictiveBackStyle.PREF_KEY, null))
        profileForceTopEdge = p.getBoolean(PROFILE_FORCE_TOP_EDGE, false)
        profileWhiteTopEdge = p.getBoolean(PROFILE_WHITE_TOP_EDGE, false)
        animationLevel = AnimationLevel.fromKey(p.getString(ANIMATION_LEVEL, null))
        val ctx = appContext
        val res = ctx?.resources
        alignStart = p.getBoolean(ALIGN_START, res?.getBoolean(eu.siacs.conversations.R.bool.align_start) ?: false)
        avatars11 = p.getBoolean(AVATARS_11, res?.getBoolean(eu.siacs.conversations.R.bool.show_avatars) ?: false)
        accountAvatars = p.getBoolean(AVATARS_ACCOUNTS,
            res?.getBoolean(eu.siacs.conversations.R.bool.show_avatars_accounts) ?: false)
        groupIncomingAvatars = p.getBoolean(GROUP_INCOMING_AVATARS, true)
        groupOutgoingAvatars = p.getBoolean(GROUP_OUTGOING_AVATARS, false)
        val systemOff = ctx != null && Settings.Global.getFloat(
            ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        val saver = ctx != null &&
            (ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
        fullEffects = when (animationLevel) {
            AnimationLevel.FULL -> true
            AnimationLevel.AUTOMATIC -> !systemOff && !saver
            else -> false
        }
        noMotion = animationLevel == AnimationLevel.OFF ||
            (animationLevel == AnimationLevel.AUTOMATIC && systemOff)
    }
}

/** The Compose haptic feedback, silenced when the user turned haptics off in Appearance. */
@Composable
fun rememberAppHaptics(): HapticFeedback {
    val real = LocalHapticFeedback.current
    return object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            if (AppearanceState.haptics) real.performHapticFeedback(hapticFeedbackType)
        }
    }
}
