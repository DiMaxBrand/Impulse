package eu.siacs.conversations.services;

import android.net.Uri;
import android.util.Log;
import androidx.annotation.NonNull;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.SettableFuture;
import com.otaliastudios.transcoder.Transcoder;
import com.otaliastudios.transcoder.TranscoderListener;
import com.otaliastudios.transcoder.strategy.DefaultAudioStrategy;
import com.otaliastudios.transcoder.strategy.DefaultVideoStrategy;
import eu.siacs.conversations.AppSettings;
import eu.siacs.conversations.Config;
import eu.siacs.conversations.R;
import eu.siacs.conversations.entities.Message;
import eu.siacs.conversations.persistance.DatabaseBackend;
import eu.siacs.conversations.persistance.FileBackend;
import eu.siacs.conversations.utils.MimeUtils;
import eu.siacs.conversations.utils.TranscoderStrategies;
import java.io.FileNotFoundException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

public class AttachFileToConversationRunnable implements Runnable, TranscoderListener {

    private final XmppConnectionService mXmppConnectionService;
    private final AppSettings appSettings;
    private final Message message;
    private final Uri uri;
    private final String type;
    private final SettableFuture<Void> callbackHandler = SettableFuture.create();
    private final boolean isVideoMessage;
    private final long originalFileSize;
    private int currentProgress = -1;
    private VideoCompressionConnection videoCompressionConnection;
    private final DebouncedInterfaceUpdater debouncedInterfaceUpdater;

    AttachFileToConversationRunnable(
            final XmppConnectionService xmppConnectionService,
            final Uri uri,
            final String type,
            final Message message) {
        this.uri = uri;
        this.type = type;
        this.mXmppConnectionService = xmppConnectionService;
        this.appSettings = new AppSettings(xmppConnectionService.getApplicationContext());
        this.debouncedInterfaceUpdater = new DebouncedInterfaceUpdater(xmppConnectionService);
        this.message = message;
        final String mimeType =
                MimeUtils.guessMimeTypeFromUriAndMime(mXmppConnectionService, uri, type);
        final int autoAcceptFileSize =
                mXmppConnectionService.getResources().getInteger(R.integer.auto_accept_filesize);
        this.originalFileSize = FileBackend.getFileSize(mXmppConnectionService, uri);
        this.isVideoMessage =
                (mimeType != null && mimeType.startsWith("video/"))
                        && !FileBackend.getFile(uri)
                                .transform(file -> file.getParentFile().equals(xmppConnectionService.getCacheDir())
                                        && file.getName().matches("impulse-circle-[0-9a-f-]{36}\\.mp4"))
                                .or(false)
                        && originalFileSize > autoAcceptFileSize
                        && appSettings.isCompressVideo();
    }

    boolean isVideoMessage() {
        return this.isVideoMessage;
    }

    void setVideoCompressionConnection(final VideoCompressionConnection conn) {
        this.videoCompressionConnection = conn;
    }

    private void processAsFile() {
        mXmppConnectionService.getFileBackend().copyFileToPrivateStorage(message, uri, type);
        mXmppConnectionService.getFileBackend().updateFileParams(message);
    }

    private ListenableFuture<Void> fallbackToProcessAsFile() {
        final var file = mXmppConnectionService.getFileBackend().getFile(message);
        if (file.exists() && file.delete()) {
            Log.d(Config.LOGTAG, "deleted preexisting file " + file.getAbsolutePath());
        }
        return Futures.submit(this::processAsFile, XmppConnectionService.FILE_ATTACHMENT_EXECUTOR);
    }

    private void processAsVideo() throws FileNotFoundException {
        Log.d(Config.LOGTAG, "processing file as video");
        mXmppConnectionService.startOngoingVideoTranscodingForegroundNotification();
        // Transcoding always produces new bytes regardless of where the source came from, but if
        // that source already exists as a real file we don't manage (almost always a video picked
        // from the user's own gallery), the re-encoded copy still shouldn't land in shared storage
        // too — same reasoning as the image/file attach paths in FileBackend, just repeated here
        // since transcoding is driven from this class instead.
        final var sourceFile = FileBackend.getFile(uri);
        final boolean forceInternal =
                sourceFile.isPresent()
                        && !new FileBackend.Cache(mXmppConnectionService)
                                .isCachedFile(sourceFile.get());
        mXmppConnectionService
                .getFileBackend()
                .setupRelativeFilePath(
                        message, String.format("%s.%s", message.getUuid(), "mp4"), forceInternal);
        final var file = mXmppConnectionService.getFileBackend().getFile(message);
        final var parent = file.getParentFile();
        if (parent != null && parent.mkdirs()) {
            Log.d(Config.LOGTAG, "created parent directory: " + parent.getAbsolutePath());
            mXmppConnectionService.restartFileObserver();
        }

        final DefaultVideoStrategy selectedVideoTranscoderStrategy;
        final DefaultAudioStrategy derivedAudioTranscoderStrategy;
        switch (appSettings.getVideoCompression()) {
            case "360":
                selectedVideoTranscoderStrategy = TranscoderStrategies.VIDEO_360P;
                derivedAudioTranscoderStrategy = TranscoderStrategies.AUDIO_MQ;
                break;
            case "480":
                selectedVideoTranscoderStrategy = TranscoderStrategies.VIDEO_480P;
                derivedAudioTranscoderStrategy = TranscoderStrategies.AUDIO_MQ;
                break;
            case "720":
                selectedVideoTranscoderStrategy = TranscoderStrategies.VIDEO_720P;
                derivedAudioTranscoderStrategy = TranscoderStrategies.AUDIO_HQ;
                break;
            case "1080":
                selectedVideoTranscoderStrategy = TranscoderStrategies.VIDEO_1080P;
                derivedAudioTranscoderStrategy = TranscoderStrategies.AUDIO_HQ;
                break;
            default:
                selectedVideoTranscoderStrategy = TranscoderStrategies.VIDEO_480P;
                derivedAudioTranscoderStrategy = TranscoderStrategies.AUDIO_MQ;
                break;
        }

        final Future<Void> transcoderFuture;
        try {
            transcoderFuture =
                    Transcoder.into(file.getAbsolutePath())
                            .addDataSource(mXmppConnectionService, uri)
                            .setVideoTrackStrategy(selectedVideoTranscoderStrategy)
                            .setAudioTrackStrategy(derivedAudioTranscoderStrategy)
                            .setListener(this)
                            .transcode();
        } catch (final RuntimeException e) {
            // transcode can already throw if there is an invalid file format or a platform bug
            mXmppConnectionService.stopOngoingVideoTranscodingForegroundNotification();
            this.callbackHandler.setFuture(fallbackToProcessAsFile());
            return;
        }
        try {
            transcoderFuture.get();
        } catch (final InterruptedException e) {
            throw new AssertionError(e);
        } catch (final ExecutionException e) {
            if (e.getCause() instanceof Error) {
                mXmppConnectionService.stopOngoingVideoTranscodingForegroundNotification();
                this.callbackHandler.setFuture(fallbackToProcessAsFile());
            } else {
                Log.d(Config.LOGTAG, "ignoring execution exception. Handled by onTranscodeFiled()");
            }
        }
    }

    @Override
    public void onTranscodeProgress(double progress) {
        final int p = (int) Math.round(progress * 100);
        if (p > currentProgress) {
            currentProgress = p;
            mXmppConnectionService
                    .getNotificationService()
                    .updateFileAddingNotification(p, message);
            final VideoCompressionConnection conn = videoCompressionConnection;
            if (conn != null) {
                conn.setProgress(p);
                debouncedInterfaceUpdater.run();
            }
        }
    }

    @Override
    public void onTranscodeCompleted(int successCode) {
        mXmppConnectionService.stopOngoingVideoTranscodingForegroundNotification();
        final var file = mXmppConnectionService.getFileBackend().getFile(message);
        final long convertedFileSize =
                mXmppConnectionService.getFileBackend().getFile(message).length();
        Log.d(
                Config.LOGTAG,
                "originalFileSize=" + originalFileSize + " convertedFileSize=" + convertedFileSize);
        if (originalFileSize != 0 && convertedFileSize >= originalFileSize) {
            if (file.delete()) {
                Log.d(
                        Config.LOGTAG,
                        "original file size was smaller. deleting and processing as file");
                this.callbackHandler.setFuture(fallbackToProcessAsFile());
                return;
            } else {
                Log.d(Config.LOGTAG, "unable to delete converted file");
            }
        }
        mXmppConnectionService.getFileBackend().updateFileParams(message);
        this.callbackHandler.set(null);
    }

    @Override
    public void onTranscodeCanceled() {
        mXmppConnectionService.stopOngoingVideoTranscodingForegroundNotification();
        this.callbackHandler.setFuture(fallbackToProcessAsFile());
    }

    @Override
    public void onTranscodeFailed(@NonNull final Throwable exception) {
        mXmppConnectionService.stopOngoingVideoTranscodingForegroundNotification();
        Log.d(Config.LOGTAG, "video transcoding failed", exception);
        this.callbackHandler.setFuture(fallbackToProcessAsFile());
    }

    @Override
    public void run() {
        final var messageUuid = FileBackend.getMessageUuid(mXmppConnectionService, uri);
        if (messageUuid.isPresent()) {
            final var m =
                    DatabaseBackend.getInstance(mXmppConnectionService)
                            .getIndividualMessage(messageUuid.get());
            final var storageLocation = m != null ? m.getRelativeFilePath() : null;
            if (storageLocation != null) {
                final var sanityCheck =
                        FileBackend.getUriForFile(mXmppConnectionService, storageLocation.file());
                if (sanityCheck.getPath() != null && sanityCheck.getPath().equals(uri.getPath())) {
                    Log.d(Config.LOGTAG, "using existing file " + storageLocation);
                    message.setRelativeFilePath(storageLocation);
                    mXmppConnectionService.getFileBackend().updateFileParams(message);
                    return;
                }
            }
        }
        if (this.isVideoMessage()) {
            try {
                processAsVideo();
                awaitCallbackOrFallback();
            } catch (final FileNotFoundException e) {
                processAsFile();
            }
        } else {
            processAsFile();
        }
    }

    private void awaitCallbackOrFallback() {
        Log.d(Config.LOGTAG, "awaiting callback");
        try {
            callbackHandler.get();
        } catch (final Exception e) {
            Log.e(Config.LOGTAG, "awaiting callback or fallback failed", e);
        }
    }
}
