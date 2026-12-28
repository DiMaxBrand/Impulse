package eu.siacs.conversations.ui;

import static eu.siacs.conversations.utils.StringUtils.changed;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.View.OnClickListener;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.common.base.Strings;
import com.google.common.collect.ImmutableMap;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import de.gultsch.common.Linkify;
import de.gultsch.common.MiniUri;
import eu.siacs.conversations.Config;
import eu.siacs.conversations.R;
import eu.siacs.conversations.databinding.ActivityMucDetailsBinding;
import eu.siacs.conversations.entities.Conversation;
import eu.siacs.conversations.entities.Conversational;
import eu.siacs.conversations.entities.MucOptions;
import eu.siacs.conversations.entities.MucOptions.User;
import eu.siacs.conversations.entities.Account;
import eu.siacs.conversations.services.XmppConnectionService;
import eu.siacs.conversations.services.XmppConnectionService.OnConversationUpdate;
import eu.siacs.conversations.services.XmppConnectionService.OnMucRosterUpdate;
import eu.siacs.conversations.ui.adapter.MediaAdapter;
import eu.siacs.conversations.ui.adapter.UserAdapter;
import eu.siacs.conversations.ui.adapter.UserPreviewAdapter;
import eu.siacs.conversations.ui.interfaces.OnMediaLoaded;
import eu.siacs.conversations.ui.text.FixedURLSpan;
import eu.siacs.conversations.ui.util.Attachment;
import eu.siacs.conversations.ui.util.GridManager;
import eu.siacs.conversations.ui.util.MenuDoubleTabUtil;
import eu.siacs.conversations.ui.util.MucConfiguration;
import eu.siacs.conversations.ui.util.MucDetailsContextMenuHelper;
import eu.siacs.conversations.ui.util.SoftKeyboardUtils;
import eu.siacs.conversations.utils.AccountUtils;
import eu.siacs.conversations.utils.Compatibility;
import eu.siacs.conversations.utils.StylingHelper;
import eu.siacs.conversations.xmpp.manager.BookmarkManager;
import eu.siacs.conversations.xmpp.manager.MultiUserChatManager;
import im.conversations.android.model.Bookmark;
import im.conversations.android.xmpp.model.muc.Affiliation;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class ConferenceDetailsActivity extends XmppActivity
        implements OnConversationUpdate, OnMucRosterUpdate, TextWatcher, OnMediaLoaded {
    public static final String ACTION_VIEW_MUC = "view_muc";

    private Conversation mConversation;
    private ActivityMucDetailsBinding binding;
    private final OnBackPressedCallback closeTopicEditor = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            hideEditor();
        }
    };
    private MediaAdapter mMediaAdapter;
    private UserPreviewAdapter mUserPreviewAdapter;
    private String uuid = null;
    private final RoomDetailsHost roomDetailsHost = new RoomDetailsHost();

    private final FutureCallback<Void> renameCallback =
            new FutureCallback<Void>() {
                @Override
                public void onSuccess(Void result) {
                    Toast.makeText(
                                    getApplicationContext(),
                                    R.string.your_nick_has_been_changed,
                                    Toast.LENGTH_SHORT)
                            .show();
                    updateView();
                }

                @Override
                public void onFailure(Throwable t) {
                    if (t instanceof IllegalStateException) {
                        Toast.makeText(
                                        getApplicationContext(),
                                        R.string.nick_in_use,
                                        Toast.LENGTH_SHORT)
                                .show();
                        ;
                    } else if (t instanceof IllegalArgumentException) {
                        Toast.makeText(
                                        getApplicationContext(),
                                        R.string.invalid_muc_nick,
                                        Toast.LENGTH_SHORT)
                                .show();
                    } else {
                        Log.d(Config.LOGTAG, "error renaming", t);
                    }
                }
            };

    public static void open(final Activity activity, final Conversation conversation) {
        open(activity, conversation, null, null);
    }

    public static void open(
            final Activity activity, final Conversation conversation,
            final android.graphics.RectF avatarBounds, final android.graphics.RectF nameBounds) {
        Intent intent = new Intent(activity, ConferenceDetailsActivity.class);
        intent.setAction(ConferenceDetailsActivity.ACTION_VIEW_MUC);
        intent.putExtra("uuid", conversation.getUuid());
        intent.putExtra("profile_back_avatar", avatarBounds);
        intent.putExtra("profile_back_name", nameBounds);
        activity.startActivity(intent);
        if (avatarBounds != null && nameBounds != null && !AppearanceState.INSTANCE.getNoMotion()) {
            activity.overridePendingTransition(0, 0);
        }
    }

    private final OnClickListener mNotifyStatusClickListener =
            new OnClickListener() {
                @Override
                public void onClick(View v) {
                    final MaterialAlertDialogBuilder builder =
                            new MaterialAlertDialogBuilder(ConferenceDetailsActivity.this);
                    builder.setTitle(R.string.pref_notification_settings);
                    String[] choices = {
                        getString(R.string.notify_on_all_messages),
                        getString(R.string.notify_only_when_highlighted),
                        getString(R.string.notify_never)
                    };
                    final AtomicInteger choice;
                    if (mConversation.getLongAttribute(Conversation.ATTRIBUTE_MUTED_TILL, 0)
                            == Long.MAX_VALUE) {
                        choice = new AtomicInteger(2);
                    } else {
                        choice = new AtomicInteger(mConversation.alwaysNotify() ? 0 : 1);
                    }
                    builder.setSingleChoiceItems(
                            choices, choice.get(), (dialog, which) -> choice.set(which));
                    builder.setNegativeButton(R.string.cancel, null);
                    builder.setPositiveButton(
                            R.string.ok,
                            (dialog, which) -> {
                                if (choice.get() == 2) {
                                    mConversation.setMutedTill(Long.MAX_VALUE);
                                } else {
                                    mConversation.setMutedTill(0);
                                    mConversation.setAttribute(
                                            Conversation.ATTRIBUTE_ALWAYS_NOTIFY,
                                            String.valueOf(choice.get() == 0));
                                }
                                xmppConnectionService.updateConversation(mConversation);
                                updateView();
                            });
                    builder.create().show();
                }
            };

    private final FutureCallback<Void> onConfigurationPushed =
            new FutureCallback<Void>() {

                @Override
                public void onSuccess(Void result) {
                    displayToast(getString(R.string.modified_conference_options));
                }

                @Override
                public void onFailure(Throwable t) {
                    displayToast(getString(R.string.could_not_modify_conference_options));
                }
            };

    private final OnClickListener mChangeConferenceSettings =
            new OnClickListener() {
                @Override
                public void onClick(View v) {
                    final MucOptions mucOptions = mConversation.getMucOptions();
                    final MaterialAlertDialogBuilder builder =
                            new MaterialAlertDialogBuilder(ConferenceDetailsActivity.this);
                    MucConfiguration configuration =
                            MucConfiguration.get(ConferenceDetailsActivity.this, mucOptions);
                    builder.setTitle(configuration.title);
                    final boolean[] values = configuration.values;
                    builder.setMultiChoiceItems(
                            configuration.names,
                            values,
                            (dialog, which, isChecked) -> values[which] = isChecked);
                    builder.setNegativeButton(R.string.cancel, null);
                    builder.setPositiveButton(
                            R.string.confirm,
                            (dialog, which) -> {
                                final var options = configuration.toBundle(values);
                                final var future =
                                        mConversation
                                                .getAccount()
                                                .getXmppConnection()
                                                .getManager(MultiUserChatManager.class)
                                                .pushConfiguration(mConversation, options);
                                Futures.addCallback(
                                        future,
                                        onConfigurationPushed,
                                        ContextCompat.getMainExecutor(getApplication()));
                            });
                    builder.create().show();
                }
            };

    @Override
    public void onConversationUpdate() {
        refreshUi();
    }

    @Override
    public void onMucRosterUpdate() {
        refreshUi();
    }

    @Override
    protected void refreshUiReal() {
        updateView();
    }

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final var showMore =
                savedInstanceState != null && savedInstanceState.getBoolean("show_more");
        this.binding = ActivityMucDetailsBinding.inflate(getLayoutInflater());
        final var controls = (android.widget.LinearLayout) binding.getRoot();
        final var scroll = (android.widget.ScrollView) binding.mucMainLayout.getParent();
        scroll.removeView(binding.mucMainLayout);
        controls.removeView(scroll);
        controls.addView(binding.mucMainLayout, new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
        controls.setFitsSystemWindows(false);
        androidx.activity.EdgeToEdge.enable(this);
        final var composeView = new androidx.compose.ui.platform.ComposeView(this);
        setContentView(composeView);
        this.binding.changeConferenceButton.setOnClickListener(this.mChangeConferenceSettings);
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }
        this.binding.editNickButton.setOnClickListener(
                v ->
                        quickEdit(
                                mConversation.getMucOptions().getActualNick(),
                                R.string.nickname,
                                value -> {
                                    if (mConversation.getMucOptions().createJoinJid(value)
                                            == null) {
                                        return getString(R.string.invalid_muc_nick);
                                    }
                                    final var future =
                                            mConversation
                                                    .getAccount()
                                                    .getXmppConnection()
                                                    .getManager(MultiUserChatManager.class)
                                                    .changeUsername(mConversation, value);
                                    Futures.addCallback(
                                            future,
                                            renameCallback,
                                            ContextCompat.getMainExecutor(this));
                                    return null;
                                }));
        this.binding.jidWarning.setOnClickListener(
                v -> this.binding.mucInfoMore.setVisibility(View.VISIBLE));
        this.binding.mucInfoMore.setVisibility(showMore ? View.VISIBLE : View.GONE);
        this.binding.notificationStatusButton.setOnClickListener(this.mNotifyStatusClickListener);
        this.binding.yourPhoto.setOnClickListener(
                v -> {
                    final MucOptions mucOptions = mConversation.getMucOptions();
                    if (!mucOptions.hasVCards()) {
                        Toast.makeText(
                                        this,
                                        R.string.host_does_not_support_group_chat_avatars,
                                        Toast.LENGTH_SHORT)
                                .show();
                        return;
                    }
                    if (!mucOptions.getSelf().ranks(Affiliation.OWNER)) {
                        Toast.makeText(
                                        this,
                                        R.string.only_the_owner_can_change_group_chat_avatar,
                                        Toast.LENGTH_SHORT)
                                .show();
                        return;
                    }
                    final Intent intent =
                            new Intent(this, PublishGroupChatProfilePictureActivity.class);
                    intent.putExtra("uuid", mConversation.getUuid());
                    startActivity(intent);
                });
        this.binding.editMucNameButton.setContentDescription(
                getString(R.string.edit_name_and_topic));
        this.binding.editMucNameButton.setOnClickListener(this::onMucEditButtonClicked);
        this.binding.yourPhoto.setVisibility(View.GONE);
        roomDetailsHost.setup(
                composeView,
                controls,
                () -> mConversation == null ? null : xmppConnectionService.getAvatarService().get(mConversation, 1024),
                () -> { binding.yourPhoto.performClick(); return kotlin.Unit.INSTANCE; },
                () -> { getOnBackPressedDispatcher().onBackPressed(); return kotlin.Unit.INSTANCE; });
        this.binding.mucEditTitle.addTextChangedListener(this);
        this.binding.mucEditSubject.addTextChangedListener(this);
        this.binding.mucEditSubject.addTextChangedListener(
                new StylingHelper.MessageEditorStyler(this.binding.mucEditSubject));
        this.mMediaAdapter = new MediaAdapter(this, R.dimen.media_size);
        this.mUserPreviewAdapter = new UserPreviewAdapter();
        this.binding.media.setAdapter(mMediaAdapter);
        this.binding.users.setAdapter(mUserPreviewAdapter);
        GridManager.setupLayoutManager(this, this.binding.media, R.dimen.media_size);
        GridManager.setupLayoutManager(this, this.binding.users, R.dimen.media_size);
        this.binding.invite.setOnClickListener(v -> inviteToConversation(mConversation));
        this.binding.showUsers.setOnClickListener(
                v -> {
                    Intent intent = new Intent(this, MucUsersActivity.class);
                    intent.putExtra("uuid", mConversation.getUuid());
                    startActivity(intent);
                });

        // When there is no editor to close, let Android own the activity exit from gesture start.
        getOnBackPressedDispatcher().addCallback(this, closeTopicEditor);
    }

    @Override
    public void onStart() {
        super.onStart();
        binding.mediaWrapper.setVisibility(
                Compatibility.hasStoragePermission(this) ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onSaveInstanceState(@NonNull final Bundle savedInstanceState) {
        savedInstanceState.putBoolean(
                "show_more", binding.mucInfoMore.getVisibility() == View.VISIBLE);
        super.onSaveInstanceState(savedInstanceState);
    }

    static void confirmLeave(
            final Activity activity, final XmppConnectionService service,
            final Conversation conversation, final Runnable onLeft) {
        final var bookmark = conversation.getBookmark();
        if (bookmark != null && bookmark.isAutoJoin()
                && conversation.getAccount().getStatus() != Account.State.ONLINE) {
            Toast.makeText(activity, R.string.room_leave_requires_connection, Toast.LENGTH_LONG).show();
            return;
        }
        final int label = conversation.getMucOptions().moderated()
                ? R.string.room_leave_channel : R.string.room_leave_group;
        new MaterialAlertDialogBuilder(activity)
                .setTitle(label)
                .setMessage(R.string.room_leave_confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(label, (dialog, which) -> {
                    service.archiveConversation(conversation);
                    onLeft.run();
                })
                .show();
    }

    private boolean isJoining(final Conversation conversation) {
        return conversation.getAccount().getXmppConnection()
                .getManager(eu.siacs.conversations.xmpp.manager.MultiUserChatManager.class)
                .isJoinInProgress(conversation);
    }

    private int roomJoinError(final MucOptions.Error error) {
        return switch (error) {
            case NONE -> R.string.room_not_joined;
            case NON_ANONYMOUS -> R.string.group_chat_will_make_your_jabber_id_public;
            case PASSWORD_REQUIRED -> R.string.conference_requires_password;
            case MEMBERS_ONLY -> R.string.conference_members_only;
            case BANNED -> R.string.conference_banned;
            case NICK_IN_USE -> R.string.nick_in_use;
            case INVALID_NICK -> R.string.invalid_muc_nick;
            case SERVER_NOT_FOUND -> R.string.remote_server_not_found;
            case REMOTE_SERVER_TIMEOUT -> R.string.remote_server_timeout;
            case RESOURCE_CONSTRAINT -> R.string.conference_resource_constraint;
            case KICKED -> R.string.conference_kicked;
            case SHUTDOWN -> R.string.conference_shutdown;
            case TECHNICAL_PROBLEMS -> R.string.conference_technical_problems;
            case DESTROYED -> R.string.conference_destroyed;
            case UNKNOWN -> R.string.conference_unknown_error;
            case NO_RESPONSE -> R.string.room_join_failed;
        };
    }

    private void retryRoomJoin(final Conversation room) {
        final var service = xmppConnectionService;
        if (service == null || isJoining(room) || room.getMucOptions().online()
                || room.getAccount().getStatus() != Account.State.ONLINE) {
            return;
        }
        switch (room.getMucOptions().getError()) {
            case NON_ANONYMOUS -> new MaterialAlertDialogBuilder(this)
                    .setMessage(R.string.group_chat_will_make_your_jabber_id_public)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.join, (dialog, which) -> {
                        room.setAttribute("accept_non_anonymous", true);
                        service.updateConversation(room);
                        service.joinMuc(room);
                    })
                    .show();
            case PASSWORD_REQUIRED -> quickPasswordEdit("", value -> {
                service.providePasswordForMuc(room, value);
                return null;
            });
            case INVALID_NICK, NICK_IN_USE -> binding.editNickButton.performClick();
            default -> service.joinMuc(room);
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem menuItem) {
        if (MenuDoubleTabUtil.shouldIgnoreTap()) {
            return false;
        }
        switch (menuItem.getItemId()) {
            case android.R.id.home:
                getOnBackPressedDispatcher().onBackPressed();
                return true;
            case R.id.action_share_http:
                shareLink(true);
                break;
            case R.id.action_share_uri:
                shareLink(false);
                break;
            case R.id.action_save_as_bookmark:
                saveAsBookmark();
                break;
            case R.id.action_join_room:
                if (mConversation != null) {
                    retryRoomJoin(mConversation);
                }
                return true;
            case R.id.action_leave_room:
                if (mConversation != null && xmppConnectionService != null) {
                    confirmLeave(this, xmppConnectionService, mConversation, this::finish);
                }
                return true;
            case R.id.action_destroy_room:
                destroyRoom();
                break;
            case R.id.action_server_info_show_more:
                final var show = !menuItem.isChecked();
                this.binding.mucInfoMore.setVisibility(show ? View.VISIBLE : View.GONE);
                invalidateOptionsMenu();
                updateView();
                break;
            case R.id.action_custom_notifications:
                if (mConversation != null) {
                    configureCustomNotifications(mConversation);
                }
                break;
        }
        return super.onOptionsItemSelected(menuItem);
    }

    private void configureCustomNotifications(final Conversation conversation) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R
                || conversation.getMode() != Conversational.MODE_MULTI) {
            return;
        }
        final var shortcut =
                xmppConnectionService
                        .getShortcutService()
                        .getShortcutInfo(conversation.getMucOptions());
        configureCustomNotification(shortcut);
    }

    @Override
    public boolean onContextItemSelected(@NonNull final MenuItem item) {
        final User user = mUserPreviewAdapter.getSelectedUser();
        if (user == null) {
            Toast.makeText(this, R.string.unable_to_perform_this_action, Toast.LENGTH_SHORT).show();
            return true;
        }
        if (!MucDetailsContextMenuHelper.onContextItemSelected(
                item, mUserPreviewAdapter.getSelectedUser(), this)) {
            return super.onContextItemSelected(item);
        }
        return true;
    }

    public void onMucEditButtonClicked(View v) {
        if (this.binding.mucEditor.getVisibility() == View.GONE) {
            final MucOptions mucOptions = mConversation.getMucOptions();
            this.binding.mucEditor.setVisibility(View.VISIBLE);
            closeTopicEditor.setEnabled(true);
            roomDetailsHost.updateEditorVisibility(true);
            this.binding.mucDisplay.setVisibility(View.GONE);
            this.binding.editMucNameButton.setImageResource(R.drawable.ic_cancel_24dp);
            this.binding.editMucNameButton.setContentDescription(getString(R.string.cancel));
            final String roomConfigName = mucOptions.getRoomConfigName();
            this.binding.mucEditTitle.setText("");
            final boolean owner = mucOptions.getSelf().ranks(Affiliation.OWNER);
            if (owner || Bookmark.printableValue(roomConfigName)) {
                this.binding.mucEditTitle.setVisibility(View.VISIBLE);
                if (roomConfigName != null) {
                    this.binding.mucEditTitle.append(roomConfigName);
                }
            } else {
                this.binding.mucEditTitle.setVisibility(View.GONE);
            }
            this.binding.mucEditTitle.setEnabled(owner);
            final String subject = mucOptions.getSubject();
            this.binding.mucEditSubject.setText("");
            if (subject != null) {
                this.binding.mucEditSubject.append(subject);
            }
            this.binding.mucEditSubject.setEnabled(mucOptions.canChangeSubject());
            if (!owner) {
                this.binding.mucEditSubject.requestFocus();
            }
        } else {
            String subject =
                    this.binding.mucEditSubject.isEnabled()
                            ? this.binding.mucEditSubject.getEditableText().toString().trim()
                            : null;
            String name =
                    this.binding.mucEditTitle.isEnabled()
                            ? this.binding.mucEditTitle.getEditableText().toString().trim()
                            : null;
            onMucInfoUpdated(subject, name);
            SoftKeyboardUtils.hideSoftKeyboard(this);
            hideEditor();
        }
    }

    private void hideEditor() {
        closeTopicEditor.setEnabled(false);
        roomDetailsHost.updateEditorVisibility(false);
        this.binding.mucEditor.setVisibility(View.GONE);
        this.binding.mucDisplay.setVisibility(View.VISIBLE);
        this.binding.editMucNameButton.setImageResource(R.drawable.ic_edit_24dp);
        this.binding.editMucNameButton.setContentDescription(
                getString(R.string.edit_name_and_topic));
    }

    private void onMucInfoUpdated(final String subject, final String name) {
        final var account = mConversation.getAccount();
        final MucOptions mucOptions = mConversation.getMucOptions();
        if (mucOptions.canChangeSubject() && changed(mucOptions.getSubject(), subject)) {
            xmppConnectionService.pushSubjectToConference(mConversation, subject);
        }
        if (mucOptions.getSelf().ranks(Affiliation.OWNER)
                && changed(mucOptions.getRoomConfigName(), name)) {
            final var options =
                    new ImmutableMap.Builder<String, Object>()
                            .put("muc#roomconfig_persistentroom", true)
                            .put("muc#roomconfig_roomname", Strings.nullToEmpty(name))
                            .build();
            final var future =
                    account.getXmppConnection()
                            .getManager(MultiUserChatManager.class)
                            .pushConfiguration(mConversation, options);
            Futures.addCallback(
                    future, onConfigurationPushed, ContextCompat.getMainExecutor(getApplication()));
        }
    }

    @Override
    protected MiniUri getShareableUri(final boolean http) {
        if (mConversation == null) {
            return null;
        }
        final var uri =
                new MiniUri.Xmpp(
                        mConversation.getAddress().asBareJid(),
                        ImmutableMap.of(
                                MiniUri.Xmpp.ACTION_JOIN,
                                Collections.singleton(MiniUri.EMPTY_STRING)));
        return http ? uri.asInvitationUri() : uri;
    }

    @Override
    public boolean onPrepareOptionsMenu(final Menu menu) {
        final MenuItem menuItemSaveBookmark = menu.findItem(R.id.action_save_as_bookmark);
        final var serverInfo = menu.findItem(R.id.action_server_info_show_more);
        final MenuItem menuItemDestroyRoom = menu.findItem(R.id.action_destroy_room);
        serverInfo.setChecked(binding.mucInfoMore.getVisibility() == View.VISIBLE);
        if (mConversation == null) {
            return true;
        }
        menuItemSaveBookmark.setVisible(mConversation.getBookmark() == null);
        menuItemDestroyRoom.setVisible(
                mConversation.getMucOptions().getSelf().ranks(Affiliation.OWNER));
        return true;
    }

    @Override
    public boolean onCreateOptionsMenu(final Menu menu) {
        final boolean groupChat = mConversation != null && mConversation.isPrivateAndNonAnonymous();
        getMenuInflater().inflate(R.menu.muc_details, menu);
        final MenuItem share = menu.findItem(R.id.action_share);
        share.setVisible(!groupChat);
        final MenuItem destroy = menu.findItem(R.id.action_destroy_room);
        destroy.setTitle(groupChat ? R.string.destroy_room : R.string.destroy_channel);
        AccountUtils.showHideMenuItems(menu);
        final var room = mConversation;
        final var leave = menu.findItem(R.id.action_leave_room);
        leave.setVisible(room != null);
        if (room != null) {
            leave.setTitle(room.getMucOptions().moderated() ? R.string.room_leave_channel : R.string.room_leave_group);
        }
        final var join = menu.findItem(R.id.action_join_room);
        if (room != null) {
            join.setTitle(switch (room.getMucOptions().getError()) {
                case PASSWORD_REQUIRED -> R.string.enter_password;
                case NICK_IN_USE, INVALID_NICK -> R.string.edit;
                default -> R.string.room_join;
            });
        }
        join.setVisible(room != null
                && room.getAccount().getStatus() == Account.State.ONLINE
                && !room.getMucOptions().online() && !isJoining(room));
        final MenuItem customNotifications = menu.findItem(R.id.action_custom_notifications);
        customNotifications.setVisible(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R);
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public void onMediaLoaded(final List<Attachment> attachments) {
        runOnUiThread(
                () -> {
                    final int limit = GridManager.getCurrentColumnCount(binding.media);
                    mMediaAdapter.submitList(
                            attachments.subList(0, Math.min(limit, attachments.size())));
                    binding.mediaWrapper.setVisibility(
                            attachments.isEmpty() ? View.GONE : View.VISIBLE);
                });
    }

    protected void saveAsBookmark() {
        final var account = mConversation.getAccount();
        account.getXmppConnection()
                .getManager(BookmarkManager.class)
                .save(mConversation, mConversation.getMucOptions().getName());
    }

    protected void destroyRoom() {
        final var destroyCallBack =
                new FutureCallback<Void>() {

                    @Override
                    public void onSuccess(Void result) {
                        finish();
                    }

                    @Override
                    public void onFailure(Throwable t) {
                        final boolean groupChat =
                                mConversation != null && mConversation.isPrivateAndNonAnonymous();
                        // TODO show toast directly
                        displayToast(
                                getString(
                                        groupChat
                                                ? R.string.could_not_destroy_room
                                                : R.string.could_not_destroy_channel));
                    }
                };
        final boolean groupChat = mConversation != null && mConversation.isPrivateAndNonAnonymous();
        final MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
        builder.setTitle(groupChat ? R.string.destroy_room : R.string.destroy_channel);
        builder.setMessage(
                groupChat ? R.string.destroy_room_dialog : R.string.destroy_channel_dialog);
        builder.setPositiveButton(
                R.string.ok,
                (dialog, which) -> {
                    // TODO call manager directly
                    final var future = xmppConnectionService.destroyRoom(mConversation);
                    Futures.addCallback(
                            future,
                            destroyCallBack,
                            ContextCompat.getMainExecutor(getApplication()));
                });
        builder.setNegativeButton(R.string.cancel, null);
        final AlertDialog dialog = builder.create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
    }

    @Override
    protected void onBackendConnected() {
        if (mPendingConferenceInvite != null) {
            mPendingConferenceInvite.execute(this);
            mPendingConferenceInvite = null;
        }
        if (getIntent().getAction().equals(ACTION_VIEW_MUC)) {
            this.uuid = getIntent().getExtras().getString("uuid");
        }
        if (uuid != null) {
            this.mConversation = xmppConnectionService.findConversationByUuid(uuid);
            if (this.mConversation != null) {
                if (Compatibility.hasStoragePermission(this)) {
                    final int limit = GridManager.getCurrentColumnCount(this.binding.media);
                    xmppConnectionService.getAttachments(this.mConversation, limit, this);
                    this.binding.showMedia.setOnClickListener(
                            (v) -> MediaBrowserActivity.launch(this, mConversation));
                }
                updateView();
            }
        }
    }

    private void updateView() {
        invalidateOptionsMenu();
        if (mConversation == null) {
            return;
        }
        final MucOptions mucOptions = mConversation.getMucOptions();
        final User self = mucOptions.getSelf();
        final String account = mConversation.getAccount().getJid().asBareJid().toString();
        roomDetailsHost.update(
                mConversation.getName().toString(),
                getString(mucOptions.moderated() ? R.string.channel_details : R.string.action_muc_details),
                getString(mConversation.getAccount().getStatus() != Account.State.ONLINE
                        ? R.string.room_account_offline
                        : mucOptions.online() ? R.string.room_connected
                        : isJoining(mConversation) ? R.string.joining_conference
                        : roomJoinError(mucOptions.getError())),
                mucOptions.getAvatar());
        this.binding.editMucNameButton.setVisibility(
                (self.ranks(Affiliation.OWNER) || mucOptions.canChangeSubject())
                        ? View.VISIBLE
                        : View.GONE);
        this.binding.detailsAccount.setText(getString(R.string.using_account, account));
        if (mConversation.isPrivateAndNonAnonymous()) {
            this.binding.jid.setText(
                    getString(R.string.hosted_on, mConversation.getAddress().getDomain()));
        } else {
            this.binding.jid.setText(mConversation.getAddress().asBareJid().toString());
        }
        String roomName = mucOptions.getName();
        String subject = mucOptions.getSubject();
        final boolean hasTitle;
        if (Bookmark.printableValue(roomName)) {
            this.binding.mucTitle.setText(roomName);
            this.binding.mucTitle.setVisibility(View.GONE);
            hasTitle = true;
        } else if (!Bookmark.printableValue(subject)) {
            this.binding.mucTitle.setText(mConversation.getName());
            hasTitle = true;
            this.binding.mucTitle.setVisibility(View.GONE);
        } else {
            hasTitle = false;
            this.binding.mucTitle.setVisibility(View.GONE);
        }
        if (Bookmark.printableValue(subject)) {
            final var spannable = new SpannableString(subject);
            StylingHelper.format(spannable, this.binding.mucSubject.getCurrentTextColor());
            Linkify.addLinks(spannable);
            FixedURLSpan.fix(spannable);
            this.binding.mucSubject.setText(spannable);
            this.binding.mucSubject.setTextAppearance(
                    subject.length() > (hasTitle ? 128 : 196)
                            ? com.google.android.material.R.style
                                    .TextAppearance_Material3_BodyMedium
                            : com.google.android.material.R.style
                                    .TextAppearance_Material3_BodyLarge);
            this.binding.mucSubject.setVisibility(View.VISIBLE);
            this.binding.mucSubject.setMovementMethod(LinkMovementMethod.getInstance());
        } else {
            this.binding.mucSubject.setVisibility(View.GONE);
        }
        this.binding.mucYourNick.setText(mucOptions.getActualNick());
        UserAdapter.setHats(this.binding.tags, self.getDynamicTags());
        if (mucOptions.online()) {
            this.binding.jidWarning.setVisibility(
                    mucOptions.isCompliant() ? View.INVISIBLE : View.VISIBLE);
            this.binding.usersWrapper.setVisibility(View.VISIBLE);
            if (mucOptions.getSelf().ranks(Affiliation.OWNER)) {
                this.binding.mucSettings.setVisibility(View.VISIBLE);
                this.binding.mucConferenceType.setText(MucConfiguration.describe(this, mucOptions));
            } else if (!mucOptions.isPrivateAndNonAnonymous() && mucOptions.nonanonymous()) {
                this.binding.mucSettings.setVisibility(View.VISIBLE);
                this.binding.mucConferenceType.setText(
                        R.string.group_chat_will_make_your_jabber_id_public);
            } else {
                this.binding.mucSettings.setVisibility(View.GONE);
            }
            if (mucOptions.mamSupport()) {
                this.binding.mucInfoMam.setText(R.string.server_info_available);
            } else {
                this.binding.mucInfoMam.setText(R.string.server_info_unavailable);
            }
            if (mucOptions.occupantId()) {
                this.binding.mucInfoOccupantId.setText(R.string.server_info_available);
            } else {
                this.binding.mucInfoOccupantId.setText(R.string.server_info_unavailable);
            }
            if (mucOptions.isPrivateAndNonAnonymous()) {
                this.binding.mucInfoModeratedRow.setVisibility(View.GONE);
            } else {
                this.binding.mucInfoModeratedRow.setVisibility(View.VISIBLE);
                if (mucOptions.moderation()) {
                    this.binding.mucInfoModeratedMessageRetraction.setText(
                            R.string.server_info_available);
                } else {
                    this.binding.mucInfoModeratedMessageRetraction.setText(
                            R.string.server_info_unavailable);
                }
            }
            if (self.ranks(Affiliation.OWNER)) {
                this.binding.changeConferenceButton.setVisibility(View.VISIBLE);
            } else {
                this.binding.changeConferenceButton.setVisibility(View.INVISIBLE);
            }
        } else {
            this.binding.jidWarning.setVisibility(View.INVISIBLE);
            this.binding.usersWrapper.setVisibility(View.GONE);
            this.binding.mucSettings.setVisibility(View.GONE);
        }

        final long mutedTill = mConversation.getLongAttribute(Conversation.ATTRIBUTE_MUTED_TILL, 0);
        if (mutedTill == Long.MAX_VALUE) {
            this.binding.notificationStatusText.setText(R.string.notify_never);
            this.binding.notificationStatusButton.setImageResource(
                    R.drawable.ic_notifications_off_24dp);
        } else if (System.currentTimeMillis() < mutedTill) {
            this.binding.notificationStatusText.setText(R.string.notify_paused);
            this.binding.notificationStatusButton.setImageResource(
                    R.drawable.ic_notifications_paused_24dp);
        } else if (mConversation.alwaysNotify()) {
            this.binding.notificationStatusText.setText(R.string.notify_on_all_messages);
            this.binding.notificationStatusButton.setImageResource(
                    R.drawable.ic_notifications_24dp);
        } else {
            this.binding.notificationStatusText.setText(R.string.notify_only_when_highlighted);
            this.binding.notificationStatusButton.setImageResource(
                    R.drawable.ic_notifications_none_24dp);
        }
        final var userCount = mucOptions.getUserCount();
        this.binding.invite.setVisibility(mucOptions.canInvite() ? View.VISIBLE : View.GONE);
        if (mucOptions.nonanonymous()) {
            // Room already broadcasts real JIDs to every occupant via presence (whois=anyone) —
            // that covers private groups AND non-anonymous public group chats alike — so showing
            // the roster preview/browse flow here doesn't expose anything the protocol doesn't
            // already hand out to every occupant.
            this.binding.users.post(
                    () -> {
                        final var list =
                                mucOptions.getUsersPreview(
                                        GridManager.getCurrentColumnCount(binding.users));
                        this.mUserPreviewAdapter.submitList(list);
                    });
            this.binding.users.setVisibility(View.VISIBLE);
            this.binding.showUsers.setVisibility(userCount == 0 ? View.GONE : View.VISIBLE);
            this.binding.showUsers.setText(
                    getResources().getQuantityString(R.plurals.view_users, userCount, userCount));
            this.binding.usersWrapper.setVisibility(
                    userCount > 0 || mucOptions.canInvite() ? View.VISIBLE : View.GONE);
            if (userCount == 0) {
                this.binding.noUsersHints.setText(
                        mucOptions.isPrivateAndNonAnonymous()
                                ? R.string.no_users_hint_group_chat
                                : R.string.no_users_hint_channel);
                this.binding.noUsersHints.setVisibility(View.VISIBLE);
            } else {
                this.binding.noUsersHints.setVisibility(View.GONE);
            }
        } else {
            // Semi-anonymous room (whois=moderators): nobody — not even the owner — gets a
            // browsable list of who's joined. People didn't sign up to be listed, and moderation
            // (ban/promote) doesn't need a roster to work; it can act on whoever sent a message.
            this.mUserPreviewAdapter.submitList(Collections.emptyList());
            this.binding.users.setVisibility(View.GONE);
            this.binding.showUsers.setVisibility(View.GONE);
            this.binding.noUsersHints.setText(R.string.channel_members_hidden);
            this.binding.noUsersHints.setVisibility(View.VISIBLE);
            this.binding.usersWrapper.setVisibility(View.VISIBLE);
        }
    }

    private void displayToast(final String msg) {
        runOnUiThread(
                () -> {
                    if (isFinishing()) {
                        return;
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {}

    @Override
    public void afterTextChanged(final Editable s) {
        if (mConversation == null) {
            return;
        }
        final MucOptions mucOptions = mConversation.getMucOptions();
        if (this.binding.mucEditor.getVisibility() == View.VISIBLE) {
            boolean subjectChanged =
                    changed(
                            binding.mucEditSubject.getEditableText().toString(),
                            mucOptions.getSubject());
            boolean nameChanged =
                    changed(
                            binding.mucEditTitle.getEditableText().toString(),
                            mucOptions.getRoomConfigName());
            if (subjectChanged || nameChanged) {
                this.binding.editMucNameButton.setImageResource(R.drawable.ic_save_24dp);
                this.binding.editMucNameButton.setContentDescription(getString(R.string.save));
            } else {
                this.binding.editMucNameButton.setImageResource(R.drawable.ic_cancel_24dp);
                this.binding.editMucNameButton.setContentDescription(getString(R.string.cancel));
            }
        }
    }
}
