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
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    val close = { state.roundVideoOpen.value = false }
    BackHandler(open, close)
    AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
        val bounds = with(scope) {
            Modifier.sharedBounds(
                rememberSharedContentState("round-video"), this@AnimatedVisibility,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.8f, stiffness = 380f) },
            )
        }
        RoundVideoContent(open, bounds, close) { file ->
            close()
            listener.onSendRoundVideo(file)
        }
    }
}

@Composable
private fun RoundVideoContent(
    open: Boolean,
    bounds: Modifier,
    close: () -> Unit,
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
        if (!permitted) close()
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

    LaunchedEffect(open) {
        if (!open) recording?.close()
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) close()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            recording?.close()
            pending?.delete()
            ready?.delete()
        }
    }
    DisposableEffect(owner, permitted, open, ready) {
        var disposed = false
        var provider: ProcessCameraProvider? = null
        val preview = Preview.Builder().build().apply { surfaceProvider = previewView.surfaceProvider }
        val video = VideoCapture.withOutput(Recorder.Builder()
            .setQualitySelector(QualitySelector.from(Quality.SD)).build())
        if (permitted && open && ready == null) {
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
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.24f))
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
    ) {
        val diameter = minOf((maxWidth - 32.dp).coerceAtLeast(0.dp), (maxHeight - 112.dp).coerceAtLeast(0.dp), 320.dp)
        Surface(
            modifier = Modifier.align(Alignment.Center).size(diameter).then(bounds),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Box(contentAlignment = Alignment.Center) {
                val review = ready
                if (review != null) {
                    var playing by remember(review) { mutableStateOf(false) }
                    RoundVideoPlayback(review, playing, onStop = { playing = false })
                    IconButton(onClick = { playing = !playing }, modifier = Modifier.align(Alignment.BottomCenter)) {
                        Icon(painterResource(if (playing) R.drawable.ic_pause_24dp else R.drawable.ic_play_arrow_24dp),
                            stringResource(if (playing) R.string.recording_pause else R.string.round_video_play))
                    }
                } else if (permitted && !error) {
                    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize().clip(CircleShape))
                }
                if (error) Text(stringResource(R.string.round_video_error), modifier = Modifier.padding(16.dp))
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(onClick = close) { Text(stringResource(R.string.cancel)) }
            val review = ready
            if (review != null) {
                Button(onClick = { ready = null; send(review) }) { Text(stringResource(R.string.send_message)) }
            } else if (recording != null || finishing) {
                Button(onClick = {
                    finishing = true
                    recording?.stop()
                }, enabled = !finishing) { Text(stringResource(R.string.round_video_stop)) }
            } else {
                Button(enabled = open && capture != null && !error, onClick = {
                    val video = capture ?: return@Button
                    val file = File(context.cacheDir, "impulse-circle-${UUID.randomUUID()}.mp4")
                    pending = file
                    try {
                        recording = video.output.prepareRecording(context, FileOutputOptions.Builder(file).setDurationLimitMillis(60_000).build())
                            .withAudioEnabled().start(executor) { event ->
                                if (event is VideoRecordEvent.Finalize) {
                                    recording = null
                                    finishing = false
                                    pending = null
                                    val completed = !event.hasError() ||
                                        event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED
                                    if (latestOpen && completed && file.length() > 0) ready = file
                                    else {
                                        file.delete()
                                        if (latestOpen) error = true
                                    }
                                }
                            }
                    } catch (_: RuntimeException) {
                        pending = null
                        file.delete()
                        error = true
                    }
                }) { Text(stringResource(R.string.round_video_record)) }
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
        if (prepared) player?.let { if (playing) it.start() else it.pause() }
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
                                mp.setOnErrorListener { _, _, _ -> latestOnStop(); true }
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
