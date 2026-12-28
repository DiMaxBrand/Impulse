package eu.siacs.conversations.ui

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
            open, bounds,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RoundVideoContent(
    open: Boolean,
    bounds: Modifier,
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
                        val selector = if (camera.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA))
                            CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                        camera.bindToLifecycle(owner, selector, preview, video)
                        capture = video
                    }.onFailure { error = true }
                }
            }, executor)
        }
        onDispose {
            disposed = true
            provider?.unbind(preview, video)
            capture = null
        }
    }
    val latestOpen by rememberUpdatedState(open)
    fun newClip() = File(context.cacheDir, "impulse-circle-${UUID.randomUUID()}.mp4")
    fun record() {
        val video = capture ?: return
        val remaining = RoundVideoLimitMs - completedDuration
        if (remaining <= 0L) return
        val previous = ready
        val file = newClip()
        playing = false
        pending = file
        error = false
        try {
            recording = video.output.prepareRecording(
                context, FileOutputOptions.Builder(file).setDurationLimitMillis(remaining).build(),
            ).withAudioEnabled().start(executor) { event ->
                when (event) {
                    is VideoRecordEvent.Status -> {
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
                            if (previous == null) {
                                pending = null
                                finishing = false
                                completedDuration = if (reachedLimit) RoundVideoLimitMs else duration
                                elapsed = completedDuration
                                finishClip(file)
                            } else {
                                finishing = true
                                val joined = newClip()
                                work.launch {
                                    var transferred = false
                                    try {
                                        withContext(Dispatchers.IO) { joinRoundVideo(previous, file, joined) }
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

    BoxWithConstraints(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null) {},
    ) {
        val diameter = minOf((maxWidth - 32.dp).coerceAtLeast(0.dp), (maxHeight - 112.dp).coerceAtLeast(0.dp), 320.dp)
        val review = ready?.takeIf { recording == null && !finishing }
        val trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
        val recordColor = MaterialTheme.colorScheme.error
        val active = recording != null || finishing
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
                translationX = -(this@BoxWithConstraints.maxWidth / 2 - 32.dp).toPx() * travel
                translationY = (this@BoxWithConstraints.maxHeight / 2 - 32.dp).toPx() * travel
                alpha = if (p > 0.85f) (1f - p) / 0.15f else 1f
            },
        ) {
            Surface(Modifier.fillMaxSize(), shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Box(contentAlignment = Alignment.Center) {
                    if (permitted) {
                        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize().clip(CircleShape)
                            .graphicsLayer { alpha = if (review == null) 1f else 0f })
                    }
                    if (review != null) RoundVideoPlayback(review, playing, onStop = { playing = false })
                    if (error) Text(stringResource(R.string.round_video_error),
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface).padding(12.dp))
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
        val controlShapes = IconButtonDefaults.shapes(
            shape = RoundedCornerShape(16.dp), pressedShape = CircleShape,
        )
        val stripReveal = remember { Animatable(0f) }
        LaunchedEffect(open) {
            stripReveal.animateTo(if (open) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 540f))
        }
        Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().graphicsLayer {
            translationY = (1f - stripReveal.value) * 16.dp.toPx()
        }, color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(
                    onClick = {
                        work.launch {
                            trash.animateTo(1f, tween(330))
                            exit(false)
                        }
                    },
                    enabled = open && trash.value == 0f,
                    shapes = controlShapes,
                ) { Icon(painterResource(R.drawable.ic_delete_24dp), stringResource(R.string.cancel)) }
                Row(Modifier.weight(1f).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(recordingTimerText(elapsed), style = MaterialTheme.typography.labelMedium)
                    val ink = MaterialTheme.colorScheme.primary
                    Canvas(Modifier.weight(1f).height(44.dp).padding(horizontal = 5.dp)) {
                        val step = size.width / levels.size
                        levels.forEachIndexed { index, level ->
                            val height = 2.dp.toPx() + kotlin.math.sqrt(level) * size.height * 0.76f
                            drawLine(ink, androidx.compose.ui.geometry.Offset(step * (index + 0.5f), (size.height - height) / 2),
                                androidx.compose.ui.geometry.Offset(step * (index + 0.5f), (size.height + height) / 2),
                                strokeWidth = (step * 0.55f).coerceAtLeast(1f),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                    }
                    if (review != null) {
                        IconButton(onClick = { playing = !playing }, modifier = Modifier.size(40.dp)) {
                            Icon(painterResource(if (playing) R.drawable.ic_pause_24dp else R.drawable.ic_play_arrow_24dp),
                                stringResource(if (playing) R.string.recording_pause else R.string.round_video_play))
                        }
                    }
                }
                IconButton(onClick = { exit(true) }, enabled = open && trash.value == 0f && exitAfterRecording == null) {
                    Icon(painterResource(R.drawable.ic_mic_24dp), stringResource(R.string.recording_resume))
                }
                FilledTonalIconButton(
                    onClick = {
                        val current = recording
                        if (current == null) record()
                        else {
                            finishing = true
                            current.stop()
                        }
                    },
                    enabled = open && !finishing && trash.value == 0f &&
                        (active || (capture != null && completedDuration < RoundVideoLimitMs)),
                    shapes = controlShapes,
                ) {
                    AnimatedContent(targetState = active, label = "videoRecordButton") { recordingNow ->
                        Icon(painterResource(if (recordingNow) R.drawable.ic_pause_24dp else R.drawable.ic_videocam_24dp),
                            stringResource(if (recordingNow) R.string.recording_pause else if (review == null)
                                R.string.round_video_record else R.string.recording_resume))
                    }
                }
                FilledIconButton(
                    onClick = {
                        val current = recording
                        if (current != null) {
                            sendAfterRecording = true
                            finishing = true
                            current.stop()
                        } else if (review != null) {
                            ready = null
                            send(review)
                        }
                    },
                    enabled = open && !finishing && (review != null || elapsed > completedDuration) && trash.value == 0f,
                    shapes = controlShapes,
                ) { Icon(painterResource(R.drawable.ic_send_24dp), stringResource(R.string.send_message)) }
            }
        }
    }
}

@Composable
internal fun RoundVideoPlayback(file: File, playing: Boolean, onStop: () -> Unit) {
    val latestPlaying by rememberUpdatedState(playing)
    val latestOnStop by rememberUpdatedState(onStop)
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
    LaunchedEffect(player, playing, prepared) {
        if (prepared) player?.let {
            if (playing && !it.isPlaying) it.start()
            else if (!playing && it.isPlaying) it.pause()
        }
    }
    key(file) {
        AndroidView(
            factory = { context ->
                android.view.TextureView(context).apply {
                    fun updateCrop(mp: android.media.MediaPlayer) {
                        if (width <= 0 || height <= 0 || mp.videoWidth <= 0 || mp.videoHeight <= 0) return
                        val scale = maxOf(width.toFloat() / mp.videoWidth, height.toFloat() / mp.videoHeight)
                        setTransform(android.graphics.Matrix().apply {
                            setScale(scale * mp.videoWidth / width, scale * mp.videoHeight / height,
                                width / 2f, height / 2f)
                        })
                    }
                    surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(texture: android.graphics.SurfaceTexture, w: Int, h: Int) {
                            val mp = android.media.MediaPlayer()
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
                                    prepared = true
                                    if (!latestPlaying) it.seekTo(1)
                                }
                                mp.setOnCompletionListener { it.seekTo(1); latestOnStop() }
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
                        override fun onSurfaceTextureUpdated(texture: android.graphics.SurfaceTexture) = Unit
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
