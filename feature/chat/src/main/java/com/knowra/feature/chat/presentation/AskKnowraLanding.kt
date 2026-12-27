package com.knowra.feature.chat.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.knowra.core.designsystem.components.KnowraMicButton
import com.knowra.core.designsystem.components.VoiceWave
import com.knowra.core.designsystem.theme.AccentOrange
import com.knowra.core.designsystem.theme.KnowraAccentTextBrush

/** "Good evening, Sam". Guests and accounts without a name get the greeting alone. */
internal fun greeting(hourOfDay: Int, displayName: String?): String {
    val partOfDay = when (hourOfDay) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
    val firstName = displayName?.trim()?.substringBefore(' ').orEmpty()
    return if (firstName.isEmpty()) partOfDay else "$partOfDay, $firstName"
}

@Composable
internal fun Greeting(text: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 40.dp), verticalArrangement = Arrangement.Center) {
        Text(text, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "How can I help?",
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Tap the microphone and ask anything. You can also say \u201Cplay my briefing\u201D or \u201Cfollow quantum computing\u201D.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp)
        )
    }
}

/** Shown during a spoken conversation, with what is being heard, asked or read below the wave. */
@Composable
internal fun VoicePanel(
    phase: VoicePhase,
    level: Float,
    text: String,
    suggestionsHtml: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        VoiceWave(level, Modifier.fillMaxWidth().height(180.dp))
        Spacer(Modifier.height(20.dp))
        Text(
            when (phase) {
                VoicePhase.THINKING -> "Thinking..."
                VoicePhase.SPEAKING -> "Speaking..."
                else -> "Listening..."
            },
            style = MaterialTheme.typography.titleLarge.copy(
                brush = KnowraAccentTextBrush,
                fontWeight = FontWeight.Medium
            )
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 32.dp, vertical = 12.dp)
                .heightIn(min = 48.dp)
        )
        suggestionsHtml?.let { SearchSuggestions(it, Modifier.padding(horizontal = 16.dp)) }
    }
}

/** The microphone, with the research mode on its left and "New chat" or "End" on its right. */
@Composable
internal fun VoiceControls(
    selectedMode: ResearchMode,
    onSelectMode: (ResearchMode) -> Unit,
    showNewChat: Boolean,
    onNewChat: () -> Unit,
    showLastChat: Boolean,
    onLastChat: () -> Unit,
    voicePhase: VoicePhase,
    isMicEnabled: Boolean,
    onMicClick: () -> Unit,
    onEndVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVoiceOn = voicePhase != VoicePhase.OFF
    var isMenuOpen by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (!isVoiceOn) {
                ControlPill(onClick = { isMenuOpen = true }) {
                    Text(selectedMode.title, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = "Change research mode",
                        modifier = Modifier.size(16.dp)
                    )
                }
                DropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
                    ResearchMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    mode.title,
                                    color = if (mode == selectedMode) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                onSelectMode(mode)
                                isMenuOpen = false
                            }
                        )
                    }
                }
            }
        }
        KnowraMicButton(
            icon = when (voicePhase) {
                VoicePhase.LISTENING -> Icons.Default.ArrowUpward
                VoicePhase.THINKING -> Icons.Default.Stop
                else -> Icons.Default.Mic
            },
            description = when (voicePhase) {
                VoicePhase.OFF -> "Talk to Knowra"
                VoicePhase.LISTENING -> "Send what I said"
                VoicePhase.THINKING -> "Stop"
                VoicePhase.SPEAKING -> "Interrupt and talk"
            },
            isActive = isVoiceOn,
            enabled = isMicEnabled,
            onClick = onMicClick
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (isVoiceOn) {
                ControlPill(onClick = onEndVoice) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("End", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            } else if (showNewChat) {
                ControlPill(onClick = onNewChat) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New chat", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            } else if (showLastChat) {
                ControlPill(onClick = onLastChat) {
                    Text("Last chat", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ControlPill(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.06f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) { content() }
    }
}

@Composable
internal fun QuestionField(
    text: String,
    onTextChange: (String) -> Unit,
    canSend: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    TextField(
        value = text,
        onValueChange = onTextChange,
        placeholder = { Text("Ask anything...", style = MaterialTheme.typography.bodyLarge) },
        textStyle = MaterialTheme.typography.bodyLarge,
        maxLines = 4,
        trailingIcon = {
            IconButton(onClick = onSend, enabled = canSend) {
                Icon(
                    Icons.Outlined.Navigation,
                    contentDescription = "Send",
                    tint = if (canSend) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(
                1.dp,
                Brush.horizontalGradient(
                    listOf(AccentOrange.copy(alpha = 0.7f), Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.16f))
                ),
                shape
            )
    )
}
