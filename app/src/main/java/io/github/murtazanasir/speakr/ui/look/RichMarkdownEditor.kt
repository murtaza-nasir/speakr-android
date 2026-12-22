package io.github.murtazanasir.speakr.ui.look

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The texts the editor has given to its caller. The caller hands each one back a moment later, when
 * more may have been typed; such a text is not a change from outside and must not replace the newer one.
 */
internal class OwnTexts {
    private val waiting = ArrayDeque<String>()

    fun sent(text: String) {
        waiting.addLast(text)
        if (waiting.size > 200) waiting.removeFirst()
    }

    /** True when [text] was sent from here. Those sent before it are not expected any more. */
    fun comesBack(text: String): Boolean {
        val index = waiting.indexOf(text)
        repeat(index + 1) { waiting.removeFirst() }
        return index >= 0
    }
}

/**
 * Rich Markdown editor with live inline visual styling (headings, bold, italic, code, lists,
 * checklists, blockquotes, timestamps), formatting toolbar, smart list Enter continuation,
 * undo/redo history, and instant rendered Markdown preview — always producing clean, standard
 * Markdown compatible with Speakr Web.
 */
@Composable
fun RichMarkdownEditor(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minHeight: Dp = 160.dp,
    fillAvailableHeight: Boolean = false,
    timestampLabel: String? = null,
    onInsertTimestamp: (() -> String)? = null,
    isFullscreen: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null,
) {
    // Place initial cursor at the top of existing documents so long summaries open at line 1
    var tfv by remember { mutableStateOf(TextFieldValue(value, TextRange(0))) }
    var previewMode by remember { mutableStateOf(false) }
    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }

    // Keep internal TextFieldValue synchronized when external value resets (e.g. after save/clear)
    val ownTexts = remember { OwnTexts() }
    LaunchedEffect(value) {
        if (!ownTexts.comesBack(value) && value != tfv.text) {
            val nextCursor = if (value.isEmpty()) 0 else tfv.selection.start.coerceIn(0, value.length)
            tfv = TextFieldValue(value, TextRange(nextCursor))
        }
    }

    fun commit(next: TextFieldValue, pushUndo: Boolean = true) {
        if (pushUndo && next.text != tfv.text) {
            undoStack.add(tfv.text)
            if (undoStack.size > 50) undoStack.removeAt(0)
            redoStack.clear()
        }
        val changed = next.text != tfv.text
        tfv = next
        if (changed) {
            ownTexts.sent(next.text)
            onValueChange(next.text)
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val mutedMarker = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val quoteColor = MaterialTheme.colorScheme.onSurfaceVariant
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest

    val visualTransformation = remember(primary, primaryContainer, onPrimaryContainer, mutedMarker, quoteColor, codeBg) {
        MarkdownVisualTransformation(
            headingColor = primary,
            markerColor = mutedMarker,
            quoteColor = quoteColor,
            codeBg = codeBg,
            timestampBg = primaryContainer,
            timestampFg = onPrimaryContainer,
        )
    }

    val isClassic = speakrLook.isClassic
    val shape = speakrLook.cardShape

    Surface(
        modifier = modifier,
        shape = shape,
        color = if (isClassic) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
            // Formatting toolbar + Write/Preview toggle
            val toolbarBg = MaterialTheme.colorScheme.surfaceContainerLow
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(toolbarBg)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Scrollable Markdown formatting actions with fade + chevron affordance
                HorizontalScrollFadeRow(
                    modifier = Modifier.weight(1f),
                    fadeColor = toolbarBg,
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (!previewMode) {
                        ToolbarIconBtn(Icons.Outlined.FormatBold, "Bold") {
                            commit(applyInlineMarkdownFormat(tfv, "**", "**"))
                        }
                        ToolbarIconBtn(Icons.Outlined.FormatItalic, "Italic") {
                            commit(applyInlineMarkdownFormat(tfv, "*", "*"))
                        }
                        ToolbarIconBtn(Icons.Outlined.Title, "Heading") {
                            commit(applyLinePrefixMarkdown(tfv, "## "))
                        }
                        ToolbarIconBtn(Icons.AutoMirrored.Outlined.FormatListBulleted, "Bullet list") {
                            commit(applyLinePrefixMarkdown(tfv, "- "))
                        }
                        ToolbarIconBtn(Icons.Outlined.FormatListNumbered, "Numbered list") {
                            commit(applyLinePrefixMarkdown(tfv, "1. "))
                        }
                        ToolbarIconBtn(Icons.Outlined.CheckBox, "Checklist") {
                            commit(applyLinePrefixMarkdown(tfv, "- [ ] "))
                        }
                        ToolbarIconBtn(Icons.Outlined.FormatQuote, "Quote") {
                            commit(applyLinePrefixMarkdown(tfv, "> "))
                        }
                        ToolbarIconBtn(Icons.Outlined.Code, "Inline code") {
                            commit(applyInlineMarkdownFormat(tfv, "`", "`"))
                        }
                        if (onInsertTimestamp != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val stamp = onInsertTimestamp()
                                        commit(insertTextAtCursor(tfv, "$stamp "))
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Schedule,
                                        contentDescription = "Insert timestamp",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = timestampLabel ?: "Time",
                                        style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                        ToolbarIconBtn(
                            icon = Icons.AutoMirrored.Outlined.Undo,
                            label = "Undo",
                            enabled = undoStack.isNotEmpty(),
                        ) {
                            val prev = undoStack.removeAt(undoStack.lastIndex)
                            redoStack.add(tfv.text)
                            commit(TextFieldValue(prev, TextRange(prev.length)), pushUndo = false)
                        }
                        ToolbarIconBtn(
                            icon = Icons.AutoMirrored.Outlined.Redo,
                            label = "Redo",
                            enabled = redoStack.isNotEmpty(),
                        ) {
                            val next = redoStack.removeAt(redoStack.lastIndex)
                            undoStack.add(tfv.text)
                            commit(TextFieldValue(next, TextRange(next.length)), pushUndo = false)
                        }
                    } else {
                        Text(
                            "Rendered Markdown preview",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }

                // Write / Preview pill switch
                SpeakrActionPill(
                    label = if (previewMode) "Edit" else "Preview",
                    icon = if (previewMode) Icons.Outlined.EditNote else Icons.Outlined.Visibility,
                    active = previewMode,
                    height = 30.dp,
                    onClick = { previewMode = !previewMode },
                )

                if (onToggleFullscreen != null) {
                    ToolbarIconBtn(
                        icon = if (isFullscreen) Icons.Outlined.CloseFullscreen else Icons.Outlined.OpenInFull,
                        label = if (isFullscreen) "Exit full screen" else "Expand editor",
                        onClick = onToggleFullscreen,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Editor / Preview body (bounded max height when nested inside a scrollable parent)
            val bodyModifier = if (fillAvailableHeight) {
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
            } else {
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight, max = 280.dp)
            }

            if (previewMode) {
                Box(
                    modifier = bodyModifier
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                ) {
                    if (tfv.text.isBlank()) {
                        Text(
                            "Nothing to preview yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        SpeakrMarkdown(content = tfv.text, modifier = Modifier.fillMaxWidth())
                    }
                }
            } else {
                Box(
                    modifier = bodyModifier
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                ) {
                    if (tfv.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        )
                    }
                    BasicTextField(
                        value = tfv,
                        onValueChange = { incoming ->
                            val adjusted = handleSmartMarkdownEnter(tfv, incoming)
                            commit(adjusted)
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 22.sp,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        visualTransformation = visualTransformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (fillAvailableHeight) 220.dp else minHeight),
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolbarIconBtn(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(34.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * Wraps the current selection with [prefix] and [suffix] (or toggles them off if already wrapped),
 * placing the cursor cleanly inside when nothing is selected.
 */
fun applyInlineMarkdownFormat(
    value: TextFieldValue,
    prefix: String,
    suffix: String,
): TextFieldValue {
    val text = value.text
    val start = minOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
    val end = maxOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
    val selected = text.substring(start, end)

    // Toggle off if selection is already wrapped
    if (start >= prefix.length && end + suffix.length <= text.length &&
        text.substring(start - prefix.length, start) == prefix &&
        text.substring(end, end + suffix.length) == suffix
    ) {
        val next = text.removeRange(end, end + suffix.length).removeRange(start - prefix.length, start)
        return TextFieldValue(
            text = next,
            selection = TextRange(start - prefix.length, end - prefix.length),
        )
    }

    val replacement = "$prefix$selected$suffix"
    val next = text.replaceRange(start, end, replacement)
    val newSel = if (selected.isEmpty()) {
        TextRange(start + prefix.length)
    } else {
        TextRange(start + prefix.length, end + prefix.length)
    }
    return TextFieldValue(text = next, selection = newSel)
}

/**
 * Toggles or applies a line-start Markdown prefix (e.g. `## `, `- `, `1. `, `- [ ] `, `> `)
 * on the line(s) containing the current selection.
 */
fun applyLinePrefixMarkdown(
    value: TextFieldValue,
    prefix: String,
): TextFieldValue {
    val text = value.text
    val start = minOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
    val lineStart = text.lastIndexOf('\n', (start - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
    val lineEnd = text.indexOf('\n', start).let { if (it < 0) text.length else it }
    val line = text.substring(lineStart, lineEnd)

    val (newLine, delta) = if (line.startsWith(prefix)) {
        line.removePrefix(prefix) to -prefix.length
    } else {
        // Strip any conflicting heading/list marker when toggling headings or list types
        val cleaned = line.replace(Regex("""^(#{1,3}\s+|-\s+\[[ xX]\]\s+|[-*]\s+|\d+\.\s+|>\s+)"""), "")
        val inserted = "$prefix$cleaned"
        inserted to (inserted.length - line.length)
    }
    val next = text.replaceRange(lineStart, lineEnd, newLine)
    val newCursor = (start + delta).coerceIn(lineStart, lineStart + newLine.length)
    return TextFieldValue(text = next, selection = TextRange(newCursor))
}

fun insertTextAtCursor(value: TextFieldValue, snippet: String): TextFieldValue {
    val text = value.text
    val start = minOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
    val end = maxOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
    val next = text.replaceRange(start, end, snippet)
    return TextFieldValue(text = next, selection = TextRange(start + snippet.length))
}

/**
 * Automatically continues bullet (`- `), checklist (`- [ ] `), quote (`> `), and numbered (`1. `)
 * lists when pressing Enter, and exits the list cleanly when pressing Enter on an empty list item.
 */
fun handleSmartMarkdownEnter(
    previous: TextFieldValue,
    incoming: TextFieldValue,
): TextFieldValue {
    if (incoming.text.length != previous.text.length + 1) return incoming
    val cursor = incoming.selection.start
    if (!incoming.selection.collapsed || cursor <= 0 || cursor > incoming.text.length) return incoming
    if (incoming.text[cursor - 1] != '\n') return incoming

    val prevLineEnd = cursor - 1
    val prevLineStart = incoming.text.lastIndexOf('\n', (prevLineEnd - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
    val prevLine = incoming.text.substring(prevLineStart, prevLineEnd)

    val checklistMatch = Regex("""^(\s*-\s+\[[ xX]\]\s+)(.*)$""").matchEntire(prevLine)
    if (checklistMatch != null) {
        val indent = prevLine.takeWhile { it == ' ' || it == '\t' }
        val body = checklistMatch.groupValues[2]
        return if (body.isBlank()) {
            val cleaned = incoming.text.removeRange(prevLineStart, cursor)
            TextFieldValue(cleaned, TextRange(prevLineStart))
        } else {
            val ins = "$indent- [ ] "
            TextFieldValue(incoming.text.replaceRange(cursor, cursor, ins), TextRange(cursor + ins.length))
        }
    }

    val bulletMatch = Regex("""^(\s*[-*]\s+)(.*)$""").matchEntire(prevLine)
    if (bulletMatch != null) {
        val marker = bulletMatch.groupValues[1]
        val body = bulletMatch.groupValues[2]
        return if (body.isBlank()) {
            val cleaned = incoming.text.removeRange(prevLineStart, cursor)
            TextFieldValue(cleaned, TextRange(prevLineStart))
        } else {
            TextFieldValue(incoming.text.replaceRange(cursor, cursor, marker), TextRange(cursor + marker.length))
        }
    }

    val numMatch = Regex("""^(\s*)(\d+)\.\s+(.*)$""").matchEntire(prevLine)
    if (numMatch != null) {
        val indent = numMatch.groupValues[1]
        val num = numMatch.groupValues[2].toIntOrNull() ?: 1
        val body = numMatch.groupValues[3]
        return if (body.isBlank()) {
            val cleaned = incoming.text.removeRange(prevLineStart, cursor)
            TextFieldValue(cleaned, TextRange(prevLineStart))
        } else {
            val ins = "$indent${num + 1}. "
            TextFieldValue(incoming.text.replaceRange(cursor, cursor, ins), TextRange(cursor + ins.length))
        }
    }

    val quoteMatch = Regex("""^(\s*>\s+)(.*)$""").matchEntire(prevLine)
    if (quoteMatch != null) {
        val marker = quoteMatch.groupValues[1]
        val body = quoteMatch.groupValues[2]
        return if (body.isBlank()) {
            val cleaned = incoming.text.removeRange(prevLineStart, cursor)
            TextFieldValue(cleaned, TextRange(prevLineStart))
        } else {
            TextFieldValue(incoming.text.replaceRange(cursor, cursor, marker), TextRange(cursor + marker.length))
        }
    }

    return incoming
}

private val LIST_MARKER = Regex("""^\s*(?:-\s+\[[ xX]\]|[-*]|\d+\.)\s""")
private val BOLD = Regex("""(\*\*)([^*\n]+)(\*\*)""")
private val ITALIC = Regex("""(?<!\*)(\*)([^*\n]+)(\*)(?!\*)""")
private val INLINE_CODE = Regex("""(`)([^`\n]+)(`)""")
private val TIMESTAMP = Regex("""\[\d{1,2}:\d{2}(?::\d{2})?\]""")

/**
 * Identity-offset [VisualTransformation] that styles Markdown live as you type while preserving
 * exact 1:1 cursor, selection, and IME behavior.
 */
private class MarkdownVisualTransformation(
    private val headingColor: Color,
    private val markerColor: Color,
    private val quoteColor: Color,
    private val codeBg: Color,
    private val timestampBg: Color,
    private val timestampFg: Color,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val styled = buildAnnotatedString {
            append(raw)
            // Line-level formatting (headings, blockquotes, list markers)
            var idx = 0
            while (idx <= raw.length) {
                val nl = raw.indexOf('\n', idx).let { if (it < 0) raw.length else it }
                val line = raw.substring(idx, nl)
                when {
                    line.startsWith("### ") -> {
                        addStyle(SpanStyle(color = markerColor, fontWeight = FontWeight.Normal), idx, idx + 4)
                        addStyle(SpanStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = headingColor), idx + 4, nl)
                    }
                    line.startsWith("## ") -> {
                        addStyle(SpanStyle(color = markerColor, fontWeight = FontWeight.Normal), idx, idx + 3)
                        addStyle(SpanStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = headingColor), idx + 3, nl)
                    }
                    line.startsWith("# ") -> {
                        addStyle(SpanStyle(color = markerColor, fontWeight = FontWeight.Normal), idx, idx + 2)
                        addStyle(SpanStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, color = headingColor), idx + 2, nl)
                    }
                    line.startsWith("> ") -> {
                        addStyle(SpanStyle(color = headingColor, fontWeight = FontWeight.Bold), idx, idx + 2)
                        addStyle(SpanStyle(color = quoteColor, fontStyle = FontStyle.Italic), idx + 2, nl)
                    }
                    else -> {
                        val listMarker = LIST_MARKER.find(line)
                        if (listMarker != null) {
                            addStyle(
                                SpanStyle(color = headingColor, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace),
                                idx + listMarker.range.first,
                                idx + listMarker.range.last + 1,
                            )
                        }
                    }
                }
                if (nl == raw.length) break
                idx = nl + 1
            }

            // Inline bold: **text**
            BOLD.findAll(raw).forEach { m ->
                addStyle(SpanStyle(color = markerColor), m.range.first, m.range.first + 2)
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), m.range.first + 2, m.range.last - 1)
                addStyle(SpanStyle(color = markerColor), m.range.last - 1, m.range.last + 1)
            }
            // Inline italic: *text* (not **)
            ITALIC.findAll(raw).forEach { m ->
                addStyle(SpanStyle(color = markerColor), m.range.first, m.range.first + 1)
                addStyle(SpanStyle(fontStyle = FontStyle.Italic), m.range.first + 1, m.range.last)
                addStyle(SpanStyle(color = markerColor), m.range.last, m.range.last + 1)
            }
            // Inline code: `code`
            INLINE_CODE.findAll(raw).forEach { m ->
                addStyle(SpanStyle(color = markerColor), m.range.first, m.range.first + 1)
                addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg, fontSize = 13.sp), m.range.first + 1, m.range.last)
                addStyle(SpanStyle(color = markerColor), m.range.last, m.range.last + 1)
            }
            // Timestamps: [01:23] or [1:02:03]
            TIMESTAMP.findAll(raw).forEach { m ->
                addStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        background = timestampBg,
                        color = timestampFg,
                        fontSize = 12.sp,
                    ),
                    m.range.first,
                    m.range.last + 1,
                )
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}
