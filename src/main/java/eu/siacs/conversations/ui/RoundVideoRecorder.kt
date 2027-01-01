package eu.siacs.conversations.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import eu.siacs.conversations.R
import eu.siacs.conversations.entities.Message
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun Message.isRoundVideo(): Boolean {
    if (mimeType?.startsWith("video/") != true) return false
    val name = fileParams.url?.let { android.net.Uri.parse(it).lastPathSegment }
    return isRoundVideoFilename(name) || isRoundVideoFilename(relativeFilePath?.file()?.name)
}

private fun isRoundVideoFilename(name: String?) =
    name?.matches(Regex("impulse-circle-[0-9a-f-]{36}\\.mp4")) == true

@OptIn(ExperimentalSharedTransitionApi::class)
internal val LocalRoundVideoTransition = staticCompositionLocalOf<SharedTransitionScope?> { null }

internal class RoundVideoControls {
    var elapsed by mutableLongStateOf(0L)
    var levels by mutableStateOf(emptyList<Float>())
    var paused by mutableStateOf(false)
    var canToggle by mutableStateOf(false)
    var canSend by mutableStateOf(false)
    var canPreview by mutableStateOf(false)
    var playing by mutableStateOf(false)
    var previewProgress by mutableFloatStateOf(0f)
    var bounds by mutableStateOf(Rect.Zero)
    var onDiscard: () -> Unit = {}
    var onVoice: () -> Unit = {}
    var onToggle: () -> Unit = {}
    var onSend: () -> Unit = {}
    var onPreview: () -> Unit = {}
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.roundVideoComposer(state: ConversationScreenState): Modifier {
    val scope = LocalRoundVideoTransition.current ?: return this
    return with(scope) {
        this@roundVideoComposer.onGloballyPositioned {
            state.roundVideoControls.bounds = it.boundsInWindow()
        }.renderInSharedTransitionScopeOverlay(2f) { state.roundVideoOpen.value }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun RoundVideoEntry(state: ConversationScreenState, available: Boolean, onOpen: () -> Unit) {
    val scope = LocalRoundVideoTransition.current
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        AnimatedVisibility(visible = !state.roundVideoOpen.value, enter = EnterTransition.None, exit = ExitTransition.None) {
            val bounds = with(scope ?: return@AnimatedVisibility) {
                Modifier.sharedBounds(
                    rememberSharedContentState("round-video"), this@AnimatedVisibility,
                    boundsTransform = { _, _ -> spring(dampingRatio = 0.8f, stiffness = 380f) },
                )
            }
            IconButton(onClick = onOpen, enabled = available, modifier = bounds) {
                Icon(painterResource(R.drawable.ic_videocam_24dp), stringResource(R.string.round_video))
            }
        }
        AnimatedVisibility(
            visible = state.roundVideoOpen.value,
            enter = scaleIn(initialScale = 0.35f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 530f)) +
                fadeIn(tween(110)),
            exit = scaleOut(targetScale = 0.35f, animationSpec = tween(130)) + fadeOut(tween(100)),
        ) {
            IconButton(onClick = { state.roundVideoControls.onVoice() }) {
                Icon(painterResource(R.drawable.ic_mic_24dp), stringResource(R.string.recording_resume))
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun RoundVideoOverlay(state: ConversationScreenState, listener: ConversationScreenListener) {
    val scope = LocalRoundVideoTransition.current ?: return
    val open = state.roundVideoOpen.value
    AnimatedVisibility(open, enter = EnterTransition.None, exit = ExitTransition.None) {
        val bounds = with(scope) {
            Modifier.sharedBounds(
                rememberSharedContentState("round-video"), this@AnimatedVisibility,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.8f, stiffness = 380f) },
            )
        }
        RoundVideoContent(
            open, bounds, state.roundVideoControls,
            onExit = listener::onCloseRoundVideo,
            suspendCamera = { state.roundVideoOpen.value = false },
            send = { file ->
                state.roundVideoOpen.value = false
                listener.onSendRoundVideo(file)
            },
        )
    }
}

private const val RoundVideoLimitMs = 60_000L

@Composable
@androidx.annotation.OptIn(androidx.camera.video.ExperimentalPersistentRecording::class)
private fun RoundVideoContent(
    open: Boolean,
    bounds: Modifier,
    controls: RoundVideoControls,
    onExit: (resumeVoice: Boolean) -> Unit,
    suspendCamera: () -> Unit,
    send: (File) -> Unit,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    val permissions = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
    fun hasPermissions() = permissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
    var permitted by remember { mutableStateOf(hasPermissions()) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permitted = hasPermissions()
        if (!permitted) onExit(true)
    }
    LaunchedEffect(Unit) { if (!permitted) permissionLauncher.launch(permissions) }
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var capture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var switchCamera by remember { mutableStateOf<(() -> Unit)?>(null) }
    var switchingCamera by remember { mutableStateOf(false) }
    val cameraTurn = remember { Animatable(0f) }
    val cameraBlur = remember { Animatable(0f) }
    var flipFrame by remember { mutableStateOf<Bitmap?>(null) }
    val clipMarkers = remember { mutableListOf<RoundVideoFlip>() }
    var flipClosedAt by remember { mutableStateOf<Int?>(null) }
    var lastStatusAt by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var pending by remember { mutableStateOf<File?>(null) }
    var ready by remember { mutableStateOf<File?>(null) }
    var finishing by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var completedDuration by remember { mutableLongStateOf(0L) }
    var levels by remember { mutableStateOf(List(32) { 0f }) }
    var playing by remember { mutableStateOf(false) }
    var exitAfterRecording by remember { mutableStateOf<Boolean?>(null) }
    var sendAfterRecording by remember { mutableStateOf(false) }
    fun clipPositionMs(): Int {
        val sinceStatus = if (lastStatusAt == 0L) 0L else
            (android.os.SystemClock.elapsedRealtime() - lastStatusAt).coerceIn(0L, 120L)
        return (elapsed - completedDuration + sinceStatus).coerceIn(0L, RoundVideoLimitMs).toInt()
    }
    fun finishClip(file: File) {
        if (sendAfterRecording) {
            sendAfterRecording = false
            ready = null
            send(file)
        } else ready = file
    }
    fun exit(resumeVoice: Boolean) {
        val active = recording
        if (active == null) onExit(resumeVoice)
        else {
            exitAfterRecording = resumeVoice
            active.close()
        }
    }
    BackHandler(open) { exit(true) }
    val work = rememberCoroutineScope()
    val trash = remember { Animatable(0f) }
    val ringErased = remember { Animatable(0f) }
    LaunchedEffect(ready != null, elapsed >= RoundVideoLimitMs) {
        if (ready != null && elapsed >= RoundVideoLimitMs) ringErased.animateTo(1f, tween(380))
        else ringErased.snapTo(0f)
    }

    LaunchedEffect(open) {
        if (!open) recording?.close()
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && open) {
                recording?.close()
                suspendCamera()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            recording?.close()
            pending?.delete()
            ready?.delete()
        }
    }
    DisposableEffect(owner, permitted, open) {
        var disposed = false
        var provider: ProcessCameraProvider? = null
        val preview = Preview.Builder().build().apply { surfaceProvider = previewView.surfaceProvider }
        val video = VideoCapture.withOutput(Recorder.Builder()
            .setQualitySelector(QualitySelector.from(Quality.SD)).build())
        if (permitted && open) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                if (!disposed) {
                    runCatching {
                        val camera = future.get()
                        provider = camera
                        val front = camera.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                        val rear = camera.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                        var facingFront = front
                        fun bindCamera() {
                            val selector = if (facingFront) CameraSelector.DEFAULT_FRONT_CAMERA
                                else CameraSelector.DEFAULT_BACK_CAMERA
                            camera.bindToLifecycle(owner, selector, preview, video)
                        }
                        bindCamera()
                        capture = video
                        if (front && rear) {
                            switchCamera = {
                                if (!switchingCamera) {
                                    switchingCamera = true
                                    work.launch {
                                        try {
                                            flipFrame = runCatching {
                                                previewView.bitmap?.let { Bitmap.createScaledBitmap(it, 32, 32, true) }
                                            }.getOrNull()
                                            launch { cameraBlur.animateTo(1f, tween(95)) }
                                            cameraTurn.animateTo(0.86f, tween(125))
                                            cameraBlur.snapTo(1f)
                                            if (disposed) return@launch
                                            val activeClip = recording
                                            if (activeClip != null) flipClosedAt = clipPositionMs().coerceAtLeast(1)
                                            launch {
                                                cameraTurn.animateTo(1f, tween(25))
                                                cameraTurn.snapTo(-1f)
                                                cameraTurn.animateTo(0f, tween(170))
                                            }
                                            camera.unbind(preview, video)
                                            facingFront = !facingFront
                                            try {
                                                bindCamera()
                                            } catch (_: RuntimeException) {
                                                camera.unbind(preview, video)
                                                facingFront = !facingFront
                                                bindCamera()
                                            }
                                            // Keep the opaque cover until CameraX delivers preview.
                                            delay(80)
                                            val ready = kotlinx.coroutines.withTimeoutOrNull(1_500) {
                                                while (!disposed &&
                                                    previewView.previewStreamState.value != PreviewView.StreamState.STREAMING
                                                ) {
                                                    delay(16)
                                                }
                                                !disposed
                                            }
                                            if (ready == null && !disposed) {
                                                error = true
                                                recording?.stop()
                                            }
                                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                            throw cancelled
                                        } catch (_: Exception) {
                                            error = true
                                            recording?.stop()
                                        } finally {
                                            flipClosedAt?.let { closed ->
                                                clipMarkers.add(RoundVideoFlip(closed, clipPositionMs().coerceAtLeast(closed)))
                                            }
                                            flipClosedAt = null
                                            if (!disposed && previewView.previewStreamState.value == PreviewView.StreamState.STREAMING) {
                                                cameraBlur.animateTo(0f, tween(110))
                                                flipFrame = null
                                            }
                                            switchingCamera = false
                                        }
                                    }
                                }
                            }
                        }
                    }.onFailure { error = true }
                }
            }, executor)
        }
        onDispose {
            disposed = true
            provider?.unbind(preview, video)
            capture = null
            switchCamera = null
        }
    }
    val latestOpen by rememberUpdatedState(open)
    var overlayBounds by remember { mutableStateOf(Rect.Zero) }
    fun newClip() = File(context.cacheDir, "impulse-circle-${UUID.randomUUID()}.mp4")
    fun record() {
        val video = capture ?: return
        val remaining = RoundVideoLimitMs - completedDuration
        if (remaining <= 0L) return
        val previous = ready
        val file = newClip()
        playing = false
        clipMarkers.clear()
        flipClosedAt = null
        lastStatusAt = 0L
        pending = file
        error = false
        try {
            recording = video.output.prepareRecording(
                context, FileOutputOptions.Builder(file).setDurationLimitMillis(remaining).build(),
            ).withAudioEnabled().asPersistentRecording().start(executor) { event ->
                when (event) {
                    is VideoRecordEvent.Status -> {
                        lastStatusAt = android.os.SystemClock.elapsedRealtime()
                        elapsed = (completedDuration + event.recordingStats.recordedDurationNanos / 1_000_000)
                            .coerceAtMost(RoundVideoLimitMs)
                        val amplitude = event.recordingStats.audioStats.audioAmplitude.coerceIn(0.0, 1.0)
                        levels = levels.drop(1) + amplitude.toFloat()
                    }
                    is VideoRecordEvent.Finalize -> {
                        recording = null
                        val exitRequested = exitAfterRecording
                        if (exitRequested != null) {
                            pending = null
                            file.delete()
                            onExit(exitRequested)
                            return@start
                        }
                        val reachedLimit = event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED
                        if (!latestOpen || (event.hasError() && !reachedLimit) || file.length() == 0L) {
                            pending = null
                            file.delete()
                            finishing = false
                            sendAfterRecording = false
                            elapsed = completedDuration
                            error = latestOpen && previous == null
                        } else {
                            val duration = event.recordingStats.recordedDurationNanos / 1_000_000
                            val end = duration.toInt()
                            val markers = clipMarkers.filter { it.closedAtMs < end }
                                .map { it.copy(opensAtMs = it.opensAtMs.coerceAtMost(end)) } +
                                listOfNotNull(flipClosedAt?.takeIf { it < end }?.let { RoundVideoFlip(it, end) })
                            flipClosedAt = null
                            if (previous == null) {
                                pending = null
                                finishing = false
                                completedDuration = if (reachedLimit) RoundVideoLimitMs else duration
                                elapsed = completedDuration
                                runCatching { RoundVideoFlipTimeline.append(file, markers) }
                                finishClip(file)
                            } else {
                                finishing = true
                                val joined = newClip()
                                work.launch {
                                    var transferred = false
                                    try {
                                        withContext(Dispatchers.IO) {
                                            val cut = joinRoundVideo(previous, file, joined)
                                            runCatching {
                                                RoundVideoFlipTimeline.append(joined,
                                                    RoundVideoFlipTimeline.read(previous) + markers.map { it.offsetBy(cut) })
                                            }
                                        }
                                        if (latestOpen) {
                                            transferred = true
                                            completedDuration = if (reachedLimit) RoundVideoLimitMs
                                                else (completedDuration + duration).coerceAtMost(RoundVideoLimitMs)
                                            elapsed = completedDuration
                                            previous.delete()
                                            finishClip(joined)
                                        }
                                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        sendAfterRecording = false
                                        error = true
                                        elapsed = completedDuration
                                    } finally {
                                        if (!transferred) joined.delete()
                                        pending = null
                                        file.delete()
                                        finishing = false
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (_: RuntimeException) {
            pending = null
            file.delete()
            error = true
        }
    }

    val review = ready?.takeIf { recording == null && !finishing }
    val active = recording != null || finishing
    LaunchedEffect(capture, open) {
        if (open && capture != null && pending == null && ready == null) record()
    }
    SideEffect {
        controls.elapsed = elapsed
        controls.levels = levels
        controls.paused = review != null
        controls.canToggle = open && !switchingCamera && !finishing && trash.value == 0f &&
            (active || (capture != null && completedDuration < RoundVideoLimitMs))
        controls.canSend = open && !switchingCamera && !finishing && (review != null || elapsed > completedDuration) && trash.value == 0f
        controls.canPreview = review != null
        controls.playing = playing
        if (review == null) controls.previewProgress = 0f
        controls.onVoice = { if (trash.value == 0f && exitAfterRecording == null) exit(true) }
        controls.onDiscard = {
            if (trash.value == 0f) work.launch {
                trash.animateTo(1f, tween(330))
                exit(false)
            }
        }
        controls.onToggle = {
            val current = recording
            if (current == null) record()
            else {
                finishing = true
                current.stop()
            }
        }
        controls.onSend = {
            val current = recording
            if (current != null) {
                sendAfterRecording = true
                finishing = true
                current.stop()
            } else if (review != null) {
                ready = null
                send(review)
            }
        }
        controls.onPreview = { if (review != null) playing = !playing }
    }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { overlayBounds = it.boundsInWindow() }) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val composerTop = with(density) { (controls.bounds.top - overlayBounds.top).toDp() }
            .coerceIn(0.dp, maxHeight)
        if (open) {
            Spacer(Modifier.fillMaxWidth().height(composerTop)
                .clickable(remember { MutableInteractionSource() }, indication = null) {})
        }
        val diameter = minOf((maxWidth - 32.dp).coerceAtLeast(0.dp), (maxHeight - 112.dp).coerceAtLeast(0.dp), 320.dp)
        val trackColor = Color.Gray.copy(alpha = 0.85f)
        val recordColor = Color.White
        val ringProgress = androidx.compose.animation.core.animateFloatAsState(
            elapsed.toFloat() / RoundVideoLimitMs, tween(180), label = "videoRingProgress",
        )
        Box(
            Modifier.align(Alignment.Center).size(diameter).then(bounds).graphicsLayer {
                val p = trash.value
                val collapse = (p * 1.4f).coerceAtMost(1f)
                val travel = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
                scaleX = 1f + (minOf(22.dp.toPx() / size.width.coerceAtLeast(1f), 1f) - 1f) * collapse
                scaleY = scaleX
                val center = overlayBounds.center
                val trashX = controls.bounds.left + 24.dp.toPx()
                translationX = (trashX - center.x) * travel
                translationY = (controls.bounds.center.y - center.y) * travel
                alpha = if (p > 0.85f) (1f - p) / 0.15f else 1f
            },
        ) {
            Surface(Modifier.fillMaxSize().graphicsLayer {
                rotationY = 89f * cameraTurn.value
            }, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Box(contentAlignment = Alignment.Center) {
                    if (permitted) {
                        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize().clip(CircleShape)
                            .graphicsLayer { alpha = if (review == null) 1f else 0f })
                    }
                    RoundVideoFlipFrame(flipFrame) { cameraBlur.value }
                    if (review != null) RoundVideoPlayback(
                        review, playing, onStop = { playing = false },
                        onProgress = { controls.previewProgress = it },
                    )
                    if (error) Text(stringResource(R.string.round_video_error),
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface).padding(12.dp))
                }
            }
            if (switchCamera != null && review == null) {
                IconButton(
                    onClick = { switchCamera?.invoke() },
                    enabled = open && !switchingCamera && !finishing && trash.value == 0f,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f), CircleShape),
                ) {
                    Icon(painterResource(R.drawable.ic_flip_camera_android_24dp),
                        stringResource(R.string.round_video_switch_camera))
                }
            }
            if (elapsed > 0L && ringErased.value < 1f) {
                Canvas(Modifier.fillMaxSize().padding(3.dp)) {
                    val stroke = Stroke(4.dp.toPx())
                    if (elapsed < RoundVideoLimitMs) drawCircle(trackColor, style = stroke)
                    val sweep = 360f * ringProgress.value
                    drawArc(recordColor, -90f + sweep * ringErased.value, sweep * (1f - ringErased.value),
                        useCenter = false, style = stroke)
                }
            }
        }

    }
}

@Composable
internal fun RoundVideoPlayback(
    file: File,
    playing: Boolean,
    onStop: () -> Unit,
    onProgress: ((Float) -> Unit)? = null,
    seek: RoundVideoSeek? = null,
    initialProgress: Float = 0f,
    onFinished: (() -> Unit)? = null,
    onStarted: (() -> Unit)? = null,
    fit: Boolean = false,
) {
    val latestOnStop by rememberUpdatedState(onStop)
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnFinished by rememberUpdatedState(onFinished)
    val owner = LocalLifecycleOwner.current
    var player by remember(file) { mutableStateOf<android.media.MediaPlayer?>(null) }
    fun release() {
        val current = player
        player = null
        current?.release()
    }

    DisposableEffect(owner, file) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) latestOnStop()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            release()
        }
    }
    var prepared by remember(file) { mutableStateOf(false) }
    LaunchedEffect(player, prepared, seek) {
        if (prepared && seek != null) player?.let {
            it.seekTo((it.duration * seek.fraction).toInt())
        }
    }
    var flipTimelineReady by remember(file, fit) { mutableStateOf(fit) }
    val markers by produceState(emptyList<RoundVideoFlip>(), file) {
        if (!fit) {
            value = withContext(Dispatchers.IO) { RoundVideoFlipTimeline.read(file) }
            if (value.isEmpty()) flipTimelineReady = true
        }
    }
    val covers by produceState(emptyMap<RoundVideoFlip, Bitmap>(), file, markers) {
        if (markers.isEmpty()) return@produceState
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                if (runCatching { retriever.setDataSource(file.absolutePath) }.isFailure) {
                    flipTimelineReady = true
                    return@withContext
                }
                val frames = mutableMapOf<RoundVideoFlip, Bitmap>()
                for (marker in markers) {
                    ensureActive()
                    val timeUs = marker.coverFrameMs * 1_000L
                    val frame = runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                            retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST, 32, 32)
                        } else {
                            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                                ?.let { Bitmap.createScaledBitmap(it, 32, 32, true) }
                        }
                    }.getOrNull()
                    if (frame != null) {
                        frames[marker] = frame
                        value = frames.toMap()
                    }
                    flipTimelineReady = true
                }
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
    LaunchedEffect(player, playing, prepared, flipTimelineReady) {
        if (prepared && flipTimelineReady) player?.let {
            if (playing && !it.isPlaying) {
                it.start()
                onStarted?.invoke()
            }
            else if (!playing && it.isPlaying) {
                it.pause()
                val duration = it.duration
                if (duration > 0) latestOnProgress?.invoke(it.currentPosition.toFloat() / duration)
            }
        }
    }
    LaunchedEffect(player, playing, prepared) {
        val current = player ?: return@LaunchedEffect
        if (!prepared || onProgress == null || !playing) return@LaunchedEffect
        while (player === current && prepared) {
            val duration = current.duration
            if (duration > 0) latestOnProgress?.invoke(current.currentPosition.toFloat() / duration)
            delay(40)
        }
    }
    val turn = remember(file) { mutableFloatStateOf(0f) }
    val flipBlur = remember(file) { mutableFloatStateOf(0f) }
    val renderedPosition = remember(file) { mutableIntStateOf(-1) }
    var activeFlip by remember(file) { mutableStateOf<RoundVideoFlip?>(null) }
    val faceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    LaunchedEffect(player, playing, prepared, markers) {
        val current = player ?: return@LaunchedEffect
        if (!prepared || markers.isEmpty()) {
            turn.floatValue = 0f
            flipBlur.floatValue = 0f
            activeFlip = null
            return@LaunchedEffect
        }
        if (!playing) return@LaunchedEffect
        while (player === current && prepared) {
            withFrameNanos {
                val position = runCatching { current.currentPosition }.getOrDefault(0)
                var blur = 0f
                var cover: RoundVideoFlip? = null
                for (marker in markers) {
                    val opacity = RoundVideoFlipTimeline.blurAt(marker, position, renderedPosition.intValue)
                    if (opacity > blur) {
                        blur = opacity
                        cover = marker
                    }
                }
                turn.floatValue = RoundVideoFlipTimeline.turnAt(markers, position)
                flipBlur.floatValue = blur
                activeFlip = cover
            }
        }
    }
    key(file) {
        Box(Modifier.fillMaxSize().then(if (fit) Modifier else Modifier
            .graphicsLayer { rotationY = 89f * turn.floatValue }
            .clip(CircleShape).background(faceColor))) {
        AndroidView(
            factory = { context ->
                TextureView(context).apply {
                    fun updateCrop(mp: android.media.MediaPlayer) {
                        if (width <= 0 || height <= 0 || mp.videoWidth <= 0 || mp.videoHeight <= 0) return
                        val x = width.toFloat() / mp.videoWidth
                        val y = height.toFloat() / mp.videoHeight
                        val scale = if (fit) minOf(x, y) else maxOf(x, y)
                        setTransform(android.graphics.Matrix().apply {
                            setScale(scale * mp.videoWidth / width, scale * mp.videoHeight / height,
                                width / 2f, height / 2f)
                        })
                    }
                    surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(texture: android.graphics.SurfaceTexture, w: Int, h: Int) {
                            val mp = android.media.MediaPlayer()
                            renderedPosition.intValue = -1
                            prepared = false
                            try {
                                mp.setDataSource(file.absolutePath)
                                val surface = android.view.Surface(texture)
                                try {
                                    mp.setSurface(surface)
                                } finally {
                                    surface.release()
                                }
                                mp.setOnPreparedListener {
                                    updateCrop(it)
                                    if (seek == null && initialProgress > 0f) {
                                        it.seekTo((it.duration * initialProgress).toInt())
                                    }
                                    prepared = true
                                }
                                mp.setOnCompletionListener {
                                    latestOnProgress?.invoke(1f)
                                    latestOnStop()
                                    latestOnFinished?.invoke()
                                }
                                mp.setOnErrorListener { _, _, _ -> prepared = false; latestOnStop(); true }
                                player = mp
                                mp.prepareAsync()
                            } catch (_: Exception) {
                                player = null
                                mp.release()
                                latestOnStop()
                            }
                        }
                        override fun onSurfaceTextureSizeChanged(texture: android.graphics.SurfaceTexture, w: Int, h: Int) {
                            if (prepared) player?.let(::updateCrop)
                        }
                        override fun onSurfaceTextureDestroyed(texture: android.graphics.SurfaceTexture): Boolean {
                            prepared = false
                            release()
                            return true
                        }
                        override fun onSurfaceTextureUpdated(texture: android.graphics.SurfaceTexture) {
                            if (!fit && prepared) {
                                renderedPosition.intValue = player?.currentPosition ?: -1
                            }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        RoundVideoFlipFrame(activeFlip?.let(covers::get)) { flipBlur.floatValue }
        }
    }
}

@Composable
private fun RoundVideoFlipFrame(frame: Bitmap?, opacity: () -> Float) {
    val coverColor = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = opacity() }
            .background(coverColor),
    ) {
        if (frame != null) {
            Image(
                bitmap = remember(frame) { frame.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(8.dp),
            )
        }
    }
}
