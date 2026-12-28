package com.knowra.feature.research.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knowra.core.designsystem.components.KnowraCard
import com.knowra.core.designsystem.components.MIC_BUTTON_SPACE

private data class SuggestedTopic(val name: String, val description: String)

/** Ideas to start with. Anything else can be followed too, by voice or by typing it. */
private val suggestedTopics = listOf(
    SuggestedTopic("AI reasoning models", "Models that think before they answer"),
    SuggestedTopic("AI safety", "Keeping AI systems reliable and under control"),
    SuggestedTopic("Quantum computing", "New hardware, error correction and uses"),
    SuggestedTopic("Gene editing", "CRISPR and new treatments"),
    SuggestedTopic("Cancer research", "Trials, treatments and early detection"),
    SuggestedTopic("Climate science", "What new measurements and models show"),
    SuggestedTopic("Battery technology", "Storage for cars, phones and the grid"),
    SuggestedTopic("Space exploration", "Missions, telescopes and discoveries")
)

@Composable
fun ExploreScreen(
    onAsk: (question: String) -> Unit,
    viewModel: ExploreViewModel? = null,
    modifier: Modifier = Modifier
) {
    val followed = viewModel?.followedTopics?.collectAsStateWithLifecycle()?.value.orEmpty()
    val suggestions = suggestedTopics.filter { topic -> followed.none { it.equals(topic.name, ignoreCase = true) } }
    var newTopic by remember { mutableStateOf("") }
    val followNewTopic = {
        if (newTopic.isNotBlank()) viewModel?.follow(newTopic)
        newTopic = ""
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = MIC_BUTTON_SPACE),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Tap the microphone and say \u201Cfollow\u201D and any topic, or type it here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = newTopic,
                    onValueChange = { newTopic = it },
                    placeholder = { Text("Any topic") },
                    trailingIcon = {
                        TextButton(onClick = followNewTopic, enabled = newTopic.isNotBlank()) { Text("Follow") }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { followNewTopic() }),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (followed.isNotEmpty()) {
            item { SectionTitle("Topics you follow") }
            items(followed, key = { "followed $it" }) { topic ->
                TopicCard(topic, "Tap to hear what's new", "Unfollow", { onAsk("What's new in $topic?") }) {
                    viewModel?.unfollow(topic)
                }
            }
        }

        if (suggestions.isNotEmpty()) {
            item { SectionTitle("Suggested topics") }
            items(suggestions, key = { it.name }) { topic ->
                TopicCard(topic.name, topic.description, "Follow", { onAsk("What's new in ${topic.name}?") }) {
                    viewModel?.follow(topic.name)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun TopicCard(name: String, description: String, action: String, onClick: () -> Unit, onAction: () -> Unit) {
    KnowraCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(onClick = onAction) { Text(action, style = MaterialTheme.typography.labelMedium) }
        }
    }
}
