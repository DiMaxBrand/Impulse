/*
 * Copyright (c) 2018, Daniel Gultsch All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without modification,
 * are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 * list of conditions and the following disclaimer.
 *
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 * this list of conditions and the following disclaimer in the documentation and/or
 * other materials provided with the distribution.
 *
 * 3. Neither the name of the copyright holder nor the names of its contributors
 * may be used to endorse or promote products derived from this software without
 * specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON
 * ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package eu.siacs.conversations.ui;

import static eu.siacs.conversations.ui.ConversationFragment.REQUEST_DECRYPT_PGP;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.widget.Toast;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.databinding.DataBindingUtil;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.common.collect.Iterables;
import de.gultsch.common.MiniUri;
import eu.siacs.conversations.Config;
import eu.siacs.conversations.R;
import eu.siacs.conversations.crypto.OmemoSetting;
import eu.siacs.conversations.databinding.ActivityConversationsBinding;
import eu.siacs.conversations.entities.Conversation;
import eu.siacs.conversations.services.XmppConnectionService;
import eu.siacs.conversations.ui.interfaces.OnBackendConnected;
import eu.siacs.conversations.ui.interfaces.OnConversationArchived;
import eu.siacs.conversations.ui.interfaces.OnConversationRead;
import eu.siacs.conversations.ui.interfaces.OnConversationSelected;
import eu.siacs.conversations.ui.interfaces.OnConversationsListItemUpdated;
import eu.siacs.conversations.ui.util.ActivityResult;
import eu.siacs.conversations.ui.util.ConversationMenuConfigurator;
import eu.siacs.conversations.ui.util.PendingItem;
import eu.siacs.conversations.update.UpdateCheckHelper;
import eu.siacs.conversations.utils.ExceptionHelper;
import eu.siacs.conversations.xmpp.OnUpdateBlocklist;
import java.util.Arrays;
import java.util.List;
import org.openintents.openpgp.util.OpenPgpApi;

public class ConversationsActivity extends QrCodeProcessingActivity
        implements OnConversationSelected,
                OnConversationArchived,
                OnConversationsListItemUpdated,
                OnConversationRead,
                XmppConnectionService.OnAccountUpdate,
                XmppConnectionService.OnConversationUpdate,
                XmppConnectionService.OnRosterUpdate,
                OnUpdateBlocklist,
                XmppConnectionService.OnShowErrorToast {

    public static final String ACTION_VIEW_CONVERSATION = "eu.siacs.conversations.action.VIEW";
    public static final String EXTRA_CONVERSATION = "conversationUuid";
    public static final String EXTRA_DOWNLOAD_UUID = "eu.siacs.conversations.download_uuid";
    // Distinct from EXTRA_DOWNLOAD_UUID above -- that one is legacy-fragment-only and triggers a
    // download action; this one just asks ConversationComposeFragment to scroll to and highlight
    // the given message (same mechanism a tapped reply card uses), with no download side effect.
    // Set by NotificationService when a notification represents a single specific message.
    public static final String EXTRA_MESSAGE_UUID = "eu.siacs.conversations.message_uuid";
    // Sent time of the message named by EXTRA_MESSAGE_UUID / EXTRA_REPLY_TO_UUID, so the chat can
    // load the right stretch of history when that message is older than what is in memory.
    public static final String EXTRA_MESSAGE_TIME = "eu.siacs.conversations.message_time";
    // Open the chat with a reply to this message already started.
    public static final String EXTRA_REPLY_TO_UUID = "eu.siacs.conversations.reply_to_uuid";
    public static final String EXTRA_AS_QUOTE = "eu.siacs.conversations.as_quote";
    public static final String EXTRA_NICK = "nick";
    public static final String EXTRA_IS_PRIVATE_MESSAGE = "pm";
    public static final String EXTRA_DO_NOT_APPEND = "do_not_append";
    public static final String EXTRA_POST_INIT_ACTION = "post_init_action";
    public static final String POST_ACTION_RECORD_VOICE = "record_voice";
    public static final String EXTRA_TYPE = "type";

    private static final List<String> VIEW_AND_SHARE_ACTIONS =
            Arrays.asList(
                    ACTION_VIEW_CONVERSATION, Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE);

    public static final int REQUEST_OPEN_MESSAGE = 0x9876;
    public static final int REQUEST_PLAY_PAUSE = 0x5432;

    // secondary fragment (when holding the conversation, must be initialized before refreshing the
    // overview fragment
    private static final @IdRes int[] FRAGMENT_ID_NOTIFICATION_ORDER = {
        R.id.secondary_fragment, R.id.main_fragment
    };

    // The interface style this activity was started in (see LiquidGlass).
    private InterfaceStyle appliedStyle;
    private final PendingItem<Intent> pendingViewIntent = new PendingItem<>();
    private final PendingItem<ActivityResult> postponedActivityResult = new PendingItem<>();
    private ActivityConversationsBinding binding;
    private boolean mActivityPaused = true;
    private boolean awaitingBatterySettings;

    private static boolean isViewOrShareIntent(Intent i) {
        Log.d(Config.LOGTAG, "action: " + (i == null ? null : i.getAction()));
        return i != null
                && VIEW_AND_SHARE_ACTIONS.contains(i.getAction())
                && i.hasExtra(EXTRA_CONVERSATION);
    }

    private static Intent createLauncherIntent(Context context) {
        final Intent intent = new Intent(context, ConversationsActivity.class);
        intent.setAction(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        return intent;
    }

    @Override
    protected void refreshUiReal() {
        for (@IdRes int id : FRAGMENT_ID_NOTIFICATION_ORDER) {
            refreshFragment(id);
        }
        refreshOverviewBehindChat();
    }

    private void refreshOverviewBehindChat() {
        final var manager = getSupportFragmentManager();
        if (!(manager.findFragmentById(R.id.main_fragment) instanceof ConversationComposeFragment)) {
            return;
        }
        for (final Fragment fragment : manager.getFragments()) {
            if (fragment.getId() == R.id.main_fragment
                    && fragment instanceof ConversationsOverviewFragment overview) {
                overview.refreshList();
                return;
            }
        }
    }

    @Override
    protected void onBackendConnected() {
        xmppConnectionService.getNotificationService().setIsInForeground(true);
        final Intent intent = pendingViewIntent.pop();
        if (intent != null) {
            if (processViewIntent(intent)) {
                if (binding.secondaryFragment != null) {
                    notifyFragmentOfBackendConnected(R.id.main_fragment);
                }
                return;
            }
        }
        for (@IdRes int id : FRAGMENT_ID_NOTIFICATION_ORDER) {
            notifyFragmentOfBackendConnected(id);
        }

        final ActivityResult activityResult = postponedActivityResult.pop();
        if (activityResult != null) {
            handleActivityResult(activityResult);
        }

        if (binding.secondaryFragment != null
                && ConversationComposeFragment.getConversation(this) == null) {
            final var conversation = ConversationsOverviewFragment.getSuggestion(this);
            openConversationOrCatch(conversation, null);
        }
        // Notification setup screen is not tied to any specific fragment — launch it regardless
        // of whether we're on the conversation list or inside a chat.
        if (maybeShowWelcome()) {
            return;
        }
        scheduleNotificationSetupIfNeeded();
        // One-off birthday greeting: October 15 for one account, or when the feature flag is on.
        BirthdayCelebration.maybeShow(this);
        // Once after the update that brought contact birthdays: "you can now set yours".
        BirthdayPromptDialogFragment.maybeShow(this);
        showDialogsIfMainIsOverview();
        postRingtoneOffer();
    }

    private boolean maybeShowWelcome() {
        if (!getIntent().getBooleanExtra("init", false)) return false;
        final var onboarding = new eu.siacs.conversations.utils.OnboardingPreferences(this);
        if (onboarding.hasCompletedWelcome()) return false;
        final var intent = new Intent(this, UnifiedOnboardingActivity.class);
        intent.putExtra("post_account", true);
        if (xmppConnectionService != null && !xmppConnectionService.getAccounts().isEmpty()) {
            intent.putExtra("jid", xmppConnectionService.getAccounts().get(0).getJid().asBareJid().toString());
        }
        getIntent().removeExtra("init");
        startActivity(intent);
        return true;
    }

    private void showDialogsIfMainIsOverview() {
        if (xmppConnectionService == null) {
            return;
        }
        final Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.main_fragment);
        if (fragment instanceof ConversationsOverviewFragment overview) {
            overview.refresh();
            if (ExceptionHelper.checkForCrash(this)) {
                return;
            }
            if (awaitingBatterySettings || openBatteryOptimizationDialogIfNeeded()) {
                return;
            }
            requestNotificationPermissionIfNeeded();
            UpdateCheckHelper.checkAfterOnboarding(this, this::maybeShowUpdateSheet);
        }
    }

    private static boolean channelHasNoSound(final android.app.NotificationChannel ch) {
        if (ch == null) return false;
        final android.net.Uri sound = ch.getSound();
        return sound == null || sound.equals(android.net.Uri.EMPTY) || sound.toString().isEmpty();
    }

    // A phone switched off a permission the call pop-up needs. The Compose dialog asks about
    // exactly the missing one (see CallPermissionDialogFragment).
    private void showCallPermissionDialog() {
        if (getSupportFragmentManager().isStateSaved()
                || getSupportFragmentManager().findFragmentByTag(CallPermissionDialogFragment.TAG)
                        != null) {
            return;
        }
        new CallPermissionDialogFragment()
                .show(getSupportFragmentManager(), CallPermissionDialogFragment.TAG);
    }

    private void scheduleNotificationSetupIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return;
        final eu.siacs.conversations.AppSettings appSettings =
                new eu.siacs.conversations.AppSettings(this);
        SetupSchedule.noteLaunch(this);
        if (appSettings.isNotificationSetupDone()) {
            // The one-time setup is done, but phones sometimes switch the call permissions off
            // again later. Ask about exactly the missing one, in a small dialog, at most once a
            // day -- and never again if the user chose "Don't remind me".
            final long dayMs = 24L * 60 * 60 * 1000;
            final long last = getPreferences().getLong("last_call_permission_nag", 0L);
            // Settings -> Notifications has the switch; the old per-activity flag from the first
            // version of the dialog is still honoured.
            if (androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
                            .getBoolean(CallPermissionDialogFragment.PREF_REMINDER, true)
                    && !getPreferences().getBoolean("call_permission_nag_disabled", false)
                    && CallPermissions.anyMissing(this)
                    && SetupSchedule.callReminderDue(this)
                    && System.currentTimeMillis() - last > dayMs) {
                getPreferences()
                        .edit()
                        .putLong("last_call_permission_nag", System.currentTimeMillis())
                        .apply();
                binding.getRoot()
                        .postDelayed(
                                () -> {
                                    if (isFinishing() || isDestroyed()
                                            || getSupportFragmentManager().findFragmentByTag(
                                                    IncomingRingtoneOffer.TAG) != null) return;
                                    if (!SetupSchedule.claim()) return;
                                    showCallPermissionDialog();
                                },
                                2000);
            }
            return;
        }
        // Not done yet: at the first chance, and again each day until it is (never several prompts at once).
        if (!SetupSchedule.notificationSetupDue(this)) return;
        binding.getRoot()
                .postDelayed(
                        () -> {
                            if (isFinishing() || isDestroyed()
                                    || getSupportFragmentManager().findFragmentByTag(
                                            IncomingRingtoneOffer.TAG) != null) return;
                            if (!SetupSchedule.claim()) return;
                            SetupSchedule.noteNotificationSetupShown(this);
                            startActivity(new Intent(this, NotificationSetupActivity.class));
                        },
                        2000);
    }

    private String getBatteryOptimizationPreferenceKey() {
        @SuppressLint("HardwareIds")
        String device = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
        return "show_battery_optimization" + (device == null ? "" : device);
    }

    private void setNeverAskForBatteryOptimizationsAgain() {
        getPreferences().edit().putBoolean(getBatteryOptimizationPreferenceKey(), false).apply();
    }

    private boolean openBatteryOptimizationDialogIfNeeded() {
        if (isOptimizingBattery()
                && getPreferences().getBoolean(getBatteryOptimizationPreferenceKey(), true)) {
            final MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
            builder.setTitle(R.string.battery_optimizations_enabled);
            builder.setMessage(
                    getString(
                            R.string.battery_optimizations_enabled_dialog,
                            getString(R.string.app_name)));
            builder.setPositiveButton(
                    R.string.next,
                    (dialog, which) -> {
                        final Intent intent =
                                new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                        final Uri uri = Uri.parse("package:" + getPackageName());
                        intent.setData(uri);
                        try {
                            awaitingBatterySettings = true;
                            startActivityForResult(intent, REQUEST_BATTERY_OP);
                        } catch (final ActivityNotFoundException e) {
                            awaitingBatterySettings = false;
                            Toast.makeText(
                                            this,
                                            R.string.device_does_not_support_battery_op,
                                            Toast.LENGTH_SHORT)
                                    .show();
                        }
                    });
            builder.setOnDismissListener(dialog -> {
                setNeverAskForBatteryOptimizationsAgain();
                if (!awaitingBatterySettings && !isFinishing() && !isDestroyed()) {
                    UpdateCheckHelper.checkAfterOnboarding(this, this::maybeShowUpdateSheet);
                }
            });
            final AlertDialog dialog = builder.create();
            dialog.setCanceledOnTouchOutside(false);
            dialog.show();
            return true;
        }
        return false;
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[] {Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_POST_NOTIFICATION);
        }
    }

    private void notifyFragmentOfBackendConnected(@IdRes int id) {
        final Fragment fragment = getSupportFragmentManager().findFragmentById(id);
        if (fragment instanceof OnBackendConnected callback) {
            callback.onBackendConnected();
        }
    }

    private void refreshFragment(@IdRes int id) {
        final Fragment fragment = getSupportFragmentManager().findFragmentById(id);
        if (fragment instanceof XmppFragment xmppFragment) {
            xmppFragment.refresh();
        }
    }

    private boolean processViewIntent(final Intent intent) {
        final String uuid = intent.getStringExtra(EXTRA_CONVERSATION);
        final Conversation conversation =
                uuid != null ? xmppConnectionService.findConversationByUuidReliable(uuid) : null;
        if (conversation == null) {
            Log.d(Config.LOGTAG, "unable to view conversation with uuid:" + uuid);
            return false;
        }
        if (binding.secondaryFragment == null) {
            executePendingTransactions(getSupportFragmentManager());
            final var main = getSupportFragmentManager().findFragmentById(R.id.main_fragment);
            if (main instanceof ConversationsOverviewFragment overview) {
                overview.refreshList();
            }
        }
        openConversation(conversation, intent.getExtras());
        return true;
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (grantResults.length > 0) {
            if (grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                switch (requestCode) {
                    case REQUEST_OPEN_MESSAGE:
                        refreshUiReal();
                        ConversationFragment.openPendingMessage(this);
                        break;
                    case REQUEST_PLAY_PAUSE:
                        ConversationFragment.startStopPending(this);
                        break;
                }
            }
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, final Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        ActivityResult activityResult = ActivityResult.of(requestCode, resultCode, data);
        if (xmppConnectionService != null) {
            handleActivityResult(activityResult);
        } else {
            this.postponedActivityResult.push(activityResult);
        }
    }

    private void handleActivityResult(final ActivityResult activityResult) {
        if (activityResult.resultCode == AppCompatActivity.RESULT_OK) {
            handlePositiveActivityResult(activityResult.requestCode, activityResult.data);
        } else {
            handleNegativeActivityResult(activityResult.requestCode);
        }
        if (activityResult.requestCode == REQUEST_BATTERY_OP) {
            awaitingBatterySettings = false;
            UpdateCheckHelper.checkAfterOnboarding(this, this::maybeShowUpdateSheet);
            // the result code is always 0 even when battery permission were granted
            requestNotificationPermissionIfNeeded();
            XmppConnectionService.toggleForegroundService(xmppConnectionService);
        }
    }

    private void handleNegativeActivityResult(int requestCode) {
        Conversation conversation = ConversationComposeFragment.getConversationReliable(this);
        switch (requestCode) {
            case REQUEST_DECRYPT_PGP:
                if (conversation == null) {
                    break;
                }
                conversation.getAccount().getPgpDecryptionService().giveUpCurrentDecryption();
                break;
            case REQUEST_BATTERY_OP:
                setNeverAskForBatteryOptimizationsAgain();
                break;
        }
    }

    private void handlePositiveActivityResult(int requestCode, final Intent data) {
        Conversation conversation = ConversationComposeFragment.getConversationReliable(this);
        if (conversation == null) {
            Log.d(Config.LOGTAG, "conversation not found");
            return;
        }
        switch (requestCode) {
            case REQUEST_DECRYPT_PGP:
                conversation.getAccount().getPgpDecryptionService().continueDecryption(data);
                break;
            case REQUEST_CHOOSE_PGP_ID:
                long id = data.getLongExtra(OpenPgpApi.EXTRA_SIGN_KEY_ID, 0);
                if (id != 0) {
                    conversation.getAccount().setPgpSignId(id);
                    announcePgp(conversation.getAccount(), null, null, onOpenPGPKeyPublished);
                } else {
                    choosePgpSignId(conversation.getAccount());
                }
                break;
            case REQUEST_ANNOUNCE_PGP:
                announcePgp(conversation.getAccount(), conversation, data, onOpenPGPKeyPublished);
                break;
        }
    }

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ConversationMenuConfigurator.reloadFeatures(this);
        OmemoSetting.load(this);
        this.appliedStyle = LiquidGlass.INSTANCE.style(this);
        this.binding = DataBindingUtil.setContentView(this, R.layout.activity_conversations);
        Activities.setStatusAndNavigationBarColors(this, binding.getRoot());
        ;
        this.getSupportFragmentManager()
                .addOnBackStackChangedListener(this::showDialogsIfMainIsOverview);
        this.getSupportFragmentManager().registerFragmentLifecycleCallbacks(
                new FragmentManager.FragmentLifecycleCallbacks() {
                    @Override
                    public void onFragmentDetached(
                            @NonNull FragmentManager manager, @NonNull Fragment fragment) {
                        if (fragment instanceof androidx.fragment.app.DialogFragment) {
                            postRingtoneOffer();
                        }
                    }
                }, false);
        this.initializeFragments();
        final Intent intent;
        if (savedInstanceState == null) {
            intent = getIntent();
        } else {
            intent = savedInstanceState.getParcelable("intent");
        }
        if (isViewOrShareIntent(intent)) {
            pendingViewIntent.push(intent);
            setIntent(createLauncherIntent(this));
        }
    }

    @Override
    public void onConversationSelected(Conversation conversation) {
        clearPendingViewIntent();
        if (ConversationComposeFragment.getConversation(this) == conversation) {
            Log.d(
                    Config.LOGTAG,
                    "ignore onConversationSelected() because conversation is already open");
            return;
        }
        openConversation(conversation, null);
    }

    public void clearPendingViewIntent() {
        if (pendingViewIntent.clear()) {
            Log.e(Config.LOGTAG, "cleared pending view intent");
        }
    }

    private void openConversation(@Nullable final Conversation conversation, final Bundle extras) {
        final var fragmentManager = getSupportFragmentManager();
        executePendingTransactions(fragmentManager);
        final boolean mainNeedsRefresh;
        if (binding.secondaryFragment != null) {
            fragmentManager.popBackStackImmediate();
            final var secondaryFragment = fragmentManager.findFragmentById(R.id.secondary_fragment);
            if (conversation == null) {
                if (secondaryFragment != null) {
                    Log.d(Config.LOGTAG, "not loading conversation. removing secondary");
                    final var transaction = fragmentManager.beginTransaction();
                    transaction.remove(secondaryFragment);
                    transaction.commitAllowingStateLoss();
                } else {
                    Log.d(Config.LOGTAG, "not loading conversation and secondary is already empty");
                }
            } else {
                final ConversationComposeFragment conversationFragment;
                if (secondaryFragment instanceof ConversationComposeFragment cf) {
                    conversationFragment = cf;
                    cf.reInit(conversation, extras == null ? new Bundle() : extras);
                } else {
                    final var cf = new ConversationComposeFragment();
                    FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
                    fragmentTransaction.replace(R.id.secondary_fragment, cf);
                    fragmentTransaction.runOnCommit(
                            () -> {
                                refreshFragment(R.id.main_fragment);
                            });
                    fragmentTransaction.commitAllowingStateLoss();
                    conversationFragment = cf;
                }
                conversationFragment.reInit(conversation, extras == null ? new Bundle() : extras);
            }
            mainNeedsRefresh = true;
        } else if (conversation != null) {
            mainNeedsRefresh = false;
            final Fragment mainFragment = fragmentManager.findFragmentById(R.id.main_fragment);
            final ConversationComposeFragment conversationFragment;
            if (mainFragment instanceof ConversationComposeFragment cf) {
                conversationFragment = cf;
            } else {
                conversationFragment = new ConversationComposeFragment();
                FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
                // Keep the overview view beneath the chat. Besides avoiding needless list
                // recreation, this gives predictive back a live destination that can fade in
                // under the returning conversation card as the finger moves.
                if (mainFragment != null) {
                    fragmentTransaction.add(R.id.main_fragment, conversationFragment);
                } else {
                    fragmentTransaction.replace(R.id.main_fragment, conversationFragment);
                }
                fragmentTransaction.addToBackStack(null);
                fragmentTransaction.commitAllowingStateLoss();
            }
            conversationFragment.reInit(conversation, extras == null ? new Bundle() : extras);
        } else {
            mainNeedsRefresh = false;
        }
        if (mainNeedsRefresh) {
            refreshFragment(R.id.main_fragment);
        }
    }

    public static boolean isTabletView(final Activity activity) {
        if (activity instanceof ConversationsActivity conversationsActivity) {
            return conversationsActivity.binding.secondaryFragment != null;
        } else {
            return false;
        }
    }

    private void openConversationOrCatch(
            @Nullable final Conversation conversation, final Bundle extras) {
        try {
            openConversation(conversation, extras);
        } catch (final IllegalStateException e) {
            Log.d(Config.LOGTAG, "could not open conversation", e);
        }
    }

    private static void executePendingTransactions(final FragmentManager fragmentManager) {
        try {
            fragmentManager.executePendingTransactions();
        } catch (final Exception e) {
            Log.e(Config.LOGTAG, "unable to execute pending fragment transactions");
        }
    }

    public boolean onXmppUriClicked(final MiniUri.Xmpp uri) {
        if (uri.isAddress() && xmppConnectionService != null && uri.asJid() != null) {
            // Your own address (your contact card, shared back to you): the accounts screen, at that account.
            final var address = uri.asJid().asBareJid();
            for (final var account : xmppConnectionService.getAccounts()) {
                if (account.getJid().asBareJid().equals(address)) {
                    final Intent hub = new Intent(this, AccountsHubActivity.class);
                    hub.putExtra(AccountsHubActivity.EXTRA_FOCUS_ACCOUNT, address.toString());
                    startActivity(hub);
                    return true;
                }
            }
        }
        if (uri.isAddress() && uri.getOmemoFingerprints().isEmpty()) {
            final Conversation conversation =
                    xmppConnectionService.findUniqueConversationByJid(uri);
            if (conversation != null) {
                openConversation(conversation, null);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onKeyDown(final int keyCode, final KeyEvent keyEvent) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && keyEvent.isCtrlPressed()) {
            final ConversationComposeFragment conversationFragment =
                    ConversationComposeFragment.get(this);
            if (conversationFragment != null && conversationFragment.onArrowUpCtrlPressed()) {
                return true;
            }
        }
        return super.onKeyDown(keyCode, keyEvent);
    }

    @Override
    public void onSaveInstanceState(@NonNull final Bundle savedInstanceState) {
        final Intent pendingIntent = pendingViewIntent.peek();
        savedInstanceState.putParcelable(
                "intent", pendingIntent != null ? pendingIntent : getIntent());
        super.onSaveInstanceState(savedInstanceState);
    }

    @Override
    protected void onNewIntent(@NonNull final Intent intent) {
        super.onNewIntent(intent);
        if (isViewOrShareIntent(intent)) {
            if (xmppConnectionService != null) {
                clearPendingViewIntent();
                processViewIntent(intent);
            } else {
                pendingViewIntent.push(intent);
            }
        }
        setIntent(createLauncherIntent(this));
    }

    @Override
    public void onPause() {
        this.mActivityPaused = true;
        eu.siacs.conversations.ui.glass.SystemBarKeeper.INSTANCE.detach(this);
        super.onPause();
    }

    @Override
    public void onResume() {
        super.onResume();
        this.mActivityPaused = false;
        // The style was changed in Settings while this screen waited behind it: start over, so
        // every
        // screen is drawn in the new one.
        if (LiquidGlass.INSTANCE.style(this) != this.appliedStyle) {
            recreate();
            return;
        }
        // Glass style: the screens run under the system bars, whose strips are kept drawn.
        if (LiquidGlass.INSTANCE.enabled(this)) {
            eu.siacs.conversations.ui.glass.SystemBarKeeper.INSTANCE.attach(this);
            eu.siacs.conversations.ui.glass.GlassEdgeToEdge.INSTANCE.apply(this, true);
        } else {
            eu.siacs.conversations.ui.glass.GlassEdgeToEdge.INSTANCE.apply(this, false);
        }
        // The immediate call below only ever reflects whatever a *previous* check already wrote
        // to prefs — checkOnLaunchIfEligible's own network fetch hasn't returned by the time it
        // returns, so a version detected by *this* check wouldn't show until some later resume
        // without the onChecked callback re-running the same logic once that fetch completes.
        if (!OnboardingSession.hasDeferredUpdateCheck(this)) {
            UpdateCheckHelper.checkOnLaunchIfEligible(this, this::maybeShowUpdateSheet);
        }
        // An install that was started before this launch has finished once the version differs: how
        // long it took goes into the "done in about" part of the next download's estimate.
        eu.siacs.conversations.update.UpdateTimingHistory.INSTANCE.markInstallDoneIfUpdated(this);
        if (!maybeShowUpdatedSheet()) {
            maybeShowUpdateSheet();
        }
        postRingtoneOffer();
    }

    private void postRingtoneOffer() {
        if (binding == null) return;
        binding.getRoot().post(() -> {
            if (!mActivityPaused && !isFinishing() && !isDestroyed()
                    && xmppConnectionService != null
                    && !xmppConnectionService.getAccounts().isEmpty()) {
                IncomingRingtoneOffer.maybeShow(this);
            }
        });
    }

    // "Impulse was updated!" on the first launch after an update. Returns true when it is (now)
    // showing, so the "update available" sheet doesn't pile on top of it.
    private boolean maybeShowUpdatedSheet() {
        if (isFinishing() || getSupportFragmentManager().isStateSaved()) return false;
        if (getSupportFragmentManager().findFragmentByTag(UpdatedSheetFragment.TAG) != null) {
            return true;
        }
        if (!UpdatedSheetFragment.shouldShow(this)) return false;
        new UpdatedSheetFragment().show(getSupportFragmentManager(), UpdatedSheetFragment.TAG);
        return true;
    }

    private void maybeShowUpdateSheet() {
        // The onChecked callback above can fire after this activity has left the resumed state
        // (backgrounded again before the network check finished) — unlike the immediate call
        // right after onResume(), which is always safely in a resumed state.
        if (isFinishing() || getSupportFragmentManager().isStateSaved()) return;
        if (getSupportFragmentManager().findFragmentByTag(IncomingRingtoneOffer.TAG) != null
                || !UpdateSheetFragment.shouldShow(this)) return;
        final var existing = getSupportFragmentManager().findFragmentByTag(UpdateSheetFragment.TAG);
        if (existing instanceof UpdateSheetFragment sheet) {
            // Already showing — this call is the async check's onChecked callback completing
            // *after* the sheet was shown from the synchronous call in onResume(), which can only
            // have read whatever a previous check wrote. Refresh it so a title/version this check
            // just wrote doesn't sit there stale until the sheet is torn down and recreated.
            sheet.refresh();
            return;
        }
        new UpdateSheetFragment().show(getSupportFragmentManager(), UpdateSheetFragment.TAG);
    }

    void openUpdateSheet() {
        final var fm = getSupportFragmentManager();
        if (fm.isStateSaved()) return;
        if (fm.findFragmentByTag(UpdateSheetFragment.TAG) != null) return;
        new UpdateSheetFragment().show(fm, UpdateSheetFragment.TAG);
    }

    private void initializeFragments() {
        final var fragmentManager = getSupportFragmentManager();
        final var fragments = fragmentManager.getFragments();
        final var optional =
                Iterables.tryFind(fragments, f -> f instanceof ConversationComposeFragment);
        final var existing = fragmentManager.findFragmentById(R.id.main_fragment);
        if (existing instanceof ConversationsOverviewFragment
                && binding.secondaryFragment == null
                && optional.isPresent()) {
            Log.d(Config.LOGTAG, "moving ConversationFragment from secondary to main");
            fragmentManager.popBackStackImmediate();
            final var remove = fragmentManager.beginTransaction();
            remove.remove(optional.get());
            remove.commitNow();
            final var transaction = fragmentManager.beginTransaction();
            transaction.replace(R.id.main_fragment, optional.get());
            transaction.addToBackStack(null);
            transaction.commitAllowingStateLoss();
            return;
        }
        if (existing != null && binding.secondaryFragment == null) {
            return;
        }
        final var transaction = fragmentManager.beginTransaction();
        transaction.replace(R.id.main_fragment, new ConversationsOverviewFragment());
        transaction.commitAllowingStateLoss();
    }

    @Override
    public void onConversationArchived(final Conversation conversation) {
        final var fragmentManager = getSupportFragmentManager();
        final Fragment mainFragment = fragmentManager.findFragmentById(R.id.main_fragment);
        if (mainFragment instanceof ConversationComposeFragment) {
            try {
                fragmentManager.popBackStack();
            } catch (final IllegalStateException e) {
                Log.w(
                        Config.LOGTAG,
                        "state loss while popping back state after archiving conversation",
                        e);
                // this usually means activity is no longer active; meaning on the next open we will
                // run through this again
            }
            return;
        }
        final Fragment secondaryFragment =
                fragmentManager.findFragmentById(R.id.secondary_fragment);
        if (secondaryFragment instanceof ConversationComposeFragment conversationFragment) {
            if (conversationFragment.getConversation() == conversation) {
                final var suggestion =
                        ConversationsOverviewFragment.getSuggestion(this, conversation);
                openConversation(suggestion, null);
            }
        }
    }

    @Override
    public void onConversationsListItemUpdated() {
        final var fragment = getSupportFragmentManager().findFragmentById(R.id.main_fragment);
        if (fragment instanceof ConversationsOverviewFragment overviewFragment) {
            overviewFragment.refresh();
        }
    }

    @Override
    public void switchToConversation(Conversation conversation) {
        Log.d(Config.LOGTAG, "override");
        openConversation(conversation, null);
    }

    @Override
    public void onConversationRead(Conversation conversation, String upToUuid) {
        if (!mActivityPaused && pendingViewIntent.peek() == null) {
            xmppConnectionService.sendReadMarker(conversation, upToUuid);
        } else {
            Log.d(Config.LOGTAG, "ignoring read callback. mActivityPaused=" + mActivityPaused);
        }
    }

    @Override
    public void onAccountUpdate() {
        this.refreshUi();
    }

    @Override
    public void onConversationUpdate() {
        this.refreshUi();
    }

    @Override
    public void onRosterUpdate() {
        this.refreshUi();
        // Another device of the account may just have shown up as set to silent.
        DeviceSilentSheetFragment.maybeShow(this);
    }

    @Override
    public void OnUpdateBlocklist(OnUpdateBlocklist.Status status) {
        this.refreshUi();
    }

    @Override
    public void onShowErrorToast(int resId) {
        runOnUiThread(() -> Toast.makeText(this, resId, Toast.LENGTH_SHORT).show());
    }
}
