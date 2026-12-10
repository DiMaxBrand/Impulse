package eu.siacs.conversations.ui

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.widget.EditText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import eu.siacs.conversations.R
import eu.siacs.conversations.utils.ImStyleParser

internal enum class ComposerFormat(val token: String, val marker: String?, val label: Int) {
    BOLD("bold", "*", R.string.format_bold),
    ITALIC("italic", "_", R.string.format_italic),
    UNDERLINE("underline", null, R.string.format_underline),
    STRIKE("strike", "~", R.string.format_strikethrough),
    CODE("code", "`", R.string.format_monospace),
}

internal enum class ComposerTextColor(val label: Int, val light: Long, val dark: Long) {
    RED(R.string.format_red, 0xff91252c, 0xffffadb5),
    ORANGE(R.string.format_orange, 0xff813d00, 0xffffbd81),
    GREEN(R.string.format_green, 0xff1b6037, 0xff9ee0af),
    BLUE(R.string.format_blue, 0xff204c9b, 0xffadc8ff),
    PURPLE(R.string.format_purple, 0xff60358b, 0xffdec2ff),
    PINK(R.string.format_pink, 0xff8c2d64, 0xffffb0e0);

    val token get() = name.lowercase()
    fun ink(foreground: Color): Color = Color(if (foreground.luminance() > 0.5f) dark else light)
}

internal data class FormattingSelection(
    val editor: EditText,
    val before: String,
    val start: Int,
    val end: Int,
) {
    fun apply(format: ComposerFormat) {
        val marker = format.marker
        if (marker != null && before.regionMatches(start - marker.length, marker, 0, marker.length) &&
            before.startsWith(marker, end)
        ) {
            replace(start - marker.length, end + marker.length, before.substring(start, end), 0, 0)
            return
        }
        if (marker != null) {
            val selected = before.substring(start, end)
            val candidate = before.replaceRange(start, end, marker + selected + marker)
            if (ImStyleParser.parse(candidate).any {
                    it.keyword == marker && it.start == start && it.end == end + marker.length * 2 - 1
                }) {
                replace(start, end, marker + selected + marker, marker.length, marker.length)
                return
            }
        }
        tag(format.token, format.token)
    }

    fun apply(color: ComposerTextColor) = tag("color:${color.token}", "color")

    private fun tag(open: String, close: String) {
        val opening = "[[$open]]"
        val closing = "[[/$close]]"
        val selected = before.substring(start, end)
        if (before.regionMatches(start - opening.length, opening, 0, opening.length) &&
            before.startsWith(closing, end)
        ) {
            replace(start - opening.length, end + closing.length, selected, 0, 0)
        } else {
            replace(start, end, opening + selected + closing, opening.length, closing.length)
        }
    }

    private fun replace(from: Int, to: Int, value: String, prefix: Int, suffix: Int) {
        val editable = editor.text ?: return
        if (!editor.isAttachedToWindow || editable.toString() != before) return
        editable.replace(from, to, value)
        editor.setSelection(from + prefix, (from + value.length - suffix).coerceAtMost(editable.length))
    }
}

internal fun formattingAction(editor: EditText, selected: (FormattingSelection) -> Unit) =
    object : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            menu.add(Menu.NONE, R.id.composer_format_text, 50, R.string.format_text)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean = false

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
            if (item.itemId != R.id.composer_format_text) return false
            val first = minOf(editor.selectionStart, editor.selectionEnd)
            val last = maxOf(editor.selectionStart, editor.selectionEnd)
            val body = editor.text.toString()
            if (first >= 0 && last <= body.length && first < last) {
                selected(FormattingSelection(editor, body, first, last))
                mode.finish()
            }
            return true
        }

        override fun onDestroyActionMode(mode: ActionMode) = Unit
    }

@Composable
internal fun ComposerFormattingDialog(selection: FormattingSelection, onDismiss: () -> Unit) {
    val foreground = MaterialTheme.colorScheme.onSurface
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.format_text)) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                ComposerFormat.entries.forEach { format ->
                    ListItem(
                        headlineContent = {
                            Text(
                                stringResource(format.label),
                                fontWeight = FontWeight.Bold.takeIf { format == ComposerFormat.BOLD },
                                fontStyle = FontStyle.Italic.takeIf { format == ComposerFormat.ITALIC },
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace.takeIf { format == ComposerFormat.CODE },
                                textDecoration = when (format) {
                                    ComposerFormat.UNDERLINE -> TextDecoration.Underline
                                    ComposerFormat.STRIKE -> TextDecoration.LineThrough
                                    else -> null
                                },
                            )
                        },
                        modifier = Modifier.clickable { selection.apply(format); onDismiss() },
                    )
                }
                HorizontalDivider()
                ComposerTextColor.entries.forEach { color ->
                    ListItem(
                        headlineContent = { Text(stringResource(color.label), color = color.ink(foreground)) },
                        modifier = Modifier.clickable { selection.apply(color); onDismiss() },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private val customFormat = Regex("""\[\[(/?)(bold|italic|underline|strike|code|color(?::[a-z]+)?)]]""")

@Composable
internal fun FormattingCompatibilityNotice(text: String) {
    if (!text.contains("[[") || !customFormat.containsMatchIn(text)) return
    Text(
        stringResource(R.string.format_older_clients),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
    )
}

/** Applied to the display copy only. The original body stays available for editing and encryption. */
internal fun applyExtendedMessageFormatting(body: SpannableStringBuilder, foreground: Color) {
    if (!body.contains("[[")) return
    val source = body.toString()
    val codeRanges = ImStyleParser.parse(source).filter { it.keyword.startsWith("`") }
    val markers = mutableListOf<IntRange>()
    val pending = ArrayDeque<MatchResult>()
    for (match in customFormat.findAll(source)) {
        if (codeRanges.any { match.range.first in it.start..it.end }) continue
        val token = match.groupValues[2]
        if (match.groupValues[1].isEmpty()) {
            if (token.startsWith("color:") && ComposerTextColor.entries.none { "color:${it.token}" == token }) continue
            if (token != "color") pending.addLast(match)
            continue
        }
        val opening = pending.lastOrNull() ?: continue
        val openingToken = opening.groupValues[2]
        if (openingToken.substringBefore(':') != token) continue
        pending.removeLast()
        val start = opening.range.last + 1
        if (start >= match.range.first) continue
        val span = when (openingToken) {
            "bold" -> StyleSpan(android.graphics.Typeface.BOLD)
            "italic" -> StyleSpan(android.graphics.Typeface.ITALIC)
            "underline" -> UnderlineSpan()
            "strike" -> StrikethroughSpan()
            "code" -> TypefaceSpan("monospace")
            else -> ForegroundColorSpan(
                ComposerTextColor.entries.first { "color:${it.token}" == openingToken }.ink(foreground).toArgb(),
            )
        }
        body.setSpan(span, start, match.range.first, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        markers += opening.range
        markers += match.range
    }
    markers.sortedByDescending { it.first }.forEach { body.delete(it.first, it.last + 1) }
}


internal fun removeRenderedChatStyleMarkers(body: SpannableStringBuilder) {
    val ranges = ImStyleParser.parse(body).flatMap { style ->
        listOf(
            style.start until (style.start + style.keyword.length),
            (style.end + 1 - style.keyword.length)..style.end,
        )
    }
    ranges.distinct().sortedByDescending { it.first }.forEach { body.delete(it.first, it.last + 1) }
}
