package io.github.murtazanasir.speakr.ui.inquire

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.murtazanasir.speakr.data.api.ChatCitationDto
import io.github.murtazanasir.speakr.data.api.ChatMessageDto
import io.github.murtazanasir.speakr.ui.look.speakrLook

/**
 * Canonical conversation turn shared by both single-recording Ambrose chat
 * and library-wide Ambrose Inquire.
 */
data class AmbroseChatTurn(
    val message: ChatMessageDto,
    val citations: List<ChatCitationDto> = emptyList(),
)

/**
 * Shared Ambrose chat surface: starter prompt empty state, message bubbles with
 * clickable inline citation pills & numbered Sources list, thinking indicator,
 * and message composer bar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AmbroseChatPane(
    turns: List<AmbroseChatTurn>,
    isBusy: Boolean,
    recordingTitlesById: Map<Long, String>,
    emptyTitle: String,
    emptySubtitle: String,
    starterPrompts: List<String>,
    busyLabel: String,
    inputPlaceholder: String,
    onSend: (String) -> Unit,
    onClickCitation: (NumberedCitation) -> Unit,
    modifier: Modifier = Modifier,
    headerContent: @Composable (() -> Unit)? = null,
) {
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(turns.size, turns.lastOrNull()?.message?.content?.length, isBusy) {
        if (turns.isNotEmpty()) {
            listState.scrollToItem((turns.lastIndex + if (isBusy) 1 else 0).coerceAtLeast(0))
        }
    }

    Column(modifier = modifier) {
        headerContent?.invoke()

        if (turns.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(emptyTitle, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    emptySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    starterPrompts.forEach { prompt ->
                        AssistChip(onClick = { onSend(prompt) }, label = { Text(prompt) })
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(turns) { _, turn ->
                    val isUser = turn.message.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                    ) {
                        Surface(
                            shape = speakrLook.cardShape,
                            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else if (speakrLook.isClassic) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = if (isUser || !speakrLook.isClassic) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            tonalElevation = if (isUser || speakrLook.isClassic) 0.dp else 2.dp,
                            modifier = Modifier.fillMaxWidth(0.93f),
                        ) {
                            Column(modifier = Modifier.padding(13.dp)) {
                                if (isUser) {
                                    Text(
                                        text = turn.message.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                } else {
                                    AmbroseAnswerCardContent(
                                        rawAnswer = turn.message.content,
                                        rawCitations = turn.citations,
                                        recordingTitlesById = recordingTitlesById,
                                        onClickCitation = onClickCitation,
                                    )
                                }
                            }
                        }
                    }
                }
                if (isBusy) {
                    item {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(busyLabel, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(inputPlaceholder) },
                maxLines = 3,
                shape = RoundedCornerShape(20.dp),
            )
            IconButton(
                onClick = {
                    val q = input.trim()
                    if (q.isNotEmpty()) {
                        input = ""
                        onSend(q)
                    }
                },
                enabled = !isBusy && input.isNotBlank(),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }
}
