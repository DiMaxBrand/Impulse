package eu.siacs.conversations.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.siacs.conversations.R

/**
 * The first onboarding screen is deliberately one persistent stack, rather than a list page
 * replaced by a form page. A selected choice owns the same slot and grows around its fields.
 */
@Composable
internal fun OnboardingAccountEntryStack(
    creating: Boolean?,
    simulatedRouteTitle: String?,
    registrationDomain: String,
    address: String,
    onAddressChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    addressError: String?,
    passwordError: String?,
    hostname: String,
    onHostnameChange: (String) -> Unit,
    port: String,
    onPortChange: (String) -> Unit,
    serverError: String?,
    formEnabled: Boolean,
    onCreate: () -> Unit,
    onLogIn: () -> Unit,
    onRestore: () -> Unit,
    onQr: () -> Unit,
    onCertificate: () -> Unit,
    certificateEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    // Compose blur is backed by RenderEffect from Android 12. It is only used if this window is
    // hardware accelerated too; older/unsupported software paths retain the lightweight in-place
    // card transform below rather than trying to emulate a costly blur.
    val supportsFocusedBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        LocalView.current.isHardwareAccelerated
    if (supportsFocusedBlur && simulatedRouteTitle == null) {
        FocusedAccountOverlay(
            creating = creating,
            registrationDomain = registrationDomain,
            address = address,
            onAddressChange = onAddressChange,
            password = password,
            onPasswordChange = onPasswordChange,
            addressError = addressError,
            passwordError = passwordError,
            hostname = hostname,
            onHostnameChange = onHostnameChange,
            port = port,
            onPortChange = onPortChange,
            serverError = serverError,
            formEnabled = formEnabled,
            onCreate = onCreate,
            onLogIn = onLogIn,
            onRestore = onRestore,
            onQr = onQr,
            onCertificate = onCertificate,
            certificateEnabled = certificateEnabled,
            modifier = modifier,
        )
        return
    }

    val selection = creating != null || simulatedRouteTitle != null
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        RotatableOnboardingLogo()
        Text(stringResource(R.string.onboarding_welcome_title), style = MaterialTheme.typography.displaySmall)
        Text(
            stringResource(R.string.welcome_intro_body),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(2.dp))

        // This is the original Create Account card's slot. AnimatedContent sizes the same
        // surface from its compact decision state to the credentials form, in place.
        AnimatedContent(
            targetState = creating == true,
            transitionSpec = {
                (fadeIn(tween(110)) + slideInVertically(tween(220)) { it / 14 }) togetherWith
                    (fadeOut(tween(90)) + slideOutVertically(tween(160)) { -it / 18 }) using
                    SizeTransform(clip = false)
            },
            label = "create_account_card_transform",
        ) { expanded ->
            if (expanded) {
                OnboardingAccountCard(
                    creating = true,
                    registrationDomain = registrationDomain,
                    address = address,
                    onAddressChange = onAddressChange,
                    password = password,
                    onPasswordChange = onPasswordChange,
                    addressError = addressError,
                    passwordError = passwordError,
                    hostname = hostname,
                    onHostnameChange = onHostnameChange,
                    port = port,
                    onPortChange = onPortChange,
                    serverError = serverError,
                    enabled = formEnabled,
                )
            } else {
                OnboardingChoiceCard(
                    title = stringResource(R.string.create_account),
                    detail = stringResource(R.string.onboarding_create_account_detail),
                    emphasized = true,
                    onClick = onCreate,
                )
            }
        }

        // When a card is selected, its neighbours retreat instead of a new full-screen card
        // being presented. The Log in form keeps the original Log in slot before it grows.
        AnimatedVisibility(
            visible = !selection || creating == false,
            enter = fadeIn(tween(120)) + slideInVertically(tween(180)) { it / 16 },
            exit = fadeOut(tween(100)) + slideOutVertically(tween(170)) { -it / 16 },
        ) {
            AnimatedContent(
                targetState = creating == false,
                transitionSpec = {
                    (fadeIn(tween(110)) + slideInVertically(tween(220)) { it / 14 }) togetherWith
                        (fadeOut(tween(90)) + slideOutVertically(tween(160)) { -it / 18 }) using
                        SizeTransform(clip = false)
                },
                label = "login_card_transform",
            ) { expanded ->
                if (expanded) {
                    OnboardingAccountCard(
                        creating = false,
                        registrationDomain = registrationDomain,
                        address = address,
                        onAddressChange = onAddressChange,
                        password = password,
                        onPasswordChange = onPasswordChange,
                        addressError = addressError,
                        passwordError = passwordError,
                        hostname = hostname,
                        onHostnameChange = onHostnameChange,
                        port = port,
                        onPortChange = onPortChange,
                        serverError = serverError,
                        enabled = formEnabled,
                    )
                } else {
                    OnboardingChoiceCard(
                        title = stringResource(R.string.log_in),
                        detail = stringResource(R.string.onboarding_log_in_detail),
                        onClick = onLogIn,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !selection,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(90)) + slideOutVertically(tween(150)) { -it / 12 },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.onboarding_other_start_options),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                ExpressiveGroupRow(GroupPosition.TOP) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.restore_backup)) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable(onClick = onRestore),
                    )
                }
                ExpressiveGroupRow(GroupPosition.MIDDLE) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.scan_qr_code)) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable(onClick = onQr),
                    )
                }
                ExpressiveGroupRow(GroupPosition.BOTTOM) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.action_add_account_with_certificate)) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable(enabled = certificateEnabled, onClick = onCertificate),
                    )
                }
            }
        }

        simulatedRouteTitle?.let { routeTitle ->
            // The developer replay deliberately has a safe, route-specific result instead of
            // pretending Restore, QR, and certificate login are all ordinary password login.
            OnboardingChoiceCard(
                title = routeTitle,
                detail = stringResource(R.string.onboarding_simulated_account_route),
                onClick = {},
            )
        }
    }
}

/**
 * Android 12+ focused-account treatment. The original choice stack stays composed at its exact
 * geometry behind a RenderEffect blur, so no sibling is remeasured or pushed by the form. Only
 * the selected card rises into the centre and grows around its fields. The navigation dock lives
 * outside this composable, therefore Back, Next and the progress wave deliberately stay sharp.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun FocusedAccountOverlay(
    creating: Boolean?,
    registrationDomain: String,
    address: String,
    onAddressChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    addressError: String?,
    passwordError: String?,
    hostname: String,
    onHostnameChange: (String) -> Unit,
    port: String,
    onPortChange: (String) -> Unit,
    serverError: String?,
    formEnabled: Boolean,
    onCreate: () -> Unit,
    onLogIn: () -> Unit,
    onRestore: () -> Unit,
    onQr: () -> Unit,
    onCertificate: () -> Unit,
    certificateEnabled: Boolean,
    modifier: Modifier,
) {
    val blurRadius by animateDpAsState(
        targetValue = if (creating == null || AppearanceState.noMotion) 0.dp else 18.dp,
        animationSpec = tween(320),
        label = "account_background_blur",
    )
    SharedTransitionLayout(modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = creating,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
            label = "account_card_bounds",
        ) { selected ->
            val visibility = this
            @Composable fun choiceBounds(choice: Boolean): Modifier =
                Modifier.sharedBounds(
                    rememberSharedContentState(choice),
                    animatedVisibilityScope = visibility,
                    boundsTransform = BoundsTransform { _, _ ->
                        spring(dampingRatio = 0.8f, stiffness = 380f)
                    },
                )
            if (selected == null) {
                OnboardingStartOptions(
                    onCreate, onLogIn, onRestore, onQr, onCertificate, certificateEnabled,
                    modifier = Modifier.onboardingBackdropBlur(blurRadius),
                    choiceModifier = { choiceBounds(it) },
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OnboardingStartOptions(
                        {}, {}, {}, {}, {}, false,
                        modifier = Modifier.fillMaxSize().onboardingBackdropBlur(blurRadius),
                        choiceModifier = { choice -> Modifier.alpha(if (choice == selected) 0f else 1f) },
                    )
                    Box(Modifier.fillMaxSize().clickable(onClick = {}))
                    OnboardingAccountCard(
                        creating = selected,
                        registrationDomain = registrationDomain,
                        address = address,
                        onAddressChange = onAddressChange,
                        password = password,
                        onPasswordChange = onPasswordChange,
                        addressError = addressError,
                        passwordError = passwordError,
                        hostname = hostname,
                        onHostnameChange = onHostnameChange,
                        port = port,
                        onPortChange = onPortChange,
                        serverError = serverError,
                        enabled = formEnabled,
                        modifier = Modifier.fillMaxWidth().then(choiceBounds(selected)).padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
}

private fun Modifier.onboardingBackdropBlur(radius: androidx.compose.ui.unit.Dp): Modifier {
    if (radius.value <= 0f) return this
    val feather = (radius.value / 18f).coerceIn(0f, 1f)
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            if (size.width <= 0f || size.height <= 0f) return@drawWithContent
            val edge = Color.Black.copy(alpha = 1f - feather)
            val horizontal = (10.dp.toPx() / size.width).coerceAtMost(0.5f)
            val vertical = (10.dp.toPx() / size.height).coerceAtMost(0.5f)
            drawRect(
                Brush.horizontalGradient(
                    0f to edge, horizontal to Color.Black, (1f - horizontal) to Color.Black, 1f to edge,
                ),
                blendMode = BlendMode.DstIn,
            )
            drawRect(
                Brush.verticalGradient(
                    0f to edge, vertical to Color.Black, (1f - vertical) to Color.Black, 1f to edge,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
        .blur(radius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
}
