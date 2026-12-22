package io.github.murtazanasir.speakr.ui.shell

import io.github.murtazanasir.speakr.data.recorder.RecordingService
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.murtazanasir.speakr.R
import io.github.murtazanasir.speakr.data.recorder.RecorderState
import io.github.murtazanasir.speakr.data.repo.PlaybackState
import io.github.murtazanasir.speakr.ui.look.MonoTextStyle
import io.github.murtazanasir.speakr.ui.look.formatDuration
import io.github.murtazanasir.speakr.ui.look.speakrLook

enum class SpeakrTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    RECORDINGS("Recordings", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    RECORD("Record", Icons.Filled.Mic, Icons.Outlined.Mic),
    INQUIRE("Ambrose", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

/**
 * Adaptive navigation shell tailored for phones, folded cover screens, unfolded foldables, and tablets:
 * - Compact (< 600dp): sleek bottom bar (auto-hidden when IME is open)
 * - Medium / Expanded (unfolded Fold, tablets): NavigationRail with Speakr apricot mark + quick Record FAB
 * - Persistent live recording banner + mini audio player bar across tabs.
 */
@Composable
fun AdaptiveShell(
    selectedTab: SpeakrTab,
    onSelectTab: (SpeakrTab) -> Unit,
    recorderState: RecorderState,
    playbackState: PlaybackState,
    positionMsFlow: StateFlow<Long>? = null,
    pendingUploadCount: Int,
    onToggleMiniPlayPause: () -> Unit,
    onCloseMiniPlayer: () -> Unit,
    onOpenPlayingRecording: (Long) -> Unit,
    showBottomBar: Boolean = true,
    showMiniPlayer: Boolean = playbackState.recordingId != null && selectedTab != SpeakrTab.RECORDINGS,
    content: @Composable () -> Unit,
) {
    val layout = LocalAdaptiveLayout.current
    val palette = speakrLook.palette
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    if (layout.useNavigationRail) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            NavigationRail(
                modifier = Modifier
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                containerColor = if (speakrLook.isClassic) {
                    MaterialTheme.colorScheme.background
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                header = {
                    Box(
                        modifier = Modifier
                            .padding(top = 12.dp, bottom = 10.dp)
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.brandApricotBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                            contentDescription = "Speakr",
                            modifier = Modifier.size(36.dp),
                        )
                    }
                },
            ) {
                Spacer(Modifier.height(8.dp))
                SpeakrTab.entries.forEach { tab ->
                    val badgeCount = if (tab == SpeakrTab.RECORD) pendingUploadCount else 0
                    NavigationRailItem(
                        selected = selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        icon = {
                            BadgedTabIcon(
                                icon = if (selectedTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                label = tab.label,
                                badgeCount = badgeCount,
                                activeDot = tab == SpeakrTab.RECORD && recorderState.isRecording,
                            )
                        },
                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                ActiveRecorderBanner(
                    visible = recorderState.isRecording && selectedTab != SpeakrTab.RECORD,
                    state = recorderState,
                    onOpenRecorder = { onSelectTab(SpeakrTab.RECORD) },
                )
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    content()
                }
                MiniPlayerBar(
                    playbackState = playbackState,
                    positionMsFlow = positionMsFlow,
                    visible = showMiniPlayer,
                    onTogglePlayPause = onToggleMiniPlayPause,
                    onClose = onCloseMiniPlayer,
                    onOpen = { playbackState.recordingId?.let(onOpenPlayingRecording) },
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            ActiveRecorderBanner(
                visible = recorderState.isRecording && selectedTab != SpeakrTab.RECORD,
                state = recorderState,
                onOpenRecorder = { onSelectTab(SpeakrTab.RECORD) },
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                content()
            }
            MiniPlayerBar(
                playbackState = playbackState,
                positionMsFlow = positionMsFlow,
                visible = showMiniPlayer,
                onTogglePlayPause = onToggleMiniPlayPause,
                onClose = onCloseMiniPlayer,
                onOpen = { playbackState.recordingId?.let(onOpenPlayingRecording) },
            )
            AnimatedVisibility(visible = showBottomBar && !imeVisible) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        SpeakrTab.entries.forEach { tab ->
                            val badgeCount = if (tab == SpeakrTab.RECORD) pendingUploadCount else 0
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { onSelectTab(tab) },
                                icon = {
                                    BadgedTabIcon(
                                        icon = if (selectedTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                        label = tab.label,
                                        badgeCount = badgeCount,
                                        activeDot = tab == SpeakrTab.RECORD && recorderState.isRecording,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgedTabIcon(
    icon: ImageVector,
    label: String,
    badgeCount: Int,
    activeDot: Boolean,
) {
    val palette = speakrLook.palette
    BadgedBox(
        badge = {
            when {
                activeDot -> Badge(containerColor = palette.danger)
                badgeCount > 0 -> Badge { Text(if (badgeCount > 9) "9+" else "$badgeCount") }
            }
        },
    ) {
        Icon(icon, contentDescription = label)
    }
}

@Composable
private fun ActiveRecorderBanner(
    visible: Boolean,
    state: RecorderState,
    onOpenRecorder: () -> Unit,
) {
    val palette = speakrLook.palette
    AnimatedVisibility(visible = visible) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.dangerContainer)
                .statusBarsPadding()
                .clickable(onClick = onOpenRecorder)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(palette.danger),
            )
            Text(
                text = if (state.isPaused) "Recording paused" else "Recording in progress",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.onDangerContainer,
                modifier = Modifier.weight(1f),
            )
            val live by RecordingService.state.collectAsState()
            Text(
                text = formatDuration(live.elapsedMs / 1000.0),
                style = MaterialTheme.typography.labelLarge.merge(MonoTextStyle),
                color = palette.onDangerContainer,
            )
        }
    }
}

@Composable
private fun MiniPlayerBar(
    playbackState: PlaybackState,
    positionMsFlow: StateFlow<Long>? = null,
    visible: Boolean,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    onOpen: () -> Unit,
) {
    AnimatedVisibility(visible = visible) {
        val livePositionMs = positionMsFlow?.collectAsState()?.value ?: playbackState.positionMs
        val progress = if (playbackState.durationMs > 0) {
            (livePositionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(36.dp)) {
                    Icon(
                        if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playbackState.title.ifBlank { "Recording" },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${formatDuration(livePositionMs / 1000.0)} / ${formatDuration(playbackState.durationMs / 1000.0)}",
                        style = MaterialTheme.typography.bodySmall.merge(MonoTextStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close player")
                }
            }
        }
    }
}
