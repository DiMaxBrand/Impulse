package eu.siacs.conversations.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import eu.siacs.conversations.ui.glass.LocalGlassSkin
import eu.siacs.conversations.ui.glass.LiquidGlassButton

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OnboardingAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    secondary: Boolean = false,
    modifier: Modifier = Modifier,
    useGlass: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 1.05f else 1f, spring(dampingRatio = 0.8f, stiffness = 600f), label = "onboarding_press")
    val animated = modifier.graphicsLayer { scaleX = scale; scaleY = scale }
    val glass = if (useGlass) LocalGlassSkin.current else null
    if (glass != null) {
        LiquidGlassButton(onClick = onClick, enabled = enabled, glass = glass.stack,
            shape = RoundedCornerShape(50), modifier = animated, tint = androidx.compose.ui.graphics.Color.Unspecified) {
            Text(label, Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
        }
    } else if (secondary) {
        OutlinedButton(onClick = onClick, enabled = enabled, interactionSource = interaction,
            shapes = ButtonDefaults.shapes(), modifier = animated) { Text(label) }
    } else {
        Button(onClick = onClick, enabled = enabled, interactionSource = interaction,
            shapes = ButtonDefaults.shapes(), modifier = animated) { Text(label) }
    }
}

/**
 * A stable navigation dock for every onboarding step.
 *
 * The progress indicator is deliberately the only flexible child. Each action receives a fixed
 * slot, so a button-navigation inset path cannot hand the whole dock to the weighted indicator.
 */
@Composable
internal fun OnboardingNavigationDock(
    progress: Float,
    animation: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    previousLabel: String,
    onPrevious: () -> Unit,
    previousEnabled: Boolean = true,
    nextLabel: String,
    onNext: () -> Unit,
    nextEnabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(80.dp), contentAlignment = Alignment.CenterStart) {
            OnboardingAction(
                previousLabel,
                onClick = onPrevious,
                enabled = previousEnabled,
                secondary = true,
                modifier = Modifier.fillMaxWidth(),
                useGlass = false,
            )
        }
        OnboardingProgress(progress, Modifier.weight(1f).padding(horizontal = 8.dp), animation)
        Box(Modifier.width(80.dp), contentAlignment = Alignment.CenterEnd) {
            OnboardingAction(
                nextLabel,
                onClick = onNext,
                enabled = nextEnabled,
                modifier = Modifier.fillMaxWidth(),
                useGlass = false,
            )
        }
    }
}
