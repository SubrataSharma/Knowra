package com.knowra.feature.chat.presentation

import android.content.Intent
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knowra.core.designsystem.components.EvidenceStatusBadge
import com.knowra.core.designsystem.components.answerText
import com.knowra.core.common.model.VoiceLanguage
import com.knowra.core.designsystem.theme.KnowraAccentBrush
import com.knowra.feature.chat.domain.model.Message
import com.knowra.feature.chat.domain.model.MessageStatus
import java.util.Calendar
import java.util.Date

@Composable
fun AskKnowraScreen(
    start: AskStart? = null,
    userName: String? = null,
    viewModel: AskKnowraViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()

    val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val savedAnswerIds by viewModel.savedAnswerIds.collectAsStateWithLifecycle()

    var textInput by remember { mutableStateOf("") }

    // A spoken conversation needs only the microphone button: what is heard goes to Gemini at once,
    // the answer is read aloud, and then the phone listens again. Typed questions stay silent.
    val showMessage: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    val voiceOutput = rememberVoiceOutput()
    val (voiceInput, listen) = rememberVoiceInput(
        language = settings.voiceLanguage,
        onResult = viewModel::onHeard,
        onError = { message ->
            viewModel.endVoiceConversation()
            showMessage(message)
        }
    )
    val voicePhase = uiState.voicePhase
    val isVoiceOn = voicePhase != VoicePhase.OFF
    var readAloudMessageId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(voicePhase) {
        if (isVoiceOn) readAloudMessageId = null
        if (voicePhase != VoicePhase.LISTENING) voiceInput.cancel()
        when (voicePhase) {
            VoicePhase.LISTENING -> {
                voiceOutput.stop()
                listen()
            }
            VoicePhase.SPEAKING -> voiceOutput.speak(
                text = uiState.spokenAnswer,
                voice = viewModel.settings.value ?: settings,
                onDone = viewModel::onAnswerSpoken,
                onError = {
                    viewModel.endVoiceConversation()
                    showMessage(cannotSpeak(settings.voiceLanguage))
                }
            )
            else -> voiceOutput.stop()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.endVoiceConversation()
        voiceOutput.stop()
        readAloudMessageId = null
    }
    BackHandler(enabled = isVoiceOn) { viewModel.endVoiceConversation() }
    KeepScreenOn(isVoiceOn)

    // Read again whenever the screen becomes visible, so the greeting follows the time of day.
    var hourOfDay by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }

    // Saved, so that turning the phone doesn't ask the question again.
    var hasStarted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (start != null && !hasStarted) viewModel.begin(start)
        hasStarted = true
    }

    // The chat is hidden during a spoken conversation, so it moves to the newest answer when that ends.
    LaunchedEffect(messages.size, uiState.currentStreamingText, isVoiceOn) {
        if (isVoiceOn) return@LaunchedEffect
        if (messages.isNotEmpty() || uiState.currentStreamingText.isNotEmpty()) {
            listState.animateScrollToItem((messages.size + (if (uiState.isGenerating) 1 else 0)).coerceAtLeast(0))
        }
    }

    Column(modifier = modifier.fillMaxSize().imePadding()) {
        AnimatedVisibility(visible = uiState.errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = uiState.errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = viewModel::clearError,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        AnimatedVisibility(visible = readAloudMessageId != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reading aloud...",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            voiceOutput.stop()
                            readAloudMessageId = null
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        val isEmptyChat = messages.isEmpty() && !uiState.isGenerating

        if (isVoiceOn) {
            VoicePanel(
                phase = voicePhase,
                level = when (voicePhase) {
                    VoicePhase.LISTENING -> voiceInput.level
                    VoicePhase.SPEAKING -> 0.6f
                    else -> 0f
                },
                text = when (voicePhase) {
                    VoicePhase.LISTENING -> voiceInput.transcript
                    VoicePhase.SPEAKING -> uiState.spokenAnswer
                    else -> messages.lastOrNull { it.role == "USER" }?.content.orEmpty()
                },
                suggestionsHtml = uiState.spokenAnswerSuggestionsHtml.takeIf { voicePhase == VoicePhase.SPEAKING },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        } else if (isEmptyChat) {
            Greeting(
                text = greeting(hourOfDay, userName),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        } else LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                if (msg.role == "USER") {
                    UserMessageBubble(message = msg)
                } else {
                    AssistantResearchCard(
                        message = msg,
                        isSpeaking = readAloudMessageId == msg.id,
                        onPlayTts = {
                            if (readAloudMessageId == msg.id) {
                                voiceOutput.stop()
                                readAloudMessageId = null
                            } else {
                                readAloudMessageId = msg.id
                                voiceOutput.speak(
                                    text = msg.fullSpeech(),
                                    voice = settings,
                                    onDone = { readAloudMessageId = null },
                                    onError = {
                                        readAloudMessageId = null
                                        showMessage(cannotSpeak(settings.voiceLanguage))
                                    }
                                )
                            }
                        },
                        onCopy = {
                            val textToCopy = msg.researchResponse?.let {
                                "${it.directAnswer}\n\n${it.detailedExplanation}"
                            } ?: msg.content
                            clipboardManager.setText(AnnotatedString(textToCopy))
                            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        isSaved = msg.id in savedAnswerIds,
                        onSave = { viewModel.toggleSaved(msg) },
                        onShare = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Knowra Research Insight")
                                putExtra(Intent.EXTRA_TEXT, msg.content)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Insight"))
                        },
                        onRegenerate = {
                            viewModel.sendMessage("Please elaborate further on: ${msg.content.take(50)}")
                        },
                        onSelectFollowUp = { followUp ->
                            viewModel.sendMessage(followUp)
                        }
                    )
                }
            }

            if (uiState.isGenerating) {
                item(key = "active_stream") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.outlineVariant)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Synthesizing with Gemini...",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Button(
                                    onClick = viewModel::cancelGeneration,
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                ) {
                                    Text("Stop", style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = answerText(uiState.currentStreamingText.ifBlank { "Searching and thinking..." }),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        VoiceControls(
            selectedMode = uiState.selectedMode,
            onSelectMode = viewModel::selectMode,
            showLastChat = isEmptyChat && uiState.lastConversationId != null,
            onLastChat = viewModel::openLastConversation,
            showNewChat = !isEmptyChat,
            onNewChat = {
                viewModel.startNewConversation()
                textInput = ""
            },
            voicePhase = voicePhase,
            isMicEnabled = isVoiceOn || !uiState.isGenerating,
            onMicClick = {
                when (voicePhase) {
                    VoicePhase.OFF, VoicePhase.SPEAKING -> viewModel.startListening()
                    VoicePhase.LISTENING -> voiceInput.stop()
                    VoicePhase.THINKING -> viewModel.endVoiceConversation()
                }
            },
            onEndVoice = viewModel::endVoiceConversation,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )

        QuestionField(
            text = textInput,
            onTextChange = { textInput = it },
            canSend = textInput.isNotBlank() && !uiState.isGenerating && !isVoiceOn,
            onSend = {
                viewModel.sendMessage(textInput)
                textInput = ""
            },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
        )
    }
}

private fun cannotSpeak(language: VoiceLanguage) =
    "This phone has no ${language.englishName} voice. You can add one under Text-to-speech in your phone's settings."

@Composable
private fun KeepScreenOn(isOn: Boolean) {
    val view = LocalView.current
    DisposableEffect(isOn) {
        view.keepScreenOn = isOn
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun UserMessageBubble(message: Message) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.padding(start = 48.dp)
        ) {
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantResearchCard(
    message: Message,
    isSpeaking: Boolean,
    isSaved: Boolean,
    onPlayTts: () -> Unit,
    onCopy: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onRegenerate: () -> Unit,
    onSelectFollowUp: (String) -> Unit
) {
    val research = message.researchResponse

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(KnowraAccentBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Knowra",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = DateFormat.getTimeFormat(LocalContext.current).format(Date(message.timestamp)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (research != null) {
                EvidenceStatusBadge(status = research.evidenceStatus)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (message.isStreaming) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (research != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Direct Answer",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = answerText(research.directAnswer),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (research.detailedExplanation.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Detailed Analysis",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = answerText(research.detailedExplanation),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (research.keyFindings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Key Findings",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                research.keyFindings.forEach { finding ->
                    Row(
                        modifier = Modifier.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "• ",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = answerText(finding),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (research.citations.isNotEmpty()) {
                AnswerSources(research.citations, Modifier.padding(top = 14.dp))
            }
            research.searchSuggestionsHtml?.let { SearchSuggestions(it, Modifier.padding(top = 10.dp)) }

            if (message.status == MessageStatus.INTERRUPTED) {
                Text(
                    text = "You stopped this answer before it was finished.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }

            if (research.suggestedFollowUps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Explore Follow-up Questions",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    research.suggestedFollowUps.forEach { followUp ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectFollowUp(followUp) }
                        ) {
                            Text(
                                text = followUp,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPlayTts, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                    contentDescription = if (isSpeaking) "Stop Audio" else "Read aloud",
                    tint = if (isSpeaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(onClick = onSave, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isSaved) "Remove from Library" else "Save to Library",
                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(onClick = onShare, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(onClick = onRegenerate, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Regenerate",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
