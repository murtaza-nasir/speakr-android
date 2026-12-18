package io.github.murtazanasir.speakr.ui.inquire

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.murtazanasir.speakr.data.api.ChatCitationDto
import io.github.murtazanasir.speakr.ui.look.MonoTextStyle
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.ui.look.formatDuration

data class NumberedCitation(
    val number: Int,
    val recordingId: Long?,
    val title: String,
    val startSec: Double?,
    val speaker: String?,
    val quote: String?,
)

data class ParsedAmbroseAnswer(
    val normalizedText: String,
    val citations: List<NumberedCitation>,
)

private val LINK_CITE_REGEX = Regex("""\[([^\]\n]+)\]\(/recordings/(\d+)(?:\?t=(\d+(?:\.\d+)?))?\)""")
private val BRACKET_REC_CITE_REGEX = Regex("""\[\[r:(\d+)(?:@(\d+(?:\.\d+)?))?(?:\s+"([^"\n]*)")?\]\]""")
private val INLINE_NUM_REGEX = Regex("""\[(\d{1,3})\]""")
private const val RECORDINGS_URL_PREFIX = "/recordings/"

/**
 * Lookahead streaming citation buffer modeled on Mailr's `citations.Streamer`.
 *
 * Holds back incoming tokens starting with `[` whenever they could still complete into a
 * Speakr citation link (`[Title @ 12:34](/recordings/412?t=754)`) or bracket citation
 * (`[[r:412@754]]`), resolving each citation into a numbered `[n]` marker and structured
 * [ChatCitationDto] the instant its closing delimiter arrives so coded placeholders are never
 * typed out on screen during streaming. Ordinary brackets (`[note]`, `[0]`, external Markdown
 * links) pass straight through without stalling.
 */
class AmbroseCitationStreamBuffer(
    private val recordingTitlesById: Map<Long, String> = emptyMap(),
) {
    private val buf = StringBuilder()
    private val keyToNum = LinkedHashMap<Pair<Long, Double?>, Int>()
    private val resolvedCitations = mutableListOf<ChatCitationDto>()

    val citations: List<ChatCitationDto>
        get() = resolvedCitations.toList()

    fun feed(piece: String): String {
        if (piece.isEmpty()) return ""
        buf.append(piece)
        val out = StringBuilder()

        while (buf.isNotEmpty()) {
            val openIdx = buf.indexOf("[")
            if (openIdx < 0) {
                out.append(buf)
                buf.setLength(0)
                break
            }
            if (openIdx > 0) {
                out.append(buf.substring(0, openIdx))
                buf.delete(0, openIdx)
            }

            // Now buf starts with '['. Try matching a complete Speakr citation right at index 0.
            val current = buf.toString()

            val linkMatch = LINK_CITE_REGEX.matchAt(current, 0)
            if (linkMatch != null) {
                val label = linkMatch.groupValues[1]
                val rid = linkMatch.groupValues[2].toLongOrNull()
                val sec = linkMatch.groupValues[3].toDoubleOrNull()
                if (rid != null) {
                    val num = registerCitation(rid, sec, label.substringBefore(" @ ").trim(), null)
                    out.append("[$num]")
                } else {
                    out.append(label)
                }
                buf.delete(0, linkMatch.range.last + 1)
                continue
            }

            val bracketMatch = BRACKET_REC_CITE_REGEX.matchAt(current, 0)
            if (bracketMatch != null) {
                val rid = bracketMatch.groupValues[1].toLongOrNull()
                val sec = bracketMatch.groupValues[2].toDoubleOrNull()
                val quote = bracketMatch.groupValues[3].takeIf { it.isNotBlank() }
                if (rid != null) {
                    val num = registerCitation(rid, sec, null, quote)
                    out.append("[$num]")
                }
                buf.delete(0, bracketMatch.range.last + 1)
                continue
            }

            if (mayStillBecomeCitation(current)) {
                // Hold back until more tokens arrive
                break
            }

            // Definitely not a Speakr citation marker — emit '[' and continue scanning
            out.append('[')
            buf.delete(0, 1)
        }

        return out.toString()
    }

    /** Flushes any remaining buffered prose when the stream ends (drops unclosed raw markers). */
    fun flush(): String {
        if (buf.isEmpty()) return ""
        val remaining = buf.toString()
        buf.setLength(0)
        // If the stream cut off mid-citation URL like "[Title](/recordings/12", strip the broken URL tail
        val brokenLink = Regex("""\[([^\]\n]+)\]\(/recordings/[^\s)\n]*$""").matchEntire(remaining)
        if (brokenLink != null) return brokenLink.groupValues[1]
        if (remaining.startsWith("[[r:")) return ""
        return remaining
    }

    private fun registerCitation(
        recordingId: Long,
        startSec: Double?,
        labelTitle: String?,
        quote: String?,
    ): Int {
        val key = recordingId to startSec
        keyToNum[key]?.let { return it }
        val num = resolvedCitations.size + 1
        keyToNum[key] = num
        val title = labelTitle?.takeIf { it.isNotBlank() }
            ?: recordingTitlesById[recordingId]
            ?: "Recording #$recordingId"
        resolvedCitations.add(
            ChatCitationDto(
                n = num,
                recordingId = recordingId,
                title = title,
                startTime = startSec,
                quote = quote,
            ),
        )
        return num
    }

    companion object {
        internal fun mayStillBecomeCitation(tail: String): Boolean {
            if (tail.isEmpty() || tail[0] != '[') return false
            if ('\n' in tail || tail.length > 320) return false

            // Case 1: Double-bracket citation marker [[r:...]]
            if (tail == "[" || tail == "[[") return true
            if (tail.startsWith("[[")) {
                if (!tail.startsWith("[[r") && tail.length > 2) return false
                if (tail.length >= 4 && !tail.startsWith("[[r:")) return false
                return "]]" !in tail
            }

            // Case 2: Markdown link citation [label](/recordings/ID?t=SEC)
            val closeBracket = tail.indexOf(']')
            if (closeBracket < 0) {
                // Still inside "[label..." — hold up to reasonable title length
                return tail.length <= 180
            }
            // We have "[label]" at closeBracket. Check what immediately follows ']'.
            val afterIdx = closeBracket + 1
            if (afterIdx == tail.length) {
                // Immediately after ']' — next token could be "(/recordings/..."
                return true
            }
            if (tail[afterIdx] != '(') {
                // Followed by space, punctuation, letter, etc. — ordinary brackets like "[1]" or "[note]"
                return false
            }
            val urlPart = tail.substring(afterIdx + 1)
            if (')' in urlPart) {
                // Already closed ')' without matching LINK_CITE_REGEX -> normal external link
                return false
            }
            // Hold while urlPart is a prefix of "/recordings/" or already starts with "/recordings/"
            return if (urlPart.length <= RECORDINGS_URL_PREFIX.length) {
                RECORDINGS_URL_PREFIX.startsWith(urlPart)
            } else {
                urlPart.startsWith(RECORDINGS_URL_PREFIX)
            }
        }
    }
}

/**
 * Normalizes Ambrose answers (from /api/v1/inquire or /api/v1/recordings/{id}/chat) into
 * consistent numbered markers ([1], [2], ...) paired with a numbered Sources list carrying
 * real recording titles (using the citation payload plus local Room recording titles fallback).
 */
fun parseAmbroseAnswer(
    rawAnswer: String,
    rawCitations: List<ChatCitationDto>,
    recordingTitlesById: Map<Long, String> = emptyMap(),
): ParsedAmbroseAnswer {
    val byNumber = LinkedHashMap<Int, NumberedCitation>()
    var nextNum = 1

    rawCitations.forEachIndexed { idx, c ->
        val num = c.n ?: (idx + 1)
        if (num >= nextNum) nextNum = num + 1
        val recId = c.recordingId
        val title = c.resolvedTitle
            ?: recId?.let { recordingTitlesById[it] }
            ?: recId?.let { "Recording #$it" }
            ?: c.speaker?.takeIf { it.isNotBlank() }
            ?: "Source $num"
        byNumber[num] = NumberedCitation(
            number = num,
            recordingId = recId,
            title = title,
            startSec = c.resolvedStartSec,
            speaker = c.speaker?.takeIf { it.isNotBlank() },
            quote = c.resolvedQuote,
        )
    }

    // Also normalize any raw Markdown recording links [Title @ 12:34](/recordings/73?t=754) -> [n]
    val keyToNum = LinkedHashMap<Pair<Long, Double?>, Int>()
    byNumber.values.forEach { c ->
        if (c.recordingId != null) keyToNum[c.recordingId to c.startSec] = c.number
    }

    val normalizedLinks = LINK_CITE_REGEX.replace(rawAnswer) { m ->
        val label = m.groupValues[1]
        val rid = m.groupValues[2].toLongOrNull() ?: return@replace label
        val sec = m.groupValues[3].toDoubleOrNull()
        val existing = keyToNum[rid to sec]
        val num = if (existing != null) {
            existing
        } else {
            val assigned = nextNum++
            keyToNum[rid to sec] = assigned
            val cleanTitle = label.substringBefore(" @ ").trim()
                .ifBlank { recordingTitlesById[rid] ?: "Recording #$rid" }
            byNumber[assigned] = NumberedCitation(
                number = assigned,
                recordingId = rid,
                title = cleanTitle,
                startSec = sec,
                speaker = null,
                quote = null,
            )
            assigned
        }
        "[$num]"
    }

    val normalizedText = BRACKET_REC_CITE_REGEX.replace(normalizedLinks) { m ->
        val rid = m.groupValues[1].toLongOrNull() ?: return@replace ""
        val sec = m.groupValues[2].toDoubleOrNull()
        val quote = m.groupValues[3].takeIf { it.isNotBlank() }
        val existing = keyToNum[rid to sec]
        val num = if (existing != null) {
            existing
        } else {
            val assigned = nextNum++
            keyToNum[rid to sec] = assigned
            byNumber[assigned] = NumberedCitation(
                number = assigned,
                recordingId = rid,
                title = recordingTitlesById[rid] ?: "Recording #$rid",
                startSec = sec,
                speaker = null,
                quote = quote,
            )
            assigned
        }
        "[$num]"
    }

    return ParsedAmbroseAnswer(
        normalizedText = normalizedText,
        citations = byNumber.values.sortedBy { it.number },
    )
}

/**
 * Renders an Ambrose Markdown-style reply with crisp, symmetrically padded [InlineTextContent]
 * citation badges ([1], [2], ...) that never lose left padding at line wraps, plus a numbered
 * Sources list underneath.
 */
@Composable
fun AmbroseAnswerCardContent(
    rawAnswer: String,
    rawCitations: List<ChatCitationDto>,
    recordingTitlesById: Map<Long, String>,
    onClickCitation: (NumberedCitation) -> Unit,
    modifier: Modifier = Modifier,
) {
    val parsed = remember(rawAnswer, rawCitations, recordingTitlesById) {
        parseAmbroseAnswer(rawAnswer, rawCitations, recordingTitlesById)
    }
    val citationsByNum = remember(parsed.citations) {
        parsed.citations.associateBy { it.number }
    }

    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val bodyColor = MaterialTheme.colorScheme.onSurface

    // Build reusable InlineTextContent map for every cited number so badges render as crisp,
    // centered rounded square/pill chips regardless of line-start/mid/end position.
    val inlineContentMap = remember(parsed.citations, primaryContainer, onPrimaryContainer) {
        parsed.citations.associate { cite ->
            val label = cite.number.toString()
            val widthSp = when {
                label.length >= 3 -> 30.sp
                label.length == 2 -> 24.sp
                else -> 20.sp
            }
            "cite_${cite.number}" to InlineTextContent(
                placeholder = Placeholder(
                    width = widthSp,
                    height = 19.sp,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 1.dp, vertical = 0.5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(primaryContainer)
                        .clickable { onClickCitation(cite) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle).copy(
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = onPrimaryContainer,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }

    val lines = remember(parsed.normalizedText) { parsed.normalizedText.lines() }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trimEnd()
            if (trimmed.isBlank()) {
                Spacer(Modifier.height(2.dp))
                return@forEach
            }
            val (style, content) = when {
                trimmed.startsWith("### ") -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold) to trimmed.removePrefix("### ")
                trimmed.startsWith("## ") -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold) to trimmed.removePrefix("## ")
                trimmed.startsWith("# ") -> MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp) to trimmed.removePrefix("# ")
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") ->
                    MaterialTheme.typography.bodyMedium to "•  ${trimmed.drop(2).trimStart()}"
                else -> MaterialTheme.typography.bodyMedium to trimmed
            }

            val annotated = buildInlineCitedAnnotatedString(
                text = content,
                citationsByNum = citationsByNum,
                accentColor = primary,
                codeBg = codeBg,
            )
            Text(
                text = annotated,
                inlineContent = inlineContentMap,
                style = style,
                color = bodyColor,
            )
        }

        if (parsed.citations.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(2.dp))
            SectionLabel("Sources (${parsed.citations.size})")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                parsed.citations.forEach { cite ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onClickCitation(cite) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${cite.number}",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cite.title,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!cite.quote.isNullOrBlank()) {
                                    Text(
                                        text = "\"${cite.quote}\"",
                                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (cite.startSec != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.PlayArrow,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = formatDuration(cite.startSec),
                                        style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            } else {
                                Icon(
                                    Icons.Outlined.PlayArrow,
                                    contentDescription = "Open recording",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildInlineCitedAnnotatedString(
    text: String,
    citationsByNum: Map<Int, NumberedCitation>,
    accentColor: androidx.compose.ui.graphics.Color,
    codeBg: androidx.compose.ui.graphics.Color,
): AnnotatedString = buildAnnotatedString {
    val combined = Regex("""(\*\*[^*\n]+\*\*|`[^`\n]+`|\[\d{1,3}\])""")
    var lastEnd = 0
    combined.findAll(text).forEach { m ->
        if (m.range.first > lastEnd) {
            append(text.substring(lastEnd, m.range.first))
        }
        val token = m.value
        when {
            token.startsWith("**") && token.endsWith("**") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                    append(token.substring(2, token.length - 2))
                }
            }
            token.startsWith("`") && token.endsWith("`") -> {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg, fontSize = 13.sp)) {
                    append(" ${token.substring(1, token.length - 1)} ")
                }
            }
            INLINE_NUM_REGEX.matches(token) -> {
                val n = token.substring(1, token.length - 1).toIntOrNull()
                if (n != null && citationsByNum.containsKey(n)) {
                    appendInlineContent("cite_$n", "[$n]")
                } else {
                    withStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.SemiBold)) {
                        append(token)
                    }
                }
            }
            else -> append(token)
        }
        lastEnd = m.range.last + 1
    }
    if (lastEnd < text.length) {
        append(text.substring(lastEnd))
    }
}
