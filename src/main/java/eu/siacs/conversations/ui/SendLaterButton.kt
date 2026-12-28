package eu.siacs.conversations.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import eu.siacs.conversations.R
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@Composable
internal fun SendLaterGesture(
    identity: String,
    selfChat: Boolean,
    onSchedule: suspend (Long) -> Boolean,
    content: @Composable (Modifier, Float) -> Unit,
    onPickerOpen: () -> Unit = {},
) {
    val label = if (selfChat) R.string.schedule_reminder else R.string.schedule_message
    val schedule = stringResource(label)
    val haptics = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    var dragging by remember(identity) { mutableStateOf(false) }
    var distance by remember(identity) { mutableFloatStateOf(0f) }
    var snapped by remember(identity) { mutableStateOf(false) }
    var pickerOpen by remember(identity) { mutableStateOf(false) }
    val position by animateFloatAsState(
        if (snapped) 1f else distance,
        spring(dampingRatio = 0.8f, stiffness = if (dragging && !snapped) 1000f else 380f),
        label = "reminderSnap",
    )

    Box {
        content(
            Modifier.pointerInput(identity) {
                val travel = 88.dp.toPx()
                var pull = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        pull = 0f
                        dragging = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDrag = { change, delta ->
                        change.consume()
                        pull = (pull - delta.y).coerceAtLeast(0f)
                        distance = (pull / travel).coerceIn(0f, 1f)
                        if (!snapped && distance >= 0.78f) {
                            snapped = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else if (snapped && distance < 0.63f) {
                            snapped = false
                        }
                    },
                    onDragEnd = {
                        pickerOpen = snapped
                        dragging = false
                        distance = 0f
                        snapped = false
                    },
                    onDragCancel = {
                        dragging = false
                        distance = 0f
                        snapped = false
                    },
                )
            }.semantics {
                customActions = listOf(CustomAccessibilityAction(schedule) {
                    pickerOpen = true
                    true
                })
            },
            if (dragging || position > 0.01f) 0f else 1f,
        )
        if (dragging || position > 0.01f) {
            Popup(alignment = Alignment.BottomCenter, properties = PopupProperties(clippingEnabled = false)) {
                val colors = MaterialTheme.colorScheme
                Box(Modifier.width(56.dp).height(144.dp)) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomCenter).size(48.dp)
                            .offset { IntOffset(0, (-88.dp.toPx() * position).toInt()) }
                            .graphicsLayer { scaleY = 1f + 0.24f * position * (1f - position) * 4f },
                        color = colors.primary,
                        shape = MaterialTheme.shapes.extraLarge,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painterResource(R.drawable.ic_send_24dp), null,
                                tint = colors.onPrimary,
                                modifier = Modifier.graphicsLayer { alpha = (1f - position * 1.6f).coerceAtLeast(0f) },
                            )
                        }
                    }
                    Icon(
                        painterResource(R.drawable.ic_schedule_24dp), null,
                        tint = if (position > 0.82f) colors.onPrimary else colors.primary,
                        modifier = Modifier.align(Alignment.TopCenter).offset(y = 20.dp)
                            .graphicsLayer {
                                alpha = if (dragging) 1f else position
                                rotationZ = 360f * position
                            },
                    )
                }
            }
        }
    }
    if (pickerOpen) {
        LaunchedEffect(Unit) {
            keyboard?.hide()
            onPickerOpen()
        }
        ScheduleReminderSheet(label, onDismiss = { pickerOpen = false }, onSchedule = onSchedule)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleReminderSheet(label: Int, onDismiss: () -> Unit, onSchedule: suspend (Long) -> Boolean) {
    val now = remember { java.time.ZonedDateTime.now().plusMinutes(5) }
    val date = rememberDatePickerState(
        initialSelectedDateMillis = now.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    val time = rememberTimePickerState(
        now.hour, now.minute, android.text.format.DateFormat.is24HourFormat(LocalContext.current),
    )
    var choosingTime by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(label), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            if (choosingTime) {
                TimeInput(time)
            } else {
                DatePicker(date, title = null, headline = null)
            }
            if (error != 0) Text(stringResource(error), color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(enabled = !saving, onClick = {
                    if (choosingTime) {
                        choosingTime = false
                        error = 0
                    } else onDismiss()
                }) { Text(stringResource(if (choosingTime) R.string.back else android.R.string.cancel)) }
                Button(
                    enabled = !saving && date.selectedDateMillis != null,
                    onClick = {
                        if (!choosingTime) {
                            choosingTime = true
                        } else {
                            val day = Instant.ofEpochMilli(requireNotNull(date.selectedDateMillis))
                                .atZone(ZoneOffset.UTC).toLocalDate()
                            val target = day.atTime(time.hour, time.minute).atZone(ZoneId.systemDefault())
                                .toInstant().toEpochMilli()
                            if (target <= System.currentTimeMillis()) {
                                error = R.string.reminder_time_past
                            } else {
                                saving = true
                                scope.launch {
                                    if (onSchedule(target)) onDismiss()
                                    else {
                                        error = R.string.reminder_schedule_failed
                                        saving = false
                                    }
                                }
                            }
                        }
                    },
                ) { Text(stringResource(if (choosingTime) label else R.string.next)) }
            }
        }
    }
}
