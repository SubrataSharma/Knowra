package com.knowra.feature.home.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knowra.core.common.model.spokenList
import com.knowra.core.designsystem.components.EvidenceStatusBadge
import com.knowra.core.designsystem.components.KnowraCard
import com.knowra.core.designsystem.components.MIC_BUTTON_SPACE
import com.knowra.core.designsystem.components.answerText

/** The daily briefing is made to be heard: one button plays it, and what was said can be read here afterwards. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    onPlayBriefing: () -> Unit,
    onAsk: (question: String) -> Unit,
    onFindTopics: () -> Unit,
    viewModel: HomeViewModel? = null,
    modifier: Modifier = Modifier
) {
    val uiState = viewModel?.uiState?.collectAsStateWithLifecycle()?.value ?: HomeUiState()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel?.refreshDay() }
    val briefing = uiState.briefing

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = MIC_BUTTON_SPACE),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!uiState.isLoading) item {
            KnowraCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = when {
                            uiState.topics.isEmpty() -> "Follow a topic to get a daily briefing"
                            briefing == null -> "Your briefing is ready to play"
                            else -> "Today's briefing"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (briefing != null) EvidenceStatusBadge(status = briefing.evidenceStatus)
                    Text(
                        text = when {
                            uiState.topics.isEmpty() -> "Tap the microphone and say \u201Cfollow quantum computing\u201D, or choose a topic."
                            briefing == null -> "Hear what's new in ${spokenList(uiState.topics)}."
                            else -> briefing.summary
                        }.let(::answerText),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when {
                        uiState.topics.isEmpty() -> IconButtonWithText(Icons.Default.Add, "Choose topics", onFindTopics)
                        briefing == null -> IconButtonWithText(Icons.Default.PlayArrow, "Play briefing", onPlayBriefing)
                        else -> IconButtonWithText(Icons.Default.PlayArrow, "Play again", onPlayBriefing)
                    }
                }
            }
        }

        if (briefing != null) items(briefing.findings) { finding ->
            KnowraCard {
                Text(answerText(finding), style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (uiState.topics.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Ask about one topic", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.topics.forEach { topic ->
                        SuggestionChip(onClick = { onAsk("What's new in $topic?") }, label = { Text(topic) })
                    }
                }
            }
        }
    }
}

@Composable
private fun IconButtonWithText(icon: ImageVector, text: String, onClick: () -> Unit) {
    Button(onClick) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(text)
    }
}
