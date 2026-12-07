package eu.siacs.conversations.utils;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.util.Pair;
import androidx.annotation.ColorInt;
import com.google.common.base.Joiner;
import com.google.common.base.Splitter;
import com.google.common.base.Strings;
import com.google.common.collect.Collections2;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.Iterables;
import eu.siacs.conversations.R;
import eu.siacs.conversations.entities.Account;
import eu.siacs.conversations.entities.Contact;
import eu.siacs.conversations.entities.Conversation;
import eu.siacs.conversations.entities.Conversational;
import eu.siacs.conversations.entities.Message;
import eu.siacs.conversations.entities.MucOptions;
import eu.siacs.conversations.entities.RtpSessionStatus;
import eu.siacs.conversations.entities.Transferable;
import eu.siacs.conversations.ui.util.QuoteHelper;
import eu.siacs.conversations.worker.ExportBackupWorker;
import eu.siacs.conversations.xmpp.Jid;
import im.conversations.android.xmpp.model.idle.LastUserInteraction;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import org.jspecify.annotations.Nullable;

public class UIHelper {

    private static final List<Character> PUNCTUATION = Arrays.asList('.', ',', '?', '!', ';', ':');

    private static final int SHORT_DATE_FLAGS =
            DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_NO_YEAR | DateUtils.FORMAT_ABBREV_ALL;
    private static final int FULL_DATE_FLAGS =
            DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_ALL | DateUtils.FORMAT_SHOW_DATE;

    public static String readableTimeDifference(Context context, long time) {
        return readableTimeDifference(context, time, false);
    }

    public static String readableTimeDifferenceFull(Context context, long time) {
        return readableTimeDifference(context, time, true);
    }

    private static String readableTimeDifference(
            final Context context, final long time, final boolean fullDate) {
        if (time == 0) {
            return context.getString(R.string.just_now);
        }
        Date date = new Date(time);
        long difference = (System.currentTimeMillis() - time) / 1000;
        if (difference < 60) {
            return context.getString(R.string.just_now);
        } else if (difference < 60 * 2) {
            return context.getString(R.string.minute_ago);
        } else if (difference < 60 * 15) {
            return context.getString(R.string.minutes_ago, Math.round(difference / 60.0));
        } else if (today(date)) {
            java.text.DateFormat df = DateFormat.getTimeFormat(context);
            return df.format(date);
        } else {
            if (fullDate) {
                return DateUtils.formatDateTime(context, date.getTime(), FULL_DATE_FLAGS);
            } else {
                return DateUtils.formatDateTime(context, date.getTime(), SHORT_DATE_FLAGS);
            }
        }
    }

    private static boolean today(Date date) {
        return sameDay(date, new Date(System.currentTimeMillis()));
    }

    public static boolean today(long date) {
        return sameDay(date, System.currentTimeMillis());
    }

    public static boolean yesterday(long date) {
        Calendar cal1 = Calendar.getInstance();
        Calendar cal2 = Calendar.getInstance();
        cal1.add(Calendar.DAY_OF_YEAR, -1);
        cal2.setTime(new Date(date));
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR)
                && cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR);
    }

    public static boolean sameDay(long a, long b) {
        return sameDay(new Date(a), new Date(b));
    }

    private static boolean sameDay(Date a, Date b) {
        Calendar cal1 = Calendar.getInstance();
        Calendar cal2 = Calendar.getInstance();
        cal1.setTime(a);
        cal2.setTime(b);
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR)
                && cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR);
    }

    public static String lastUserInteraction(
            final Context context, final LastUserInteraction interaction) {
        return lastUserInteraction(context, interaction, null);
    }

    public static String lastUserInteraction(
            final Context context,
            final LastUserInteraction interaction,
            @Nullable final Contact contact) {
        if (interaction instanceof LastUserInteraction.Online) {
            return context.getString(R.string.presence_online);
        } else if (interaction instanceof LastUserInteraction.None) {
            return null; // just hide the subtitle
        } else if (interaction instanceof LastUserInteraction.Idle idle) {
            final int stringRes =
                    resolveGender(context, contact) == NameGenderGuesser.Gender.FEMININE
                            ? R.string.last_seen_feminine
                            : R.string.last_seen;
            if (context.getResources().getBoolean(R.bool.last_seen_full_text)) {
                return context.getString(
                        stringRes,
                        UIHelper.readableTimeDifferenceFull(
                                context, idle.getSince().toEpochMilli()));
            } else {
                return UIHelper.readableTimeDifference(context, idle.getSince().toEpochMilli());
            }
        } else {
            return null;
        }
    }

    // Manual per-contact override wins over the heuristic name guess — it exists specifically
    // for the names the guesser gets wrong.
    public static NameGenderGuesser.Gender resolveGender(
            final Context context, @Nullable final Contact contact) {
        if (contact == null) {
            return NameGenderGuesser.Gender.UNKNOWN;
        }
        final NameGenderGuesser.Gender override =
                ContactGenderOverride.INSTANCE.get(context, contact);
        if (override != NameGenderGuesser.Gender.UNKNOWN) {
            return override;
        }
        return NameGenderGuesser.INSTANCE.guess(contact.getDisplayName());
    }

    @ColorInt
    public static int getColorForName(final String name) {
        return XEP0392Helper.rgbFromNick(name);
    }

    public static Pair<CharSequence, Boolean> getMessagePreview(
            final Context context, final Message message) {
        return getMessagePreview(context, message, null, ' ');
    }

    public static Pair<CharSequence, Boolean> getMessagePreview(
            final Context context, final Message message, final char separator) {
        return getMessagePreview(context, message, null, separator);
    }

    public static Pair<CharSequence, Boolean> getMessagePreview(
            final Context context, final Message message, final @ColorInt int textColor) {
        return getMessagePreview(context, message, textColor, null);
    }

    private static Pair<CharSequence, Boolean> getMessagePreview(
            final Context context,
            final Message message,
            final @Nullable @ColorInt Integer textColor,
            @Nullable final Character separator) {
        // Takes priority over every other case below — a correction in flight means the body
        // shown here would be stale (the pre-edit text) either way, so this always wins rather
        // than being just one more branch among the type-specific ones.
        if (message.isRemoteEditing()) {
            return new Pair<>(context.getString(R.string.message_being_edited), true);
        }
        final Transferable d = message.getTransferable();
        if (d != null) {
            final int status = d.getStatus();
            if (status == Transferable.STATUS_CHECKING) {
                return new Pair<>(
                        context.getString(
                                R.string.checking_x, getFileDescriptionString(context, message)),
                        true);
            } else if (status == Transferable.STATUS_DOWNLOADING) {
                final FileDescription description = describeFile(context, message);
                return new Pair<>(
                        context.getString(
                                pluralAwareStringRes(
                                        description.gender(),
                                        R.string.receiving_x_file,
                                        R.string.receiving_x_file_plural),
                                description.label(),
                                d.getProgress()),
                        true);
            } else if (status == Transferable.STATUS_OFFER
                    || status == Transferable.STATUS_OFFER_CHECK_FILESIZE) {
                final FileDescription description = describeFile(context, message);
                return new Pair<>(
                        context.getString(
                                pluralAwareStringRes(
                                        description.gender(),
                                        R.string.x_file_offered_for_download,
                                        R.string.x_file_offered_for_download_plural),
                                description.label()),
                        true);
            } else if (status == Transferable.STATUS_FAILED) {
                return new Pair<>(context.getString(R.string.file_transmission_failed), true);
            } else if (status == Transferable.STATUS_CANCELLED) {
                return new Pair<>(context.getString(R.string.file_transmission_cancelled), true);
            } else if (status == Transferable.STATUS_UPLOADING) {
                final FileDescription description = describeFile(context, message);
                if (message.getStatus() == Message.STATUS_OFFERED) {
                    return new Pair<>(
                            context.getString(
                                    offeringXFileStringRes(description.gender()),
                                    description.label()),
                            true);
                } else {
                    return new Pair<>(
                            context.getString(
                                    pluralAwareStringRes(
                                            description.gender(),
                                            R.string.sending_x_file,
                                            R.string.sending_x_file_plural),
                                    description.label()),
                            true);
                }
            } else {
                return new Pair<>("", false);
            }
        } else if (message.isFileOrImage() && message.isDeleted()) {
            return new Pair<>(context.getString(R.string.file_deleted), true);
        } else if (message.getEncryption() == Message.ENCRYPTION_PGP) {
            return new Pair<>(context.getString(R.string.pgp_message), true);
        } else if (message.getEncryption() == Message.ENCRYPTION_DECRYPTION_FAILED) {
            return new Pair<>(context.getString(R.string.decryption_failed), true);
        } else if (message.getEncryption() == Message.ENCRYPTION_AXOLOTL_NOT_FOR_THIS_DEVICE) {
            return new Pair<>(context.getString(R.string.not_encrypted_for_this_device), true);
        } else if (message.getEncryption() == Message.ENCRYPTION_AXOLOTL_FAILED) {
            return new Pair<>(context.getString(R.string.omemo_decryption_failed), true);
        } else if (message.isFileOrImage()) {
            return new Pair<>(getFileDescriptionString(context, message), true);
        } else if (message.getType() == Message.TYPE_RTP_SESSION) {
            RtpSessionStatus rtpSessionStatus = RtpSessionStatus.of(message.getBody());
            final boolean received = message.getStatus() == Message.STATUS_RECEIVED;
            if (!rtpSessionStatus.successful && received) {
                return new Pair<>(context.getString(R.string.missed_call), true);
            } else {
                return new Pair<>(
                        context.getString(
                                received ? R.string.incoming_call : R.string.outgoing_call),
                        true);
            }
        } else {
            final String body = MessageUtils.filterLtrRtl(
                    eu.siacs.conversations.ui.NewsMessageText.display(context, message));
            if (body.startsWith(Message.ME_COMMAND)) {
                return new Pair<>(
                        body.replaceAll(
                                "^" + Message.ME_COMMAND,
                                UIHelper.getMessageDisplayName(message) + " "),
                        false);
            } else if (message.isGeoUri()) {
                return new Pair<>(context.getString(R.string.location), true);
            } else if (message.treatAsDownloadable()
                    || MessageUtils.unInitiatedButKnownSize(message)) {
                final FileDescription description = describeFile(context, message);
                return new Pair<>(
                        context.getString(
                                pluralAwareStringRes(
                                        description.gender(),
                                        R.string.x_file_offered_for_download,
                                        R.string.x_file_offered_for_download_plural),
                                description.label()),
                        true);
            } else {
                if (textColor != null) {
                    return new Pair<>(getStyledBodyOneLine(body, textColor), false);
                } else if (separator != null) {
                    return new Pair<>(getBodyOmitQuotesAndBlocks(body, separator), false);
                } else {
                    throw new AssertionError("specify either separator or textColor");
                }
            }
        }
    }

    private static CharSequence getBodyOmitQuotesAndBlocks(
            final String body, final char separator) {
        final var parts = Splitter.on('\n').trimResults().omitEmptyStrings().splitToList(body);
        final var filtered =
                Collections2.filter(
                        parts,
                        line ->
                                !QuoteHelper.isPositionQuoteCharacter(line, 0)
                                        && !line.equals("```"));
        if (filtered.isEmpty()) {
            return body;
        }
        return Joiner.on(separator).join(filtered);
    }

    private static CharSequence getStyledBodyOneLine(final String body, final int textColor) {
        final var styledBody = new SpannableStringBuilder(body);
        StylingHelper.format(styledBody, 0, styledBody.length() - 1, textColor);
        final var builder = new SpannableStringBuilder();
        for (final var l : CharSequences.split(styledBody, '\n')) {
            if (l.length() == 0) {
                continue;
            }
            if (l.toString().equals("```")) {
                continue;
            }
            if (QuoteHelper.isPositionQuoteCharacter(l, 0)) {
                continue;
            }
            final var trimmed = CharSequences.trim(l);
            if (trimmed.length() == 0) {
                continue;
            }
            char last = trimmed.charAt(trimmed.length() - 1);
            if (builder.length() != 0) {
                builder.append(' ');
            }
            builder.append(trimmed);
            if (!PUNCTUATION.contains(last)) {
                break;
            }
        }
        if (builder.length() == 0) {
            return body.trim();
        } else {
            return builder;
        }
    }

    public static boolean isLastLineQuote(String body) {
        if (body.endsWith("\n")) {
            return false;
        }
        String[] lines = body.split("\n");
        if (lines.length == 0) {
            return false;
        }
        String line = lines[lines.length - 1];
        if (line.isEmpty()) {
            return false;
        }
        char first = line.charAt(0);
        return first == '>' && isPositionFollowedByQuoteableCharacter(line, 0) || first == '\u00bb';
    }

    public static CharSequence shorten(CharSequence input) {
        return input.length() > 256 ? StylingHelper.subSequence(input, 0, 256) : input;
    }

    public static boolean isPositionPrecededByBodyStart(CharSequence body, int pos) {
        // true if not a single linebreak before current position
        for (int i = pos - 1; i >= 0; i--) {
            if (body.charAt(i) != ' ') {
                return false;
            }
        }
        return true;
    }

    public static boolean isPositionPrecededByLineStart(CharSequence body, int pos) {
        if (isPositionPrecededByBodyStart(body, pos)) {
            return true;
        }
        return body.charAt(pos - 1) == '\n';
    }

    public static boolean isPositionFollowedByQuoteableCharacter(CharSequence body, int pos) {
        return !isPositionFollowedByNumber(body, pos)
                && !isPositionFollowedByEmoticon(body, pos)
                && !isPositionFollowedByEquals(body, pos);
    }

    private static boolean isPositionFollowedByNumber(CharSequence body, int pos) {
        boolean previousWasNumber = false;
        for (int i = pos + 1; i < body.length(); i++) {
            char c = body.charAt(i);
            if (Character.isDigit(body.charAt(i))) {
                previousWasNumber = true;
            } else if (previousWasNumber && (c == '.' || c == ',')) {
                previousWasNumber = false;
            } else {
                return (Character.isWhitespace(c) || c == '%' || c == '+') && previousWasNumber;
            }
        }
        return previousWasNumber;
    }

    private static boolean isPositionFollowedByEquals(CharSequence body, int pos) {
        return body.length() > pos + 1 && body.charAt(pos + 1) == '=';
    }

    private static boolean isPositionFollowedByEmoticon(CharSequence body, int pos) {
        if (body.length() <= pos + 1) {
            return false;
        } else {
            final char first = body.charAt(pos + 1);
            return first == ';'
                    || first == ':'
                    || first == '.' // do not quote >.< (but >>.<)
                    || closingBeforeWhitespace(body, pos + 1);
        }
    }

    private static boolean closingBeforeWhitespace(CharSequence body, int pos) {
        for (int i = pos; i < body.length(); ++i) {
            final char c = body.charAt(i);
            if (Character.isWhitespace(c)) {
                return false;
            } else if (QuoteHelper.isPositionQuoteCharacter(body, pos)
                    || QuoteHelper.isPositionQuoteEndCharacter(body, pos)) {
                return body.length() == i + 1 || Character.isWhitespace(body.charAt(i + 1));
            }
        }
        return false;
    }

    public static String concatNames(final Collection<MucOptions.User> users) {
        return concatNames(users, users.size() >= 3);
    }

    public static String concatNames(
            final Collection<MucOptions.User> users, final boolean shortNames) {

        return Joiner.on(", ")
                .join(
                        Collections2.transform(
                                users,
                                u -> {
                                    final var name = u.getDisplayName();
                                    return shortNames ? name.split("\\s+")[0] : name;
                                }));
    }

    public static String concatNames(final Collection<MucOptions.User> users, final int max) {
        return concatNames(ImmutableList.copyOf(Iterables.limit(users, max)));
    }

    // Grammatical gender of the noun a file-type label translates to in languages (currently
    // just Russian) where the verb agreeing with it changes form — e.g. "Предложен файл"
    // (masculine) vs. "Предложено видео" (neuter). Meaningless for English; kept as MASCULINE
    // there since English string variants are all identical text regardless of gender.
    private enum FileNounGender {
        MASCULINE,
        FEMININE,
        NEUTER,
        PLURAL,
    }

    private record FileDescription(String label, FileNounGender gender) {}

    private static FileDescription describeFile(final Context context, final Message message) {
        final String mime = message.getMimeType();
        if (Strings.isNullOrEmpty(mime)) {
            return new FileDescription(context.getString(R.string.file), FileNounGender.MASCULINE);
        } else if (MimeUtils.AMBIGUOUS_CONTAINER_FORMATS.contains(mime)) {
            return new FileDescription(
                    context.getString(R.string.multimedia_file), FileNounGender.MASCULINE);
        } else if (mime.equals("audio/x-m4b")) {
            return new FileDescription(
                    context.getString(R.string.audiobook), FileNounGender.FEMININE);
        } else if (mime.startsWith("audio/")) {
            return new FileDescription(context.getString(R.string.audio), FileNounGender.NEUTER);
        } else if (mime.startsWith("video/")) {
            return new FileDescription(context.getString(R.string.video), FileNounGender.NEUTER);
        } else if (mime.equals("image/gif")) {
            return new FileDescription(context.getString(R.string.gif), FileNounGender.MASCULINE);
        } else if (mime.equals("image/svg+xml")) {
            return new FileDescription(
                    context.getString(R.string.vector_graphic), FileNounGender.FEMININE);
        } else if (mime.startsWith("image/") || message.getType() == Message.TYPE_IMAGE) {
            return new FileDescription(context.getString(R.string.image), FileNounGender.NEUTER);
        } else if (mime.contains("pdf")) {
            return new FileDescription(
                    context.getString(R.string.pdf_document), FileNounGender.MASCULINE);
        } else if (MimeUtils.WORD_DOCUMENT_MIMES.contains(mime)) {
            return new FileDescription(
                    context.getString(R.string.word_document), FileNounGender.MASCULINE);
        } else if (mime.equals("application/vnd.ms-powerpoint")
                || mime.startsWith("application/vnd.openxmlformats-officedocument.presentationml.")
                || mime.startsWith("application/vnd.ms-powerpoint.")
                || mime.equals("application/vnd.oasis.opendocument.presentation")) {
            return new FileDescription(
                    context.getString(R.string.presentation_file), FileNounGender.MASCULINE);
        } else if (mime.equals("application/vnd.android.package-archive")) {
            return new FileDescription(context.getString(R.string.apk), FileNounGender.NEUTER);
        } else if (mime.equals(ExportBackupWorker.MIME_TYPE)) {
            return new FileDescription(
                    context.getString(R.string.conversations_backup), FileNounGender.FEMININE);
        } else if (mime.contains("vcard")) {
            return new FileDescription(context.getString(R.string.vcard), FileNounGender.MASCULINE);
        } else if (mime.equals("text/x-vcalendar") || mime.equals("text/calendar")) {
            return new FileDescription(context.getString(R.string.event), FileNounGender.NEUTER);
        } else if (mime.equals("application/epub+zip")
                || mime.equals("application/vnd.amazon.mobi8-ebook")) {
            return new FileDescription(context.getString(R.string.ebook), FileNounGender.FEMININE);
        } else if (mime.equals("application/gpx+xml")) {
            return new FileDescription(
                    context.getString(R.string.gpx_track), FileNounGender.MASCULINE);
        } else if (mime.equals("text/plain")) {
            return new FileDescription(
                    context.getString(R.string.plain_text_document), FileNounGender.PLURAL);
        } else if (mime.equals("application/vnd.apple.pkpass")) {
            return new FileDescription(
                    context.getString(R.string.mobile_ticket), FileNounGender.MASCULINE);
        } else {
            return new FileDescription(context.getString(R.string.file), FileNounGender.MASCULINE);
        }
    }

    public static String getFileDescriptionString(final Context context, final Message message) {
        return describeFile(context, message).label();
    }

    public static String getAttachmentOpenLabel(final Context context, final Message message) {
        final var location = message.getRelativeFilePath();
        final String name = location == null ? null
                : eu.siacs.conversations.persistance.FileBackend.safeAttachmentName(location.file().getName());
        final String label = name != null && !name.matches(
                "(?:[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}|[A-Za-z0-9_-]{22})(?:\\..*)?")
                ? name : getFileDescriptionString(context, message);
        return context.getString(R.string.open_x_file, label);
    }

    private static int offeringXFileStringRes(final FileNounGender gender) {
        return switch (gender) {
            case FEMININE -> R.string.offering_x_file_feminine;
            case NEUTER -> R.string.offering_x_file_neuter;
            case PLURAL -> R.string.offering_x_file_plural;
            case MASCULINE -> R.string.offering_x_file;
        };
    }

    // Present-tense verbs in these templates don't change by gender, only by grammatical
    // number — "Текстовые данные" (plain-text files) is the one noun among the file types that's
    // plural-only ("данные загружаются", not "загружается"), so only PLURAL needs its own form.
    private static int pluralAwareStringRes(
            final FileNounGender gender, final int singularRes, final int pluralRes) {
        return gender == FileNounGender.PLURAL ? pluralRes : singularRes;
    }

    public static String getMessageDisplayName(final Message message) {
        final Conversational conversation = message.getConversation();
        if (message.getStatus() == Message.STATUS_RECEIVED) {
            if (conversation.getMode() == Conversation.MODE_MULTI) {
                if (conversation instanceof Conversation c) {
                    return c.getMucOptions().getUserOrStub(message).getDisplayName();
                } else {
                    final var counterpart = message.getCounterpart();
                    return counterpart.isBareJid()
                            ? counterpart.toString()
                            : counterpart.getResource();
                }
            } else {
                return conversation.getContact().getDisplayName();
            }
        } else {
            if (conversation instanceof Conversation c
                    && conversation.getMode() == Conversation.MODE_MULTI) {
                return c.getMucOptions().getSelf().getDisplayName();
            } else {
                final Account account = conversation.getAccount();
                final Jid jid = account.getJid();
                final String displayName = account.getDisplayName();
                if (Strings.isNullOrEmpty(displayName)) {
                    return jid.isDomainJid() ? jid.getDomain().toString() : jid.getLocal();
                } else {
                    return displayName;
                }
            }
        }
    }

    public static String getMessageHint(final Context context, final Conversation conversation) {
        return switch (conversation.getNextEncryption()) {
            case Message.ENCRYPTION_NONE -> context.getString(R.string.send_unencrypted_message);
            default -> context.getString(R.string.send_message);
        };
    }

    public static String filesizeToString(long size) {
        if (size > (1.5 * 1024 * 1024)) {
            return Math.round(size * 1f / (1024 * 1024)) + " MiB";
        } else if (size >= 1024) {
            return Math.round(size * 1f / 1024) + " KiB";
        } else {
            return size + " B";
        }
    }
}
