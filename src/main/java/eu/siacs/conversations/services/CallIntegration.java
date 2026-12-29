package eu.siacs.conversations.services;

import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.OutcomeReceiver;
import android.telecom.CallAudioState;
import android.telecom.CallEndpoint;
import android.telecom.CallEndpointException;
import android.telecom.Connection;
import android.telecom.DisconnectCause;
import android.telecom.VideoProfile;
import android.util.Log;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.preference.PreferenceManager;
import com.google.common.base.Strings;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Iterables;
import com.google.common.collect.Lists;
import eu.siacs.conversations.AppSettings;
import eu.siacs.conversations.Config;
import eu.siacs.conversations.R;
import eu.siacs.conversations.ui.util.MainThreadExecutor;
import eu.siacs.conversations.xmpp.Jid;
import eu.siacs.conversations.xmpp.jingle.Media;
import eu.siacs.conversations.xmpp.manager.JingleManager;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class CallIntegration extends Connection {

    /**
     * Samsung Galaxy Tab A claims to have FEATURE_CONNECTION_SERVICE but then throws
     * SecurityException when invoking placeCall(). Both Stock and LineageOS have this problem.
     *
     * <p>Lenovo Yoga Smart Tab YT-X705F claims to have FEATURE_CONNECTION_SERVICE but throws
     * SecurityException
     */
    private static final List<String> BROKEN_DEVICE_MODELS =
            Arrays.asList("gtaxlwifi", "a5y17lte", "YT-X705F", "HWAGS2");

    /**
     * all Realme devices at least up to and including Android 11 are broken
     *
     * <p>we are relatively sure that old Oppo devices are broken too. We get reports of 'number not
     * sent' from Oppo R15x (Android 10)
     *
     * <p>OnePlus 6 (Android 8.1-11) Device is buggy and always starts the OS call screen even
     * though we want to be self managed
     *
     * <p>a bunch of OnePlus devices are broken in other ways
     */
    private static final List<String> BROKEN_MANUFACTURES_UP_TO_11 =
            Arrays.asList("realme", "oppo", "oneplus");

    public static final int DEFAULT_TONE_VOLUME = 60;

    private final Context context;

    private final AppRTCAudioManager appRTCAudioManager;
    private final TransactionalCallIntegration transactionalIntegration;
    private AudioDevice initialAudioDevice = null;

    private static final long STARTUP_SOUND_ROUTE_TIMEOUT_MS = 650;
    private static final String CALL_OUTPUT_DEFAULT = "call_output_default";
    private static final String CALL_OUTPUT_HISTORY = "call_output_recent";
    private final CallRouteHistory.Sample routeSample = new CallRouteHistory.Sample();
    private final Handler callAudioHandler = new Handler(Looper.getMainLooper());
    private final Object startupSoundLock = new Object();
    private final Runnable startupSoundTimeout = () -> flushStartupSound(true);
    private CallSoundCue pendingStartupSound;
    private boolean startupSoundWaitElapsed;
    private volatile AudioDevice observedAudioDevice = AudioDevice.NONE;
    private volatile AudioDevice startupTarget = AudioDevice.NONE;
    private volatile boolean usingHeadsetPriority;
    private volatile boolean isAudioRoutingRequested = false;
    private volatile boolean userSelectedRoute;
    private boolean hasActiveVoiceSample;
    private final AtomicBoolean initialAudioDeviceConfigured = new AtomicBoolean(false);
    private final AtomicBoolean delayedDestructionInitiated = new AtomicBoolean(false);
    private final AtomicBoolean isDestroyed = new AtomicBoolean(false);

    private List<CallEndpoint> availableEndpoints = Collections.emptyList();
    private boolean isMicrophoneEnabled = true;

    private Callback callback = null;
    private final ExperimentalCallSounds experimentalSounds;
    private final CallSoundCue incomingCue;
    private volatile boolean experimentalFailed;
    private volatile Runnable incomingSoundFallback;
    private volatile boolean endingSoundRequested;

    public void callSound(final CallSoundCue cue) {
        if (experimentalSounds == null || experimentalFailed || endingSoundRequested) return;
        synchronized (startupSoundLock) {
            if (startupRouteReady() || !isStartupCue(cue)) {
                clearStartupSound();
                experimentalSounds.play(cue);
            } else if (pendingStartupSound == null || cue.getRank() > pendingStartupSound.getRank()) {
                if (pendingStartupSound == null) {
                    startupSoundWaitElapsed = false;
                    callAudioHandler.postDelayed(
                            startupSoundTimeout, STARTUP_SOUND_ROUTE_TIMEOUT_MS);
                }
                pendingStartupSound = cue;
            }
        }
    }

    private static boolean isStartupCue(final CallSoundCue cue) {
        return cue == CallSoundCue.DISCOVERING || cue == CallSoundCue.CALLING
                || cue == CallSoundCue.RINGING || cue == CallSoundCue.CONNECTING;
    }

    private boolean startupRouteReady() {
        final var actual = observedAudioDevice;
        return actual != AudioDevice.NONE
                && (userSelectedRoute || (initialAudioDeviceConfigured.get() && startupTarget == actual));
    }

    private void clearStartupSound() {
        callAudioHandler.removeCallbacks(startupSoundTimeout);
        pendingStartupSound = null;
    }

    private void flushStartupSound(final boolean fallback) {
        synchronized (startupSoundLock) {
            if (pendingStartupSound == null || endingSoundRequested || isDestroyed()) return;
            startupSoundWaitElapsed |= fallback;
            // Do not spill a tone to the phone while a headset route is still being negotiated.
            if (!startupRouteReady()
                    && !(startupSoundWaitElapsed && !usingHeadsetPriority
                            && observedAudioDevice != AudioDevice.NONE)) return;
            final var cue = pendingStartupSound;
            clearStartupSound();
            if (!experimentalFailed) experimentalSounds.play(cue);
        }
    }

    boolean hasExperimentalCallSounds() {
        return experimentalSounds != null && !experimentalFailed;
    }

    boolean startExperimentalRinging(final Runnable fallback) {
        if (experimentalSounds == null || experimentalFailed) return false;
        incomingSoundFallback = fallback;
        return experimentalSounds.play(incomingCue);
    }

    void silenceExperimentalRinging() {
        if (experimentalSounds != null) experimentalSounds.silence();
    }

    private boolean endExperimentalSound() {
        if (experimentalSounds == null || experimentalFailed) return false;
        endingSoundRequested = true;
        synchronized (startupSoundLock) {
            clearStartupSound();
            return experimentalSounds.play(CallSoundCue.ENDING);
        }
    }

    private void onExperimentalSoundFailure() {
        experimentalFailed = true;
        if (endingSoundRequested || getState() == STATE_DISCONNECTED) return;
        setRingbackRequested(true);
        if (getState() == STATE_RINGING && incomingSoundFallback != null) {
            incomingSoundFallback.run();
        } else if (getState() == STATE_DIALING && notSelfManaged(context)) {
            requireAppRtcAudioManager().startRingBack();
        } else if (getState() == STATE_ACTIVE) {
            startTone(DEFAULT_TONE_VOLUME, ToneGenerator.TONE_CDMA_ANSWER, 100);
        }
    }

    public CallIntegration(final Context context) {
        this.context = context.getApplicationContext();
        if (selfManaged()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setConnectionProperties(Connection.PROPERTY_SELF_MANAGED);
            } else {
                throw new AssertionError(
                        "Trying to set connection properties on unsupported version");
            }
            this.appRTCAudioManager = null;
        } else {
            this.appRTCAudioManager = new AppRTCAudioManager(context);
            this.appRTCAudioManager.setAudioManagerEvents(this::onAudioDeviceChanged);
        }
        final var settings = new AppSettings(this.context);
        experimentalSounds = settings.useExperimentalCallSounds()
                ? new ExperimentalCallSounds(this.context, this::onExperimentalSoundFailure) : null;
        incomingCue = settings.useCalmCallRingtone() ? CallSoundCue.CALM : CallSoundCue.BRIGHT;
        if (this.appRTCAudioManager != null && experimentalSounds != null) {
            this.appRTCAudioManager.setCallSoundFocusListener(experimentalSounds::onCallFocusChanged);
        }
        setRingbackRequested(experimentalSounds == null);
        setConnectionCapabilities(CAPABILITY_MUTE | CAPABILITY_RESPOND_VIA_TEXT);
        this.transactionalIntegration =
                Build.VERSION.SDK_INT >= 35
                                && hasSystemFeature(context)
                                && new AppSettings(context).isCallIntegration()
                        ? new TransactionalCallIntegration(this.context, this)
                        : null;
    }

    public void setCallback(final Callback callback) {
        this.callback = callback;
    }

    @Override
    public void onShowIncomingCallUi() {
        Log.d(Config.LOGTAG, "onShowIncomingCallUi");
        this.callback.onCallIntegrationShowIncomingCallUi();
    }

    @Override
    public void onAnswer() {
        this.callback.onCallIntegrationAnswer();
    }

    @Override
    public void onDisconnect() {
        Log.d(Config.LOGTAG, "onDisconnect()");
        this.callback.onCallIntegrationDisconnect();
    }

    @Override
    public void onReject() {
        this.callback.onCallIntegrationReject();
    }

    @Override
    public void onReject(final String replyMessage) {
        Log.d(Config.LOGTAG, "onReject(" + replyMessage + ")");
        this.callback.onCallIntegrationReject();
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    @Override
    public void onAvailableCallEndpointsChanged(@NonNull List<CallEndpoint> availableEndpoints) {
        Log.d(Config.LOGTAG, "onAvailableCallEndpointsChanged(" + availableEndpoints + ")");
        this.availableEndpoints = availableEndpoints;
        this.onAudioDeviceChanged(
                getAudioDeviceUpsideDownCake(getCurrentCallEndpoint()),
                ImmutableSet.copyOf(
                        Lists.transform(
                                availableEndpoints,
                                CallIntegration::getAudioDeviceUpsideDownCake)));
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    @Override
    public void onCallEndpointChanged(@NonNull final CallEndpoint callEndpoint) {
        Log.d(Config.LOGTAG, "onCallEndpointChanged()");
        this.onAudioDeviceChanged(
                getAudioDeviceUpsideDownCake(callEndpoint),
                ImmutableSet.copyOf(
                        Lists.transform(
                                this.availableEndpoints,
                                CallIntegration::getAudioDeviceUpsideDownCake)));
    }

    @Override
    public void onCallAudioStateChanged(final CallAudioState state) {
        if (selfManaged() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                && !availableEndpoints.isEmpty()) {
            Log.d(Config.LOGTAG, "ignoring onCallAudioStateChange() on Upside Down Cake");
            return;
        }
        setMicrophoneEnabled(!state.isMuted());
        Log.d(Config.LOGTAG, "onCallAudioStateChange(" + state + ")");
        this.onAudioDeviceChanged(getAudioDeviceOreo(state), getAudioDevicesOreo(state));
    }

    @Override
    public void onMuteStateChanged(final boolean isMuted) {
        Log.d(Config.LOGTAG, "onMuteStateChanged(" + isMuted + ")");
        setMicrophoneEnabled(!isMuted);
    }

    private void setMicrophoneEnabled(final boolean enabled) {
        this.isMicrophoneEnabled = enabled;
        this.callback.onCallIntegrationMicrophoneEnabled(enabled);
    }

    public boolean isMicrophoneEnabled() {
        return this.isMicrophoneEnabled;
    }

    public Set<AudioDevice> getAudioDevices() {
        if (usesTransactionalIntegration()) {
            return transactionalIntegration.getAudioDevices();
        }
        if (notSelfManaged(context)) {
            return getAudioDevicesFallback();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return getAudioDevicesUpsideDownCake();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return getAudioDevicesOreo();
        } else {
            throw new AssertionError("Trying to get audio devices on unsupported version");
        }
    }

    public AudioDevice getSelectedAudioDevice() {
        if (usesTransactionalIntegration()) {
            return transactionalIntegration.getSelectedAudioDevice();
        }
        if (notSelfManaged(context)) {
            return getAudioDeviceFallback();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return getAudioDeviceUpsideDownCake();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return getAudioDeviceOreo();
        } else {
            throw new AssertionError("Trying to get selected audio device on unsupported version");
        }
    }

    public void setAudioDevice(final AudioDevice audioDevice) {
        userSelectedRoute = true;
        applyAudioDevice(audioDevice);
    }

    private void applyAudioDevice(final AudioDevice audioDevice) {
        if (usesTransactionalIntegration()) {
            transactionalIntegration.selectAudioDevice(audioDevice);
            return;
        }
        if (notSelfManaged(context)) {
            setAudioDeviceFallback(audioDevice);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            setAudioDeviceUpsideDownCake(audioDevice);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            setAudioDeviceOreo(audioDevice);
        } else {
            throw new AssertionError("Trying to set audio devices on unsupported version");
        }
    }

    public void setAudioDeviceWhenAvailable(final AudioDevice audioDevice) {
        final var available = getAudioDevices();
        if (!userSelectedRoute && available.contains(audioDevice)
                && !available.contains(AudioDevice.BLUETOOTH)
                && !available.contains(AudioDevice.WIRED_HEADSET)) {
            this.applyAudioDevice(audioDevice);
        } else {
            Log.d(
                    Config.LOGTAG,
                    "application requested to switch to "
                            + audioDevice
                            + " but we won't because available devices are "
                            + available);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private Set<AudioDevice> getAudioDevicesUpsideDownCake() {
        if (availableEndpoints.isEmpty()) return getAudioDevicesOreo();
        return ImmutableSet.copyOf(
                Lists.transform(
                        this.availableEndpoints, CallIntegration::getAudioDeviceUpsideDownCake));
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private AudioDevice getAudioDeviceUpsideDownCake() {
        final var endpoint = getCurrentCallEndpoint();
        return endpoint == null ? getAudioDeviceOreo() : getAudioDeviceUpsideDownCake(endpoint);
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private static AudioDevice getAudioDeviceUpsideDownCake(final CallEndpoint callEndpoint) {
        if (callEndpoint == null) {
            return AudioDevice.NONE;
        }
        final var endpointType = callEndpoint.getEndpointType();
        return switch (endpointType) {
            case CallEndpoint.TYPE_BLUETOOTH -> AudioDevice.BLUETOOTH;
            case CallEndpoint.TYPE_EARPIECE -> AudioDevice.EARPIECE;
            case CallEndpoint.TYPE_SPEAKER -> AudioDevice.SPEAKER_PHONE;
            case CallEndpoint.TYPE_WIRED_HEADSET -> AudioDevice.WIRED_HEADSET;
            case CallEndpoint.TYPE_STREAMING -> AudioDevice.STREAMING;
            case CallEndpoint.TYPE_UNKNOWN -> AudioDevice.NONE;
            default -> throw new IllegalStateException("Unknown endpoint type " + endpointType);
        };
    }

    @RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private void setAudioDeviceUpsideDownCake(final AudioDevice audioDevice) {
        final var callEndpointOptional =
                Iterables.tryFind(
                        this.availableEndpoints,
                        e -> getAudioDeviceUpsideDownCake(e) == audioDevice);
        if (callEndpointOptional.isPresent()) {
            final var endpoint = callEndpointOptional.get();
            requestCallEndpointChange(
                    endpoint,
                    MainThreadExecutor.getInstance(),
                    new OutcomeReceiver<Void, CallEndpointException>() {
                        @Override public void onResult(Void result) {
                            Log.d(Config.LOGTAG, "switched to endpoint " + endpoint);
                        }

                        @Override public void onError(CallEndpointException error) {
                            Log.w(Config.LOGTAG, "Could not change call endpoint", error);
                            Toast.makeText(context, R.string.call_audio_route_failed, Toast.LENGTH_SHORT).show();
                        }
                    });
        } else {
            Log.w(Config.LOGTAG, "no endpoint found matching " + audioDevice);
            if (getAudioDevicesOreo().contains(audioDevice)) {
                setAudioDeviceOreo(audioDevice);
            } else {
                Toast.makeText(context, R.string.call_audio_route_failed, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private Set<AudioDevice> getAudioDevicesOreo() {
        final var audioState = getCallAudioState();
        if (audioState == null) {
            Log.d(
                    Config.LOGTAG,
                    "no CallAudioState available. returning empty set for audio devices");
            return Collections.emptySet();
        }
        return getAudioDevicesOreo(audioState);
    }

    private static Set<AudioDevice> getAudioDevicesOreo(final CallAudioState callAudioState) {
        final ImmutableSet.Builder<AudioDevice> supportedAudioDevicesBuilder =
                new ImmutableSet.Builder<>();
        final var supportedRouteMask = callAudioState.getSupportedRouteMask();
        if ((supportedRouteMask & CallAudioState.ROUTE_BLUETOOTH)
                == CallAudioState.ROUTE_BLUETOOTH) {
            supportedAudioDevicesBuilder.add(AudioDevice.BLUETOOTH);
        }
        if ((supportedRouteMask & CallAudioState.ROUTE_EARPIECE) == CallAudioState.ROUTE_EARPIECE) {
            supportedAudioDevicesBuilder.add(AudioDevice.EARPIECE);
        }
        if ((supportedRouteMask & CallAudioState.ROUTE_SPEAKER) == CallAudioState.ROUTE_SPEAKER) {
            supportedAudioDevicesBuilder.add(AudioDevice.SPEAKER_PHONE);
        }
        if ((supportedRouteMask & CallAudioState.ROUTE_WIRED_HEADSET)
                == CallAudioState.ROUTE_WIRED_HEADSET) {
            supportedAudioDevicesBuilder.add(AudioDevice.WIRED_HEADSET);
        }
        return supportedAudioDevicesBuilder.build();
    }

    private AudioDevice getAudioDeviceOreo() {
        final var audioState = getCallAudioState();
        if (audioState == null) {
            Log.d(Config.LOGTAG, "no CallAudioState available. returning NONE as audio device");
            return AudioDevice.NONE;
        }
        return getAudioDeviceOreo(audioState);
    }

    private static AudioDevice getAudioDeviceOreo(final CallAudioState audioState) {
        // technically we get a mask here; maybe we should query the mask instead
        return switch (audioState.getRoute()) {
            case CallAudioState.ROUTE_BLUETOOTH -> AudioDevice.BLUETOOTH;
            case CallAudioState.ROUTE_EARPIECE -> AudioDevice.EARPIECE;
            case CallAudioState.ROUTE_SPEAKER -> AudioDevice.SPEAKER_PHONE;
            case CallAudioState.ROUTE_WIRED_HEADSET -> AudioDevice.WIRED_HEADSET;
            default -> AudioDevice.NONE;
        };
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    private void setAudioDeviceOreo(final AudioDevice audioDevice) {
        switch (audioDevice) {
            case EARPIECE -> setAudioRoute(CallAudioState.ROUTE_EARPIECE);
            case BLUETOOTH -> setAudioRoute(CallAudioState.ROUTE_BLUETOOTH);
            case WIRED_HEADSET -> setAudioRoute(CallAudioState.ROUTE_WIRED_HEADSET);
            case SPEAKER_PHONE -> setAudioRoute(CallAudioState.ROUTE_SPEAKER);
        }
    }

    private Set<AudioDevice> getAudioDevicesFallback() {
        return requireAppRtcAudioManager().getAudioDevices();
    }

    private AudioDevice getAudioDeviceFallback() {
        final var audioDevice = requireAppRtcAudioManager().getSelectedAudioDevice();
        return audioDevice == null ? AudioDevice.NONE : audioDevice;
    }

    private void setAudioDeviceFallback(final AudioDevice audioDevice) {
        final var audioManager = requireAppRtcAudioManager();
        audioManager.executeOnMain(() -> audioManager.selectAudioDevice(audioDevice));
    }

    @NonNull
    private AppRTCAudioManager requireAppRtcAudioManager() {
        if (this.appRTCAudioManager == null) {
            throw new IllegalStateException(
                    "You are trying to access the fallback audio manager on a modern device");
        }
        return this.appRTCAudioManager;
    }

    @Override
    public void onSilence() {
        this.callback.onCallIntegrationSilence();
    }

    @Override
    public void onStateChanged(final int state) {
        Log.d(Config.LOGTAG, "onStateChanged(" + state + ")");
        if (transactionalIntegration != null) {
            transactionalIntegration.onStateChanged(state);
            if (state == STATE_DISCONNECTED && callback != null) {
                callback.onCallIntegrationTelecomStopped();
            }
        }
        if (notSelfManaged(context)) {
            if (state == STATE_DIALING && (experimentalSounds == null || experimentalFailed)) {
                requireAppRtcAudioManager().startRingBack();
            } else {
                requireAppRtcAudioManager().stopRingBack();
            }
        }
        if (state == STATE_ACTIVE) {
            if (!hasActiveVoiceSample && !VideoProfile.isVideo(getVideoState())) {
                hasActiveVoiceSample = true;
                routeSample.start(SystemClock.elapsedRealtime(), observedAudioDevice != AudioDevice.NONE,
                        observedAudioDevice == AudioDevice.SPEAKER_PHONE);
            }
            if (experimentalSounds == null || experimentalFailed) {
                startTone(DEFAULT_TONE_VOLUME, ToneGenerator.TONE_CDMA_ANSWER, 100);
            } else {
                callSound(CallSoundCue.ACCEPTED);
            }
        } else if (state == STATE_DISCONNECTED) {
            final Boolean speaker = routeSample.finish(SystemClock.elapsedRealtime());
            if (speaker != null && !VideoProfile.isVideo(getVideoState())) {
                final var preferences = PreferenceManager.getDefaultSharedPreferences(context);
                preferences.edit().putString(CALL_OUTPUT_HISTORY,
                        CallRouteHistory.append(preferences.getString(CALL_OUTPUT_HISTORY, ""), speaker)).apply();
            }
            synchronized (startupSoundLock) {
                clearStartupSound();
            }
            final var audioManager = this.appRTCAudioManager;
            if (audioManager != null && !usesTransactionalIntegration()) {
                audioManager.executeOnMain(audioManager::stop);
            }
        }
    }

    public void success() {
        Log.d(Config.LOGTAG, "CallIntegration.success()");
        if (!endExperimentalSound()) startTone(DEFAULT_TONE_VOLUME, ToneGenerator.TONE_CDMA_CONFIRM, 600);
        this.destroyWithDelay(new DisconnectCause(DisconnectCause.LOCAL, null), 600);
    }

    public void accepted() {
        Log.d(Config.LOGTAG, "CallIntegration.accepted()");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            this.destroyWith(new DisconnectCause(DisconnectCause.ANSWERED_ELSEWHERE, null));
        } else {
            this.destroyWith(new DisconnectCause(DisconnectCause.CANCELED, null));
        }
    }

    public void error() {
        Log.d(Config.LOGTAG, "CallIntegration.error()");
        if (!endExperimentalSound()) startTone(DEFAULT_TONE_VOLUME, ToneGenerator.TONE_CDMA_CONFIRM, 600);
        this.destroyWithDelay(new DisconnectCause(DisconnectCause.ERROR, null), 600);
    }

    public void retracted() {
        Log.d(Config.LOGTAG, "CallIntegration.retracted()");
        endExperimentalSound();
        // an alternative cause would be LOCAL
        this.destroyWith(new DisconnectCause(DisconnectCause.CANCELED, null));
    }

    public void rejected() {
        Log.d(Config.LOGTAG, "CallIntegration.rejected()");
        endExperimentalSound();
        this.destroyWith(new DisconnectCause(DisconnectCause.REJECTED, null));
    }

    public void busy() {
        Log.d(Config.LOGTAG, "CallIntegration.busy()");
        if (!endExperimentalSound()) startTone(80, ToneGenerator.TONE_CDMA_NETWORK_BUSY, 2500);
        this.destroyWithDelay(new DisconnectCause(DisconnectCause.BUSY, null), 2500);
    }

    private void destroyWithDelay(final DisconnectCause disconnectCause, final int delay) {
        if (this.delayedDestructionInitiated.compareAndSet(false, true)) {
            JingleManager.SCHEDULED_EXECUTOR_SERVICE.schedule(
                    () -> {
                        this.setDisconnected(disconnectCause);
                        this.destroyCallIntegration();
                    },
                    delay,
                    TimeUnit.MILLISECONDS);
        } else {
            Log.w(Config.LOGTAG, "CallIntegration destruction has already been scheduled!");
        }
    }

    private void destroyWith(final DisconnectCause disconnectCause) {
        if (this.getState() == STATE_DISCONNECTED || this.delayedDestructionInitiated.get()) {
            Log.d(Config.LOGTAG, "CallIntegration has already been destroyed");
            return;
        }
        this.setDisconnected(disconnectCause);
        this.destroyCallIntegration();
        Log.d(Config.LOGTAG, "destroyed!");
    }

    private void startTone(final int volume, final int toneType, final int durationMs) {
        final ToneGenerator toneGenerator;
        try {
            toneGenerator = new ToneGenerator(AudioManager.STREAM_VOICE_CALL, volume);
        } catch (final RuntimeException e) {
            Log.e(Config.LOGTAG, "could not initialize tone generator", e);
            return;
        }
        toneGenerator.startTone(toneType, durationMs);
    }

    public static Uri address(final Jid contact) {
        return Uri.parse(String.format("xmpp:%s", contact.toString()));
    }

    public void verifyDisconnected() {
        if (this.getState() == STATE_DISCONNECTED || this.delayedDestructionInitiated.get()) {
            return;
        }
        throw new AssertionError("CallIntegration has not been disconnected");
    }

    void onAudioDeviceChanged(
            final CallIntegration.AudioDevice selectedAudioDevice,
            final Set<CallIntegration.AudioDevice> availableAudioDevices) {
        observedAudioDevice = selectedAudioDevice == null ? AudioDevice.NONE : selectedAudioDevice;
        routeSample.route(SystemClock.elapsedRealtime(), observedAudioDevice != AudioDevice.NONE,
                observedAudioDevice == AudioDevice.SPEAKER_PHONE);
        if (isAudioRoutingRequested) {
            configureInitialAudioDevice(availableAudioDevices);
        }
        flushStartupSound(false);
        final var callback = this.callback;
        if (callback != null) {
            callback.onAudioDeviceChanged(observedAudioDevice, availableAudioDevices);
        }
    }

    private void configureInitialAudioDevice(final Set<AudioDevice> availableAudioDevices) {
        if (initialAudioDevice == null || availableAudioDevices.isEmpty() || userSelectedRoute
                || initialAudioDeviceConfigured.get()) return;
        final var target = CallAudioRoutePolicy.choose(
                availableAudioDevices, AudioDevice.NONE, initialAudioDevice);
        if (target == AudioDevice.NONE) return;
        startupTarget = target;
        usingHeadsetPriority = target == AudioDevice.BLUETOOTH || target == AudioDevice.WIRED_HEADSET;
        if (initialAudioDeviceConfigured.compareAndSet(false, true)
                && (usesTransactionalIntegration() || selfManaged())
                && observedAudioDevice != target) {
            applyAudioDevice(target);
        }
    }

    private boolean selfManaged() {
        return selfManaged(context);
    }

    public static boolean selfManagedAvailable(final Context context) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && Build.VERSION.SDK_INT < 35
                && hasSystemFeature(context)
                && isDeviceModelSupported();
    }

    public static boolean systemIntegrationAvailable(final Context context) {
        return selfManagedAvailable(context)
                || (Build.VERSION.SDK_INT >= 35 && hasSystemFeature(context));
    }

    public static boolean selfManaged(final Context context) {
        return selfManagedAvailable(context) && new AppSettings(context).isCallIntegration();
    }

    public static boolean hasSystemFeature(final Context context) {
        final var packageManager = context.getPackageManager();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return packageManager.hasSystemFeature(PackageManager.FEATURE_TELECOM);
        } else {
            //noinspection deprecation
            return packageManager.hasSystemFeature(PackageManager.FEATURE_CONNECTION_SERVICE);
        }
    }

    private static boolean isDeviceModelSupported() {
        final var manufacturer = Strings.nullToEmpty(Build.MANUFACTURER).toLowerCase(Locale.ROOT);
        if (BROKEN_DEVICE_MODELS.contains(Build.DEVICE)) {
            return false;
        }
        if (BROKEN_MANUFACTURES_UP_TO_11.contains(manufacturer)
                && Build.VERSION.SDK_INT <= Build.VERSION_CODES.R) {
            return false;
        }
        // we only know of one Umidigi device (BISON_GT2_5G) that doesn't work (audio is not being
        // routed properly) However with those devices being extremely rare it's impossible to gauge
        // how many might be effected and no Naomi Wu around to clarify with the company directly
        if ("umidigi".equals(manufacturer) && Build.VERSION.SDK_INT <= Build.VERSION_CODES.S) {
            return false;
        }
        // SailfishOS's AppSupport do not support Call Integration
        return !Build.MODEL.endsWith("(AppSupport)");
    }

    public static boolean notSelfManaged(final Context context) {
        return !selfManaged(context);
    }

    public void setInitialAudioDevice(final AudioDevice audioDevice) {
        Log.d(Config.LOGTAG, "setInitialAudioDevice(" + audioDevice + ")");
        this.initialAudioDevice = audioDevice == AudioDevice.EARPIECE
                ? preferredVoiceAudioDevice() : audioDevice;
    }

    private AudioDevice preferredVoiceAudioDevice() {
        final var preferences = PreferenceManager.getDefaultSharedPreferences(context);
        return switch (preferences.getString(CALL_OUTPUT_DEFAULT, "auto")) {
            case "speaker" -> AudioDevice.SPEAKER_PHONE;
            case "earpiece" -> AudioDevice.EARPIECE;
            default -> CallRouteHistory.prefersSpeaker(preferences.getString(CALL_OUTPUT_HISTORY, ""))
                    ? AudioDevice.SPEAKER_PHONE : AudioDevice.EARPIECE;
        };
    }

    public void startOutgoingAudioRouting() {
        startAudioRouting();
        if (usesTransactionalIntegration()) {
            // Register with Telecom at device discovery, before the first communication tone.
            // Do not invent a signaling state or start legacy ringback.
            transactionalIntegration.onStateChanged(STATE_DIALING);
        }
    }

    public void startAudioRouting() {
        this.isAudioRoutingRequested = true;
        if (usesTransactionalIntegration()) {
            configureInitialAudioDevice(transactionalIntegration.getAudioDevices());
            return; // Core-Telecom owns audio focus and routing for this call.
        }
        if (selfManaged()) {
            final var devices = getAudioDevices();
            if (devices.isEmpty()) {
                return;
            }
            configureInitialAudioDevice(devices);
            return;
        }
        final var audioManager = requireAppRtcAudioManager();
        audioManager.executeOnMain(
                () -> {
                    if (!audioManager.isRunning() && initialAudioDevice != null) {
                        audioManager.setDefaultAudioDevice(initialAudioDevice);
                    }
                    audioManager.start();
                    this.onAudioDeviceChanged(
                            audioManager.getSelectedAudioDevice(), audioManager.getAudioDevices());
                });
    }

    private void destroyCallIntegration() {
        incomingSoundFallback = null;
        if (experimentalSounds != null && !endingSoundRequested) experimentalSounds.close();
        if (transactionalIntegration != null) {
            transactionalIntegration.onStateChanged(STATE_DISCONNECTED);
        }
        super.destroy();
        this.isDestroyed.set(true);
    }

    public boolean isDestroyed() {
        return this.isDestroyed.get();
    }

    private boolean usesTransactionalIntegration() {
        return transactionalIntegration != null && !transactionalIntegration.getFailed();
    }

    void onTransactionalIntegrationFailed() {
        if (isAudioRoutingRequested && getState() != STATE_DISCONNECTED && !isDestroyed()) {
            initialAudioDeviceConfigured.set(false);
            observedAudioDevice = AudioDevice.NONE;
            startAudioRouting();
        }
    }

    void onTransactionalCallStarted() {
        if (callback != null) callback.onCallIntegrationTelecomStarted();
    }

    public enum AudioDevice {
        NONE,
        SPEAKER_PHONE,
        WIRED_HEADSET,
        EARPIECE,
        BLUETOOTH,
        STREAMING
    }

    public static AudioDevice initialAudioDevice(final Set<Media> media) {
        if (Media.audioOnly(media)) {
            return AudioDevice.EARPIECE;
        } else {
            return AudioDevice.SPEAKER_PHONE;
        }
    }

    public interface Callback {
        default void onCallIntegrationTelecomStarted() {}

        default void onCallIntegrationTelecomStopped() {}

        void onCallIntegrationShowIncomingCallUi();

        void onCallIntegrationDisconnect();

        void onAudioDeviceChanged(
                CallIntegration.AudioDevice selectedAudioDevice,
                Set<CallIntegration.AudioDevice> availableAudioDevices);

        void onCallIntegrationReject();

        void onCallIntegrationAnswer();

        void onCallIntegrationSilence();

        void onCallIntegrationMicrophoneEnabled(boolean enabled);
    }
}
