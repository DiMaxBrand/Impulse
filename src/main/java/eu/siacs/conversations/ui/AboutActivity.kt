package eu.siacs.conversations.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.gultsch.common.MiniUri
import eu.siacs.conversations.BuildConfig
import eu.siacs.conversations.Config
import eu.siacs.conversations.R
import eu.siacs.conversations.utils.XmppUriLauncher
import kotlinx.coroutines.delay
import kotlin.random.Random

private const val ImpulseRepository = "https://github.com/DiMaxBrand/Impulse"
private const val ConversationsRepository = "https://codeberg.org/iNPUTmice/Conversations"
private const val GplLicense = "https://www.gnu.org/licenses/gpl-3.0.html"

class AboutActivity : ActionBarActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ImpulseExpressiveTheme {
                AboutScreen(
                    onBack = { onBackPressedDispatcher.onBackPressed() },
                    onNews = {
                        val news = MiniUri.getXmppUriOrNull("xmpp:${Config.NEWS_CHANNEL}?join")
                        if (news is MiniUri.Xmpp) XmppUriLauncher(this).launch(news)
                    },
                )
            }
        }
    }
}

private enum class AboutPage { MAIN, IMPULSE_LICENSE, CONVERSATIONS_LICENSE, THIRD_PARTY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutScreen(onBack: () -> Unit, onNews: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(AboutPage.MAIN) }
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    fun openLink(url: String) {
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, R.string.no_application_found_to_open_file, Toast.LENGTH_SHORT).show()
        }
    }
    ScreenPredictiveBack(
        current = page,
        previous = AboutPage.MAIN.takeUnless { page == AboutPage.MAIN },
        onBack = { page = it },
    ) { shown, toolbarBack ->
        Scaffold(topBar = {
            TopAppBar(
                title = {
                    Text(when (shown) {
                        AboutPage.MAIN -> stringResource(R.string.title_activity_about_x, stringResource(R.string.app_name))
                        AboutPage.IMPULSE_LICENSE -> stringResource(R.string.about_impulse_license)
                        AboutPage.CONVERSATIONS_LICENSE -> stringResource(R.string.about_conversations_license)
                        AboutPage.THIRD_PARTY -> stringResource(R.string.about_third_party)
                    })
                },
                navigationIcon = {
                    IconButton(onClick = toolbarBack ?: onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back_24dp), stringResource(R.string.back))
                    }
                },
            )
        }) { insets ->
            Column(
                Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                when (shown) {
                    AboutPage.MAIN -> {
                        AboutHero()
                        Spacer(Modifier.height(13.dp))
                        AboutRow(R.string.about_news, R.drawable.ic_forum_24dp, GroupPosition.TOP, onClick = onNews)
                        AboutRow(R.string.about_source, R.drawable.ic_code_48dp, GroupPosition.MIDDLE, external = true,
                            onClick = { openLink(ImpulseRepository) })
                        AboutRow(R.string.about_releases, R.drawable.ic_download_24dp, GroupPosition.BOTTOM, external = true,
                            onClick = { openLink("$ImpulseRepository/releases") })
                        Spacer(Modifier.height(13.dp))
                        AboutRow(R.string.about_impulse_license, R.drawable.ic_description_24dp, GroupPosition.TOP,
                            detail = stringResource(R.string.about_impulse_copyright),
                            onClick = { page = AboutPage.IMPULSE_LICENSE })
                        AboutRow(R.string.about_conversations_license, R.drawable.ic_description_24dp, GroupPosition.MIDDLE,
                            detail = stringResource(R.string.about_conversations_copyright),
                            onClick = { page = AboutPage.CONVERSATIONS_LICENSE })
                        AboutRow(R.string.about_third_party, R.drawable.ic_info_outline_24dp, GroupPosition.BOTTOM,
                            onClick = { page = AboutPage.THIRD_PARTY })
                    }
                    AboutPage.IMPULSE_LICENSE, AboutPage.CONVERSATIONS_LICENSE -> {
                        val impulse = shown == AboutPage.IMPULSE_LICENSE
                        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(stringResource(if (impulse) R.string.about_impulse_copyright else R.string.about_conversations_copyright),
                                    style = MaterialTheme.typography.headlineSmall)
                                Text(stringResource(R.string.about_gpl_summary), style = MaterialTheme.typography.bodyLarge)
                                Button(onClick = { openLink(GplLicense) }) {
                                    Text(stringResource(R.string.about_read_license))
                                }
                            }
                        }
                        AboutRow(R.string.about_source, R.drawable.ic_code_48dp, GroupPosition.SINGLE, external = true,
                            onClick = { openLink(if (impulse) ImpulseRepository else ConversationsRepository) })
                    }
                    AboutPage.THIRD_PARTY -> AboutAttributions(::openLink)
                }
            }
        }
    }
}

@Composable
private fun AboutHero() {
    var taps by rememberSaveable { mutableIntStateOf(0) }
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(topStart = 44.dp, topEnd = 44.dp, bottomStart = 28.dp, bottomEnd = 28.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RotatableOnboardingLogo(Modifier.background(colors.surface.copy(alpha = 0.35f), RoundedCornerShape(42.dp)))
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall)
            TextButton(onClick = { taps = (taps + 1) % 8 }) {
                Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME.substringBefore('+')))
            }
            AnimatedVisibility(
                visible = taps == 7,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                PulseEasterEgg()
            }
        }
    }
}

@Composable
private fun PulseEasterEgg() {
    val pulse = remember { Animatable(0.72f) }
    LaunchedEffect(Unit) {
        pulse.animateTo(1.15f, spring(dampingRatio = 0.75f, stiffness = 420f))
        pulse.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 250f))
    }
    var deadline by remember { mutableLongStateOf(0L) }
    var remaining by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var target by remember { mutableIntStateOf(0) }
    val running = remaining > 0
    LaunchedEffect(deadline) {
        if (deadline == 0L) return@LaunchedEffect
        while (remaining > 0) {
            val left = (deadline - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0)
            remaining = ((left + 999) / 1000).toInt()
            if (left > 0) delay(minOf(left, 100))
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_favorite_24dp),
                contentDescription = null,
                modifier = Modifier.size(48.dp).graphicsLayer {
                    scaleX = pulse.value
                    scaleY = pulse.value
                },
            )
            Text(stringResource(R.string.about_easter_egg_title), style = MaterialTheme.typography.headlineSmall,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text(stringResource(R.string.about_easter_egg), style = MaterialTheme.typography.bodyLarge,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text(stringResource(R.string.about_pulse_instructions), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(3) { index ->
                    val lit = running && index == target
                    val label = stringResource(if (lit) R.string.about_pulse_lit_dot else R.string.about_pulse_dot, index + 1)
                    val scale = androidx.compose.animation.core.animateFloatAsState(
                        if (lit) 1.1f else 1f, spring(dampingRatio = 0.68f, stiffness = 450f),
                        label = "pulseDot",
                    )
                    Surface(
                        onClick = {
                            if (remaining > 0 && index == target &&
                                android.os.SystemClock.elapsedRealtime() < deadline) {
                                score++
                                target = (target + Random.nextInt(1, 3)) % 3
                            }
                        },
                        enabled = running,
                        shape = CircleShape,
                        color = if (lit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(48.dp).graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                        }.semantics { contentDescription = label },
                    ) {}
                }
            }
            if (deadline != 0L) {
                Text(
                    if (running) stringResource(R.string.about_pulse_score_time, score, remaining)
                    else stringResource(R.string.about_pulse_score, score),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (!running) {
                Button(onClick = {
                    score = 0
                    target = Random.nextInt(3)
                    remaining = 10
                    deadline = android.os.SystemClock.elapsedRealtime() + 10_000L
                }) {
                    Text(stringResource(if (deadline == 0L) R.string.about_pulse_play else R.string.about_pulse_again))
                }
            }
        }
    }
}

@Composable
private fun AboutRow(
    title: Int,
    icon: Int,
    position: GroupPosition,
    detail: String? = null,
    external: Boolean = false,
    onClick: () -> Unit,
) {
    ExpressiveGroupRow(position) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick)
                .defaultMinSize(minHeight = 58.dp).padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                if (detail != null) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
            }
            Icon(painterResource(if (external) R.drawable.ic_video_open_external else R.drawable.ic_navigate_next_24dp),
                contentDescription = null,
                modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun AboutAttributions(onLink: (String) -> Unit) {
    val originalNotice = stringResource(R.string.pref_about_message)
    val notices = remember(originalNotice) {
        originalNotice.substringAfter("Third-party libraries:")
            .split(Regex("\n\\s*\n")).map(String::trim).filter(String::isNotEmpty)
    }
    for (notice in notices) {
        val lines = notice.lines().map(String::trim).filter(String::isNotEmpty)
        val url = lines.firstOrNull { it.startsWith("https://") }
        ExpressiveGroupRow(GroupPosition.SINGLE) {
            Column(Modifier.fillMaxWidth().then(if (url == null) Modifier else Modifier.clickable { onLink(url) })
                .padding(16.dp)) {
                Text(lines.first(), style = MaterialTheme.typography.titleMedium)
                val attribution = lines.drop(1).filterNot { it == url }.joinToString("\n")
                if (attribution.isNotEmpty()) Text(attribution, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
