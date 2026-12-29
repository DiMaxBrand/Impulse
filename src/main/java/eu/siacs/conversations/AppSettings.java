package eu.siacs.conversations;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Environment;
import androidx.annotation.BoolRes;
import androidx.annotation.IntegerRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.preference.PreferenceManager;
import com.google.common.base.Joiner;
import com.google.common.base.Splitter;
import com.google.common.base.Strings;
import com.google.common.collect.ImmutableSet;
import eu.siacs.conversations.entities.Reaction;
import eu.siacs.conversations.persistance.FileBackend;
import eu.siacs.conversations.services.QuickConversationsService;
import eu.siacs.conversations.ui.ConversationFragment;
import eu.siacs.conversations.ui.ReactionEmojisKt;
import eu.siacs.conversations.ui.util.SendButtonAction;
import eu.siacs.conversations.utils.Compatibility;
import eu.siacs.conversations.utils.Random;
import eu.siacs.conversations.xmpp.Jid;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public class AppSettings {

    public static final String KEEP_FOREGROUND_SERVICE = "enable_foreground_service";
    public static final String AWAY_WHEN_SCREEN_IS_OFF = "away_when_screen_off";
    public static final String AWAY_WHEN_APP_EXITED = "away_when_app_exited";
    public static final String DND_SYNC_SYSTEM = "dnd_on_silent_mode";
    public static final String DND_INCLUDE_SILENT_MODES = "treat_vibrate_as_silent";
    public static final String GRACE_PERIOD_LENGTH = "grace_period_length";
    public static final String MANUALLY_CHANGE_PRESENCE = "manually_change_presence";
    public static final String BLIND_TRUST_BEFORE_VERIFICATION = "btbv";
    public static final String AUTOMATIC_MESSAGE_DELETION = "automatic_message_deletion";
    public static final String BROADCAST_LAST_ACTIVITY = "last_activity";
    public static final String SEND_CHAT_STATES = "chat_states";
    public static final String ENTITY_TIME = "entity_time";
    public static final String THEME = "theme";
    public static final String DYNAMIC_COLORS = "dynamic_colors";
    public static final String ACCENT_SEED = "accent_seed";
    public static final String AUTO_RESEND_INTERVAL = "auto_resend_interval";
    public static final int DEFAULT_ACCENT_SEED = 0xFF1B9E34;
    public static final String SHOW_DYNAMIC_TAGS = "show_dynamic_tags";
    public static final String OMEMO = "omemo";
    public static final String ALLOW_SCREENSHOTS = "allow_screenshots";
    public static final String RINGTONE = "call_ringtone";
    public static final String CLASSIC_CALL_SOUNDS = "classic_call_sounds";
    public static final String CUSTOM_INCOMING_RINGTONE = "custom_incoming_ringtone";
    public static final String DISPLAY_ENTER_KEY = "display_enter_key";
    public static final String ENTER_IS_SEND = "enter_is_send";
    public static final String SCROLL_TO_BOTTOM = "scroll_to_bottom";

    public static final String READ_RECEIPTS = "confirm_messages";
    public static final String ALLOW_MESSAGE_CORRECTION = "allow_message_correction";

    public static final String TRUST_SYSTEM_CA_STORE = "trust_system_ca_store";
    public static final String REQUIRE_CHANNEL_BINDING = "channel_binding_required";
    public static final String REQUIRE_TLS_V1_3 = "require_tls_v1_3";
    public static final String NOTIFICATION_RINGTONE = "notification_ringtone";
    public static final String NOTIFICATION_HEADS_UP = "notification_headsup";
    public static final String NOTIFICATION_VIBRATE = "vibrate_on_notification";
    public static final String NOTIFICATION_LED = "led";
    public static final String SHOW_CONNECTION_OPTIONS = "show_connection_options";
    public static final String USE_TOR = "use_tor";
    public static final String USE_RELAYS = "use_relays";
    public static final String CHANNEL_DISCOVERY_METHOD = "channel_discovery_method";
    public static final String SEND_CRASH_REPORTS = "send_crash_reports";
    public static final String COLORFUL_CHAT_BUBBLES = "use_green_background";
    public static final String LARGE_FONT = "large_font";
    public static final String SHOW_AVATARS_11 = "show_avatars";
    public static final String SHOW_AVATARS_ACCOUNTS = "show_avatars_accounts";
    public static final String CALL_INTEGRATION = "call_integration";
    public static final String ALIGN_START = "align_start";
    public static final String BACKUP_LOCATION = "backup_location";
    public static final String AUTO_ACCEPT_FILE_SIZE = "auto_accept_file_size";
    public static final String AUTO_DOWNLOAD_WIFI = "auto_download_wifi";
    public static final String AUTO_DOWNLOAD_WIFI_FILE_SIZE = "auto_download_wifi_file_size";
    public static final String AUTO_DOWNLOAD_MOBILE = "auto_download_mobile";
    public static final String AUTO_DOWNLOAD_MOBILE_FILE_SIZE = "auto_download_mobile_file_size";
    public static final String VIDEO_COMPRESSION = "video_compression";
    public static final String PICTURE_COMPRESSION = "picture_compression";
    public static final String AUTO_SEND_RECORDING = "auto_send_recording";
    public static final String USE_SHARED_STORAGE = "use_shared_storage";
    public static final String QUICK_ACTION = "quick_action";
    public static final String WORKAROUND_CALL_SOUND = "workaround_call_sound";
    public static final String WORKAROUND_MESSAGE_SOUND = "workaround_message_sound";
    public static final String WORKAROUND_CALLS_ENABLED = "workaround_calls_enabled";
    public static final String WORKAROUND_MESSAGES_ENABLED = "workaround_messages_enabled";
    public static final String NOTIFICATION_SETUP_VERSION = "notification_setup_version";
    // Bump this to force the setup screen to re-run on existing installs.
    public static final int CURRENT_NOTIFICATION_SETUP_VERSION = 5;

    // Double-tap quick reaction: QUICK_REACTION_EMOJI is null until a choice has ever been made
    // (double-tap must still ask the first time regardless of QUICK_REACTION_REMEMBER's default).
    // QUICK_REACTION_REMEMBER off means "keep asking every time" -- not a separate "always ask"
    // toggle, just the inverse of remembering.
    public static final String QUICK_REACTION_EMOJI = "quick_reaction_emoji";
    public static final String QUICK_REACTION_REMEMBER = "quick_reaction_remember";
    public static final String QUICK_REACTION_CUSTOM_EMOJI = "quick_reaction_custom_emoji";

    // The add-reaction dialog's shortcut row: most-recently-used emoji, most recent first,
    // capped at MAX_RECENT_REACTION_EMOJIS. Falls back to Reaction.SUGGESTIONS until the user has
    // actually picked something, and stays seeded with it going forward (a pick just moves that
    // emoji to the front instead of replacing the whole fallback list).
    private static final String RECENT_REACTION_EMOJIS = "recent_reaction_emojis";
    private static final int MAX_RECENT_REACTION_EMOJIS = 6;

    private static final String LEGACY_AUTO_ACCEPT_FILE_SIZE = "524288";
    private static final String DEFAULT_AUTO_ACCEPT_FILE_SIZE = "5242880";
    private static final String LEGACY_VIDEO_COMPRESSION = "480";
    private static final String DEFAULT_VIDEO_COMPRESSION = "1080";
    private static final String LEGACY_PICTURE_COMPRESSION = "auto";
    private static final String DEFAULT_PICTURE_COMPRESSION = "never";

    private static final String ACCEPT_INVITES_FROM_STRANGERS = "accept_invites_from_strangers";
    private static final String NOTIFICATIONS_FROM_STRANGERS = "notifications_from_strangers";
    private static final String INSTALLATION_ID = "im.conversations.android.install_id";

    private static final String EXTERNAL_STORAGE_AUTHORITY =
            "com.android.externalstorage.documents";

    public static final Set<Jid> SECURE_DOMAINS;

    static {
        final var builder = new ImmutableSet.Builder<Jid>();
        if (Objects.nonNull(Config.MAGIC_CREATE_DOMAIN)) {
            builder.add(Jid.ofDomain(Config.MAGIC_CREATE_DOMAIN));
        }
        if (Objects.nonNull(Config.QUICKSY_DOMAIN)) {
            builder.add(Config.QUICKSY_DOMAIN);
        }
        SECURE_DOMAINS = builder.build();
    }

    private final Context context;

    public AppSettings(final Context context) {
        this.context = context;
    }

    public boolean useExperimentalCallSounds() {
        return !getBooleanPreference(CLASSIC_CALL_SOUNDS, false);
    }

    public boolean useCustomIncomingRingtone(final boolean hasCustomRingtone) {
        return getBooleanPreference(CUSTOM_INCOMING_RINGTONE, hasCustomRingtone);
    }

    public void setUseCustomIncomingRingtone(final boolean useCustom) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putBoolean(CUSTOM_INCOMING_RINGTONE, useCustom).apply();
    }

    public boolean useCalmCallRingtone() {
        return "calm".equals(PreferenceManager.getDefaultSharedPreferences(context)
                .getString("experimental_call_ringtone", "bright"));
    }

    public Uri getRingtone() {
        final var incomingCallRingtone =
                getStringPreference(RINGTONE, R.string.incoming_call_ringtone);
        return Strings.isNullOrEmpty(incomingCallRingtone) ? null : Uri.parse(incomingCallRingtone);
    }

    public void setRingtone(final Uri uri) {
        final SharedPreferences sharedPreferences =
                PreferenceManager.getDefaultSharedPreferences(context);
        sharedPreferences.edit().putString(RINGTONE, uri == null ? null : uri.toString()).apply();
    }

    public Uri getNotificationTone() {
        final var tone = getStringPreference(NOTIFICATION_RINGTONE, R.string.notification_ringtone);
        return Strings.isNullOrEmpty(tone) ? null : Uri.parse(tone);
    }

    public void setNotificationTone(final Uri uri) {
        final SharedPreferences sharedPreferences =
                PreferenceManager.getDefaultSharedPreferences(context);
        sharedPreferences
                .edit()
                .putString(NOTIFICATION_RINGTONE, uri == null ? null : uri.toString())
                .apply();
    }

    public boolean isBTBVEnabled() {
        return getBooleanPreference(BLIND_TRUST_BEFORE_VERIFICATION, R.bool.btbv);
    }

    public boolean isTrustSystemCAStore() {
        return getBooleanPreference(TRUST_SYSTEM_CA_STORE, R.bool.trust_system_ca_store);
    }

    public boolean isAllowScreenshots() {
        return getBooleanPreference(ALLOW_SCREENSHOTS, R.bool.allow_screenshots);
    }

    public boolean isColorfulChatBubbles() {
        return getBooleanPreference(COLORFUL_CHAT_BUBBLES, R.bool.use_green_background);
    }

    public boolean isLargeFont() {
        return getBooleanPreference(LARGE_FONT, R.bool.large_font);
    }

    public boolean isShowAvatars11() {
        return getBooleanPreference(SHOW_AVATARS_11, R.bool.show_avatars);
    }

    public boolean isShowAvatarsAccounts() {
        return getBooleanPreference(SHOW_AVATARS_ACCOUNTS, R.bool.show_avatars_accounts);
    }

    public boolean isShowGroupIncomingAvatars() {
        return getBooleanPreference(eu.siacs.conversations.ui.AppearanceState.GROUP_INCOMING_AVATARS, true);
    }

    public boolean isShowGroupOutgoingAvatars() {
        return getBooleanPreference(eu.siacs.conversations.ui.AppearanceState.GROUP_OUTGOING_AVATARS, false);
    }

    public boolean isAutoSendRecording() {
        return getBooleanPreference(AUTO_SEND_RECORDING, R.bool.auto_send_recording);
    }

    public boolean isCallIntegration() {
        return getBooleanPreference(CALL_INTEGRATION, R.bool.call_integration);
    }

    public boolean isAlignStart() {
        return getBooleanPreference(ALIGN_START, R.bool.align_start);
    }

    public boolean isReadReceipts() {
        return getBooleanPreference(READ_RECEIPTS, R.bool.confirm_messages);
    }

    public boolean isAllowMessageCorrection() {
        return getBooleanPreference(ALLOW_MESSAGE_CORRECTION, R.bool.allow_message_correction);
    }

    public boolean isBroadcastLastActivity() {
        return getBooleanPreference(BROADCAST_LAST_ACTIVITY, R.bool.last_activity);
    }

    public boolean isUserManagedAvailability() {
        // Temporarily disabled — the toggle is commented out in preferences_availability.xml and
        // existing users get migrated back to automatic (see migratePreferences()), but this is
        // the single point every caller actually goes through, so it's forced here too rather
        // than relying solely on the UI being hidden and the one-time migration having run.
        return false;
    }

    public boolean isAutomaticAvailability() {
        return !isUserManagedAvailability();
    }

    public boolean isDndSyncSystem() {
        return getBooleanPreference(AppSettings.DND_SYNC_SYSTEM, R.bool.dnd_sync_system);
    }

    public boolean isDndIncludeSilentMode() {
        return getBooleanPreference(
                AppSettings.DND_INCLUDE_SILENT_MODES, R.bool.dnd_include_silent_modes);
    }

    public boolean isAwayWhenScreenLocked() {
        return getBooleanPreference(
                AppSettings.AWAY_WHEN_SCREEN_IS_OFF, R.bool.away_when_screen_off);
    }

    public boolean isAwayWhenAppExited() {
        return getBooleanPreference(AppSettings.AWAY_WHEN_APP_EXITED, R.bool.away_when_app_exited);
    }

    public boolean isUseSharedStorage() {
        return getBooleanPreference(USE_SHARED_STORAGE, R.bool.use_shared_storage);
    }

    public String getPictureCompression() {
        return getStringPreference(PICTURE_COMPRESSION, R.string.picture_compression);
    }

    public String getThemeSetting() {
        return getStringPreference(THEME, R.string.theme);
    }

    public boolean isUseTor() {
        return QuickConversationsService.isConversations()
                && getBooleanPreference(USE_TOR, R.bool.use_tor);
    }

    public boolean isUseRelays() {
        return getBooleanPreference(USE_RELAYS, R.bool.use_relays);
    }

    public boolean isSendChatStates() {
        return getBooleanPreference(SEND_CHAT_STATES, R.bool.chat_states);
    }

    public boolean isEntityTime() {
        return getBooleanPreference(ENTITY_TIME, R.bool.entity_time);
    }

    public boolean isExtendedConnectionOptions() {
        return QuickConversationsService.isConversations()
                && getBooleanPreference(
                        AppSettings.SHOW_CONNECTION_OPTIONS, R.bool.show_connection_options);
    }

    public boolean isAcceptInvitesFromStrangers() {
        return getBooleanPreference(
                ACCEPT_INVITES_FROM_STRANGERS, R.bool.accept_invites_from_strangers);
    }

    public boolean isNotificationsFromStrangers() {
        return getBooleanPreference(
                NOTIFICATIONS_FROM_STRANGERS, R.bool.notifications_from_strangers);
    }

    public boolean isKeepForegroundService() {
        return Compatibility.twentySix()
                || getBooleanPreference(KEEP_FOREGROUND_SERVICE, R.bool.enable_foreground_service);
    }

    public boolean isDynamicColorsDesired() {
        return getBooleanPreference(AppSettings.DYNAMIC_COLORS, R.bool.dynamic_colors);
    }

    /** Minutes between automatic resends of failed messages; 0 = off. */
    public long getAutoResendIntervalMinutes() {
        final String value =
                PreferenceManager.getDefaultSharedPreferences(context)
                        .getString(AUTO_RESEND_INTERVAL, "5");
        try {
            return Math.max(0, Long.parseLong(value));
        } catch (final NumberFormatException e) {
            return 5;
        }
    }

    public int getAccentSeed() {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getInt(ACCENT_SEED, DEFAULT_ACCENT_SEED);
    }

    public int getDesiredNightMode() {
        final var theme = getStringPreference(THEME, R.string.theme);
        return getDesiredNightMode(theme);
    }

    public static int getDesiredNightMode(final String theme) {
        if ("automatic".equals(theme)) {
            return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        } else if ("light".equals(theme)) {
            return AppCompatDelegate.MODE_NIGHT_NO;
        } else {
            return AppCompatDelegate.MODE_NIGHT_YES;
        }
    }

    private String getStringPreference(@NonNull final String name, @StringRes final int res) {
        final SharedPreferences sharedPreferences =
                PreferenceManager.getDefaultSharedPreferences(context);
        return sharedPreferences.getString(name, context.getResources().getString(res));
    }

    private boolean getBooleanPreference(@NonNull final String name, @BoolRes final int res) {
        final SharedPreferences sharedPreferences =
                PreferenceManager.getDefaultSharedPreferences(context);
        return sharedPreferences.getBoolean(name, context.getResources().getBoolean(res));
    }

    private boolean getBooleanPreference(@NonNull final String name, final boolean defaultValue) {
        final SharedPreferences sharedPreferences =
                PreferenceManager.getDefaultSharedPreferences(context);
        return sharedPreferences.getBoolean(name, defaultValue);
    }

    private long getLongPreference(final String name, @IntegerRes final int res) {
        final long defaultValue = context.getResources().getInteger(res);
        final SharedPreferences sharedPreferences =
                PreferenceManager.getDefaultSharedPreferences(context);
        try {
            return Long.parseLong(sharedPreferences.getString(name, String.valueOf(defaultValue)));
        } catch (final NumberFormatException e) {
            return defaultValue;
        }
    }

    private long getLongPreference(final String name, final long defaultValue) {
        final SharedPreferences sharedPreferences =
                PreferenceManager.getDefaultSharedPreferences(context);
        try {
            return Long.parseLong(sharedPreferences.getString(name, String.valueOf(defaultValue)));
        } catch (final NumberFormatException e) {
            return defaultValue;
        }
    }

    public Duration getGracePeriodLength() {
        final var length = getLongPreference(GRACE_PERIOD_LENGTH, R.integer.grace_period);
        return Duration.ofSeconds(Math.max(length, 0));
    }

    public String getOmemo() {
        return getStringPreference(OMEMO, R.string.omemo_setting_default);
    }

    public Uri getBackupLocation() {
        final SharedPreferences sharedPreferences =
                PreferenceManager.getDefaultSharedPreferences(context);
        final String location = sharedPreferences.getString(BACKUP_LOCATION, null);
        if (Strings.isNullOrEmpty(location)) {
            final var directory = FileBackend.getBackupDirectory(context);
            return Uri.fromFile(directory);
        }
        return Uri.parse(location);
    }

    public String getBackupLocationAsPath() {
        return asPath(getBackupLocation());
    }

    public static String asPath(final Uri uri) {
        final var scheme = uri.getScheme();
        final var path = uri.getPath();
        if (path == null) {
            return uri.toString();
        }
        if ("file".equalsIgnoreCase(scheme)) {
            return path;
        } else if ("content".equalsIgnoreCase(scheme)) {
            if (EXTERNAL_STORAGE_AUTHORITY.equalsIgnoreCase(uri.getAuthority())) {
                final var parts = Splitter.on(':').limit(2).splitToList(path);
                if (parts.size() == 2 && "/tree/primary".equals(parts.get(0))) {
                    return Joiner.on('/')
                            .join(Environment.getExternalStorageDirectory(), parts.get(1));
                }
            }
        }
        return uri.toString();
    }

    public void setBackupLocation(final Uri uri) {
        final SharedPreferences sharedPreferences =
                PreferenceManager.getDefaultSharedPreferences(context);
        sharedPreferences
                .edit()
                .putString(BACKUP_LOCATION, uri == null ? "" : uri.toString())
                .apply();
    }

    public boolean isSendCrashReports() {
        return getBooleanPreference(SEND_CRASH_REPORTS, R.bool.send_crash_reports);
    }

    public boolean isDisplayEnterKey() {
        return getBooleanPreference(DISPLAY_ENTER_KEY, R.bool.display_enter_key);
    }

    public boolean isEnterSend() {
        return getBooleanPreference(ENTER_IS_SEND, R.bool.enter_is_send);
    }

    public boolean isScrollToBottom() {
        return getBooleanPreference(SCROLL_TO_BOTTOM, R.bool.scroll_to_bottom);
    }

    public void setSendCrashReports(boolean value) {
        final SharedPreferences sharedPreferences =
                PreferenceManager.getDefaultSharedPreferences(context);
        sharedPreferences.edit().putBoolean(SEND_CRASH_REPORTS, value).apply();
    }

    public boolean isRequireChannelBinding() {
        return getBooleanPreference(REQUIRE_CHANNEL_BINDING, R.bool.require_channel_binding);
    }

    public boolean isRequireTlsV13() {
        return getBooleanPreference(REQUIRE_TLS_V1_3, R.bool.require_tls_v1_3);
    }

    public synchronized long getInstallationId() {
        final var sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        final long existing = sharedPreferences.getLong(INSTALLATION_ID, 0);
        if (existing != 0) {
            return existing;
        }
        final var installationId = Random.SECURE_RANDOM.nextLong();
        sharedPreferences.edit().putLong(INSTALLATION_ID, installationId).apply();
        return installationId;
    }

    public Optional<Long> getAutoAcceptFileSize() {
        final var connectivityManager = context.getSystemService(ConnectivityManager.class);
        final boolean metered = connectivityManager == null
                || Compatibility.isActiveNetworkMetered(connectivityManager);
        final boolean enabled = getBooleanPreference(
                metered ? AUTO_DOWNLOAD_MOBILE : AUTO_DOWNLOAD_WIFI, true);
        if (!enabled) return Optional.empty();
        final String key = metered ? AUTO_DOWNLOAD_MOBILE_FILE_SIZE : AUTO_DOWNLOAD_WIFI_FILE_SIZE;
        final long defaultSize = metered ? 5L * 1024 * 1024 : 50L * 1024 * 1024;
        final long autoAcceptFileSize = getLongPreference(key, defaultSize);
        return autoAcceptFileSize <= 0 ? Optional.empty() : Optional.of(autoAcceptFileSize);
    }

    public String getVideoCompression() {
        return getStringPreference(VIDEO_COMPRESSION, R.string.video_compression);
    }

    public SendButtonAction getQuickAction() {
        final var setting = getStringPreference(QUICK_ACTION, R.string.quick_action);
        if (Strings.isNullOrEmpty(setting) || "none".equals(setting)) {
            return SendButtonAction.TEXT;
        }
        final String asString;
        if ("recent".equals(setting)) {
            asString =
                    getStringPreference(
                            ConversationFragment.RECENTLY_USED_QUICK_ACTION, R.string.quick_action);
        } else {
            asString = setting;
        }
        try {
            return SendButtonAction.valueOf(asString);
        } catch (final IllegalArgumentException e) {
            return getDefaultQuickAction();
        }
    }

    private SendButtonAction getDefaultQuickAction() {
        return SendButtonAction.valueOf(context.getString(R.string.quick_action));
    }

    public Optional<Duration> getAutomaticMessageDeletion() {
        final var value =
                getLongPreference(AUTOMATIC_MESSAGE_DELETION, R.integer.automatic_message_deletion);
        if (value <= 0) {
            return Optional.empty();
        }
        return Optional.of(Duration.ofSeconds(value));
    }

    public Optional<Instant> getAutomaticMessageDeletionInstant() {
        return getAutomaticMessageDeletion().map(duration -> Instant.now().minus(duration));
    }

    public boolean isCompressVideo() {
        return Arrays.asList("1080", "720", "480", "360").contains(getVideoCompression());
    }

    public synchronized void resetInstallationId() {
        final var installationId = Random.SECURE_RANDOM.nextLong();
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putLong(INSTALLATION_ID, installationId)
                .apply();
    }

    /**
     * One-time preference migrations keyed by an integer version stored in SharedPreferences. Call
     * once from Application.onCreate() so it runs on every app start but each migration block
     * executes only once.
     */
    public static void migratePreferences(final Context context) {
        final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        final int version = prefs.getInt("pref_migration_version", 0);
        if (version < 1) {
            // Migration 1: enable availability settings that were previously off by default.
            prefs.edit()
                    .putBoolean(AWAY_WHEN_SCREEN_IS_OFF, true)
                    .putBoolean(DND_SYNC_SYSTEM, true)
                    .putBoolean(DND_INCLUDE_SILENT_MODES, true)
                    .putInt("pref_migration_version", 1)
                    .apply();
        }
        if (!prefs.getBoolean("dynamic_colors_default_migrated_v1", false)) {
            // Dynamic colours are now on by default for everybody, including existing installs.
            prefs.edit()
                    .putBoolean(DYNAMIC_COLORS, true)
                    .putBoolean("dynamic_colors_default_migrated_v1", true)
                    .apply();
        }
        if (!prefs.getBoolean("pref_migrated_use_shared_storage", false)) {
            prefs.edit()
                    .putBoolean(USE_SHARED_STORAGE, true)
                    .putBoolean("pref_migrated_use_shared_storage", true)
                    .apply();
        }

        if (version < 2) {
            // Migration 2: enable auto save to gallery for existing users.
            prefs.edit()
                    .putBoolean(USE_SHARED_STORAGE, true)
                    .putInt("pref_migration_version", 2)
                    .apply();
        }

        if (!prefs.getBoolean("pref_migrated_auto_accept_filesize", false)) {
            final SharedPreferences.Editor editor = prefs.edit();
            if (LEGACY_AUTO_ACCEPT_FILE_SIZE.equals(prefs.getString(AUTO_ACCEPT_FILE_SIZE, null))) {
                editor.putString(AUTO_ACCEPT_FILE_SIZE, DEFAULT_AUTO_ACCEPT_FILE_SIZE);
            }
            editor.putBoolean("pref_migrated_auto_accept_filesize", true).apply();
        }

        if (!prefs.getBoolean("pref_migrated_video_compression", false)) {
            final SharedPreferences.Editor editor = prefs.edit();
            if (LEGACY_VIDEO_COMPRESSION.equals(prefs.getString(VIDEO_COMPRESSION, null))) {
                editor.putString(VIDEO_COMPRESSION, DEFAULT_VIDEO_COMPRESSION);
            }
            editor.putBoolean("pref_migrated_video_compression", true).apply();
        }

        if (!prefs.getBoolean("pref_migrated_picture_compression", false)) {
            final SharedPreferences.Editor editor = prefs.edit();
            if (LEGACY_PICTURE_COMPRESSION.equals(prefs.getString(PICTURE_COMPRESSION, null))) {
                editor.putString(PICTURE_COMPRESSION, DEFAULT_PICTURE_COMPRESSION);
            }
            editor.putBoolean("pref_migrated_picture_compression", true).apply();
        }

        if (!prefs.getBoolean("pref_migrated_disable_manual_availability", false)) {
            // Manual availability is being disabled (see isUserManagedAvailability()) — anyone
            // who already had it toggled on gets switched back to automatic.
            prefs.edit()
                    .putBoolean(MANUALLY_CHANGE_PRESENCE, false)
                    .putBoolean("pref_migrated_disable_manual_availability", true)
                    .apply();
        }

        if (!prefs.getBoolean("pref_migrated_use_shared_storage", false)) {
            // "Automatically save to gallery" is switching to on-by-default — a one-time flip for
            // anyone who already has the old (off) default persisted, same reasoning as
            // last_activity_default below: R.bool.use_shared_storage only helps fresh installs,
            // since the preference screen persists the shown default the first time it's opened.
            prefs.edit()
                    .putBoolean(USE_SHARED_STORAGE, true)
                    .putBoolean("pref_migrated_use_shared_storage", true)
                    .apply();
        }

        if (!prefs.getBoolean("pref_migrated_last_activity_default", false)) {
            // "Show last seen" is switching to on-by-default — a one-time flip for anyone who
            // already has the old (off) default persisted, not just a new default for fresh
            // installs (the preference screen persists the shown default the first time it's
            // opened, so simply changing R.bool.last_activity doesn't retroactively help anyone
            // who's already visited Settings > Privacy).
            prefs.edit()
                    .putBoolean(BROADCAST_LAST_ACTIVITY, true)
                    .putBoolean("pref_migrated_last_activity_default", true)
                    .apply();
        }

        if (!prefs.getBoolean("pref_migrated_reset_crash_reports", false)) {
            // The crash/error report dialogs' old negative button permanently disabled reporting
            // in one tap ("Never ask again") — easy to hit by accident, given the whole reason it
            // was removed in favor of a plain dismiss ("Not now"). Anyone who already tripped that
            // gets one fresh chance here; if they still want it off, that's now a deliberate
            // Settings toggle instead of a dialog button.
            prefs.edit()
                    .putBoolean(SEND_CRASH_REPORTS, true)
                    .putBoolean("pref_migrated_reset_crash_reports", true)
                    .apply();
        }
    }

    public boolean isWorkaroundCallsEnabled() {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(WORKAROUND_CALLS_ENABLED, false);
    }

    public void setWorkaroundCallsEnabled(final boolean enabled) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putBoolean(WORKAROUND_CALLS_ENABLED, enabled)
                .apply();
    }

    public boolean isWorkaroundMessagesEnabled() {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(WORKAROUND_MESSAGES_ENABLED, false);
    }

    public void setWorkaroundMessagesEnabled(final boolean enabled) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putBoolean(WORKAROUND_MESSAGES_ENABLED, enabled)
                .apply();
    }

    public Uri getWorkaroundCallSound() {
        final var s =
                PreferenceManager.getDefaultSharedPreferences(context)
                        .getString(WORKAROUND_CALL_SOUND, null);
        return s == null ? null : android.net.Uri.parse(s);
    }

    public void setWorkaroundCallSound(final Uri uri) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putString(WORKAROUND_CALL_SOUND, uri == null ? null : uri.toString())
                .apply();
    }

    public Uri getWorkaroundMessageSound() {
        final var s =
                PreferenceManager.getDefaultSharedPreferences(context)
                        .getString(WORKAROUND_MESSAGE_SOUND, null);
        return s == null ? null : android.net.Uri.parse(s);
    }

    public void setWorkaroundMessageSound(final Uri uri) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putString(WORKAROUND_MESSAGE_SOUND, uri == null ? null : uri.toString())
                .apply();
    }

    public boolean isNotificationSetupDone() {
        return PreferenceManager.getDefaultSharedPreferences(context)
                        .getInt(NOTIFICATION_SETUP_VERSION, 0)
                >= CURRENT_NOTIFICATION_SETUP_VERSION;
    }

    public void setNotificationSetupDone() {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putInt(NOTIFICATION_SETUP_VERSION, CURRENT_NOTIFICATION_SETUP_VERSION)
                .putLong("setup_notification_done_at", System.currentTimeMillis())
                .apply();
    }

    /**
     * Null until a choice has ever been saved -- double-tap should still ask the first time
     * regardless of {@link #isQuickReactionRemember()}'s default. Normally a single emoji, but the
     * custom third slot (see {@link #getQuickReactionCustomEmojis()}) can hold several -- typing
     * more than one emoji into that slot's keyboard entry means double-tap applies all of them at
     * once, not just the last one.
     */
    public List<String> getQuickReactionEmojis() {
        final String stored =
                PreferenceManager.getDefaultSharedPreferences(context)
                        .getString(QUICK_REACTION_EMOJI, null);
        if (Strings.isNullOrEmpty(stored)) {
            return null;
        }
        return Splitter.on(',').omitEmptyStrings().splitToList(stored);
    }

    public boolean isQuickReactionRemember() {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(QUICK_REACTION_REMEMBER, true);
    }

    public void setQuickReaction(final List<String> emojis, final boolean remember) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putString(QUICK_REACTION_EMOJI, Joiner.on(',').join(emojis))
                .putBoolean(QUICK_REACTION_REMEMBER, remember)
                .apply();
    }

    /**
     * The optional custom third quick-reaction slot, alongside the always-present heart/thumbs-up
     * ones -- empty until the user picks one via the "..." full picker or types one (or several)
     * via the keyboard entry, in either the Settings entry or the double-tap dialog (both edit the
     * same persisted slot). Picking/typing again replaces it rather than adding a fourth slot.
     */
    public List<String> getQuickReactionCustomEmojis() {
        final String stored =
                PreferenceManager.getDefaultSharedPreferences(context)
                        .getString(QUICK_REACTION_CUSTOM_EMOJI, null);
        if (Strings.isNullOrEmpty(stored)) {
            return Collections.emptyList();
        }
        return Splitter.on(',').omitEmptyStrings().splitToList(stored);
    }

    public void setQuickReactionCustomEmojis(final List<String> emojis) {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putString(QUICK_REACTION_CUSTOM_EMOJI, Joiner.on(',').join(emojis))
                .apply();
    }

    /**
     * The add-reaction dialog's shortcut row, most-recently-used first. {@link
     * Reaction#SUGGESTIONS} until the user has actually picked something from (or typed into) the
     * dialog.
     */
    public List<String> getRecentReactionEmojis() {
        final String stored =
                PreferenceManager.getDefaultSharedPreferences(context)
                        .getString(RECENT_REACTION_EMOJIS, null);
        if (Strings.isNullOrEmpty(stored)) {
            return Reaction.SUGGESTIONS;
        }
        return Splitter.on(',').omitEmptyStrings().splitToList(stored);
    }

    /**
     * Moves {@code emoji} to the front of the recent list (adding it if new), capped at {@link
     * #MAX_RECENT_REACTION_EMOJIS}. Compares by {@link ReactionEmojisKt#stripSkinTone(String)}
     * rather than the exact string, so picking a different skin tone of something already in the
     * list moves/updates that same slot instead of adding a second one -- multiple tones of the
     * same emoji cluttering the history was a real bug, not a hardcoded-per-emoji edge case to
     * special-case (this covers whichever emoji actually have tone variants, same as the rest of
     * the reaction-variant logic in ReactionEmojis.kt).
     */
    public void recordReactionEmojiUsed(final String emoji) {
        final String emojiBase = ReactionEmojisKt.stripSkinTone(emoji);
        final List<String> updated = new ArrayList<>();
        updated.add(emoji);
        for (final String existing : getRecentReactionEmojis()) {
            final String existingBase = ReactionEmojisKt.stripSkinTone(existing);
            if (!existingBase.equals(emojiBase) && updated.size() < MAX_RECENT_REACTION_EMOJIS) {
                updated.add(existing);
            }
        }
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putString(RECENT_REACTION_EMOJIS, Joiner.on(',').join(updated))
                .apply();
    }
}
