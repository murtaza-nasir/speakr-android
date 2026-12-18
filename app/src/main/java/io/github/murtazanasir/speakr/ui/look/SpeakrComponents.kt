package io.github.murtazanasir.speakr.ui.look

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ViewSidebar
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import androidx.compose.ui.unit.sp
import kotlin.math.max

/**
 * Primary surface card that adapts to the selected look style:
 * - Classic: crisp hairline-bordered flat card matching Speakr Web.
 * - Material: borderless tonal-elevated M3 container with softer corner rounding.
 */
@Composable
fun SpeakrCard(
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    cornerRadius: Dp = Dp.Unspecified,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isClassic = speakrLook.isClassic
    val resolvedRadius = if (cornerRadius != Dp.Unspecified) cornerRadius else speakrLook.cardRadius
    val resolvedColor = if (containerColor != Color.Unspecified) {
        containerColor
    } else if (isClassic) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val shape = RoundedCornerShape(resolvedRadius)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = resolvedColor,
        border = if (isClassic) BorderStroke(1.dp, borderColor) else null,
        tonalElevation = if (isClassic) 0.dp else 2.dp,
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

enum class StatusTone {
    SUCCESS, PROCESSING, PENDING, DANGER, WARNING, INFO, INCOGNITO, NEUTRAL
}

@Composable
fun StatusPill(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val p = speakrLook.palette
    val (bg, fg) = when (tone) {
        StatusTone.SUCCESS -> p.successContainer to p.onSuccessContainer
        StatusTone.PROCESSING -> p.processingContainer to p.onProcessingContainer
        StatusTone.PENDING -> p.surfaceContainer to p.text2
        StatusTone.DANGER -> p.dangerContainer to p.onDangerContainer
        StatusTone.WARNING -> p.warningContainer to p.onWarningContainer
        StatusTone.INFO -> p.infoContainer to p.onInfoContainer
        StatusTone.INCOGNITO -> p.incognitoContainer to p.onIncognitoContainer
        StatusTone.NEUTRAL -> p.chipBg to p.chipFg
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SpeakerPill(
    name: String,
    colorIndex: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val sc = SpeakrColors.speakerColor(colorIndex, speakrLook.dark)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(sc.bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(sc.fg.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = name.trim().firstOrNull()?.uppercase() ?: "?",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = sc.fg,
            )
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = sc.fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TagPill(
    name: String,
    hexColor: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val baseColor = SpeakrColors.parseHex(hexColor, SpeakrColors.TAG_FALLBACK)
    val dark = speakrLook.dark
    val bg = if (dark) baseColor.copy(alpha = 0.22f) else baseColor.copy(alpha = 0.13f)
    val border = baseColor.copy(alpha = if (dark) 0.45f else 0.30f)
    val fg = if (dark) Color.White.copy(alpha = 0.92f) else baseColor
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(baseColor),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Interactive seekable audio waveform bar rendered from normalized peaks (0f..1f).
 */
@Composable
fun WaveformScrubber(
    peaks: List<Float>,
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    barHeight: Dp = 44.dp,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.outlineVariant
    val bars = if (peaks.isEmpty()) DefaultPeaks else peaks

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onSeek((offset.x / size.width).coerceIn(0f, 1f))
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        onSeek((change.position.x / size.width).coerceIn(0f, 1f))
                    }
                }
            },
    ) {
        val count = bars.size
        if (count == 0) return@Canvas
        val gap = 2.dp.toPx()
        val totalGap = gap * (count - 1)
        val barWidth = max(2.dp.toPx(), (size.width - totalGap) / count)
        val step = (size.width / count)
        val midY = size.height / 2f
        val playedX = size.width * progress.coerceIn(0f, 1f)

        bars.forEachIndexed { i, amp ->
            val x = i * step
            val h = (amp.coerceIn(0.08f, 1f) * size.height * 0.88f)
            val color = if (x <= playedX) activeColor else inactiveColor
            drawRoundRect(
                color = color,
                topLeft = Offset(x, midY - h / 2f),
                size = Size(barWidth.coerceAtMost(step - 1f).coerceAtLeast(1.5f), h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
        // Playhead indicator
        drawLine(
            color = activeColor,
            start = Offset(playedX, 2.dp.toPx()),
            end = Offset(playedX, size.height - 2.dp.toPx()),
            strokeWidth = 2.dp.toPx(),
        )
    }
}

private val DefaultPeaks = List(48) { idx ->
    val phase = idx * 0.45
    (0.25f + 0.55f * kotlin.math.abs(kotlin.math.sin(phase)).toFloat() *
        (0.6f + 0.4f * kotlin.math.cos(idx * 0.19).toFloat())).coerceIn(0.12f, 0.95f)
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun SpeakrMarkdown(
    content: String,
    modifier: Modifier = Modifier,
) {
    val base = MaterialTheme.typography
    Markdown(
        content = content,
        modifier = modifier,
        typography = markdownTypography(
            h1 = base.titleLarge.copy(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
            h2 = base.titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
            h3 = base.titleSmall.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
            h4 = base.titleSmall.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
            text = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
            paragraph = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
            ordered = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
            bullet = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
            list = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
            code = base.bodySmall.merge(MonoTextStyle),
        ),
    )
}

/**
 * Canonical sidebar collapse/expand button shared by Recordings, Ambrose, and Settings
 * in two-pane unfolded-foldable and tablet layouts.
 */
@Composable
fun SidebarToggleButton(
    isSidebarOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.ViewSidebar,
            contentDescription = if (isSidebarOpen) "Collapse sidebar" else "Expand sidebar",
            tint = if (isSidebarOpen) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            modifier = Modifier.scale(scaleX = -1f, scaleY = 1f),
        )
    }
}

enum class SidebarSide { START, END }

/**
 * Smooth, GPU-accelerated collapsible two-pane layout for unfolded foldables and tablets.
 *
 * Instead of animating layout width frame-by-frame (which forces expensive 60–120 Hz text and
 * LazyColumn reflow in the detail pane), the detail pane settles to its docked or full width
 * in a single pass while the sidebar slides smoothly via [graphicsLayer] translation + alpha.
 * Supports both leading navigation sidebars ([SidebarSide.START]) and trailing inspector
 * panels ([SidebarSide.END]).
 */
@Composable
fun CollapsibleTwoPaneLayout(
    sidebarVisible: Boolean,
    sidebarWidth: Dp,
    modifier: Modifier = Modifier,
    sidebarSide: SidebarSide = SidebarSide.START,
    sidebar: @Composable () -> Unit,
    detail: @Composable () -> Unit,
) {
    val progress by animateFloatAsState(
        targetValue = if (sidebarVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "sidebarSlide",
    )
    val density = LocalDensity.current
    val sidebarWidthPx = with(density) { sidebarWidth.toPx() }
    val isDockedOpen = sidebarVisible && progress > 0.995f
    val isEnd = sidebarSide == SidebarSide.END

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        // Detail pane: docks once the sidebar finishes opening, or expands once on close.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (!isEnd && isDockedOpen) sidebarWidth else 0.dp,
                    end = if (isEnd && isDockedOpen) sidebarWidth else 0.dp,
                ),
        ) {
            detail()
        }

        // Sidebar pane: remains composed only while open or sliding; pure GPU translation.
        if (sidebarVisible || progress > 0.005f) {
            Surface(
                modifier = Modifier
                    .align(if (isEnd) Alignment.CenterEnd else Alignment.CenterStart)
                    .width(sidebarWidth)
                    .fillMaxHeight()
                    .zIndex(2f)
                    .graphicsLayer {
                        translationX = if (isEnd) {
                            sidebarWidthPx * (1f - progress)
                        } else {
                            -sidebarWidthPx * (1f - progress)
                        }
                        alpha = (progress * 1.25f).coerceIn(0f, 1f)
                    },
                color = MaterialTheme.colorScheme.background,
                shadowElevation = if (isDockedOpen) 0.dp else 10.dp,
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isEnd) {
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        sidebar()
                    }
                    if (!isEnd) {
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

/**
 * Legacy wrapper kept for callers that only pass a sidebar slot; prefers [CollapsibleTwoPaneLayout]
 * when paired with a heavy detail pane.
 */
@Composable
fun CollapsibleSidebarContainer(
    visible: Boolean,
    sidebarWidth: Dp,
    content: @Composable () -> Unit,
) {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "sidebarWidth",
    )
    if (visible || progress > 0.005f) {
        val currentWidth = sidebarWidth * progress
        Row(
            modifier = Modifier
                .width(currentWidth)
                .fillMaxHeight()
                .clipToBounds(),
        ) {
            Box(
                modifier = Modifier
                    .width(sidebarWidth)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = progress },
            ) {
                content()
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/**
 * Canonical fixed-height (`64 dp`) top app bar shared by every screen (`Record`, `Ambrose`,
 * `Settings`, `RecordingDetailPane`) so headers and bottom dividers align identically across
 * every tab and across two-pane foldable / tablet splits.
 */
@Composable
fun SpeakrTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    compactTitle: Boolean = false,
    showBottomDivider: Boolean = true,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(SpeakrTokens.TopBarHeight)
                .background(MaterialTheme.colorScheme.surface)
                .padding(
                    start = if (navigationIcon != null) SpeakrTokens.SpaceXs else SpeakrTokens.SpaceLg,
                    end = SpeakrTokens.SpaceMd,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpeakrTokens.SpaceXs),
        ) {
            if (navigationIcon != null) {
                navigationIcon()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = if (compactTitle) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpeakrTokens.SpaceXs),
                content = actions,
            )
        }
        if (showBottomDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/**
 * Canonical header / section action pill (`36 dp` fixed height, full pill radius) used uniformly
 * for `Import`, `Filters`, `Regenerate / Generate`, and `Preview / Edit` across the entire app.
 */
@Composable
fun SpeakrActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = SpeakrTokens.HeaderActionHeight,
) {
    val containerColor = when {
        active -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val iconTint = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(SpeakrTokens.RadiusPill),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.height(height),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = SpeakrTokens.SpaceMd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = contentColor,
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(SpeakrTokens.IconSm),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Canonical clickable selector row for dropdown and dialog pickers (Folder, Spoken Language,
 * AI Output Language, Date From/To) enforcing uniform height, border, typography, and radii.
 */
@Composable
fun SpeakrSelectorRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color = MaterialTheme.colorScheme.primary,
    placeholder: Boolean = false,
    showChevron: Boolean = true,
) {
    Surface(
        onClick = onClick,
        shape = speakrLook.fieldShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = SpeakrTokens.SpaceMd, vertical = SpeakrTokens.SpaceSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = leadingIconTint,
                    modifier = Modifier.size(SpeakrTokens.IconMd),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (placeholder) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(SpeakrTokens.IconMd),
                )
            }
        }
    }
}

/**
 * Canonical header row for ModalBottomSheets.
 */
@Composable
fun SpeakrSheetHeader(
    title: String,
    onDone: (() -> Unit)? = null,
    doneLabel: String = "Done",
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (onDone != null) {
            TextButton(onClick = onDone) { Text(doneLabel) }
        }
    }
}

/**
 * Horizontally scrollable [Row] that automatically displays a subtle edge fade gradient and
 * tappable chevron hints (`<` / `>`) whenever additional items sit off-screen, so users never
 * miss hidden tabs, chips, or toolbar actions.
 */
@Composable
fun HorizontalScrollFadeRow(
    modifier: Modifier = Modifier,
    fadeColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(6.dp),
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val canLeft = scrollState.canScrollBackward
    val canRight = scrollState.canScrollForward

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canLeft) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(36.dp)
                    .clickable { scope.launch { scrollState.animateScrollBy(-320f) } },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = "Scroll left",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
                    .padding(contentPadding),
                horizontalArrangement = horizontalArrangement,
                verticalAlignment = verticalAlignment,
                content = content,
            )
            if (canLeft) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(16.dp)
                        .height(36.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(fadeColor, Color.Transparent),
                            ),
                        ),
                )
            }
            if (canRight) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(16.dp)
                        .height(36.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, fadeColor),
                            ),
                        ),
                )
            }
        }
        if (canRight) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(36.dp)
                    .clickable { scope.launch { scrollState.animateScrollBy(320f) } },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "Scroll right for more options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

fun formatDuration(seconds: Double?): String {
    if (seconds == null || seconds.isNaN() || seconds < 0) return "0:00"
    val total = seconds.toLong()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatFileSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024 && idx < units.lastIndex) {
        value /= 1024
        idx++
    }
    return if (idx == 0) "${value.toLong()} B" else "%.1f %s".format(value, units[idx])
}
