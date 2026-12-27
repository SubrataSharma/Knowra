package com.knowra.feature.library.presentation

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knowra.core.ai.parsing.decodeSourceNames
import com.knowra.core.common.model.EvidenceStatus
import com.knowra.core.database.entity.ConversationEntity
import com.knowra.core.database.entity.SavedResearchEntity
import com.knowra.core.database.entity.UserNoteEntity
import com.knowra.core.designsystem.components.EvidenceStatusBadge
import com.knowra.core.designsystem.components.KnowraCard
import com.knowra.core.designsystem.components.MIC_BUTTON_SPACE
import com.knowra.core.designsystem.components.answerText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onListen: (answerId: String) -> Unit,
    onOpenChat: (conversationId: String) -> Unit,
    viewModel: LibraryViewModel? = null,
    modifier: Modifier = Modifier
) {
    val uiState = viewModel?.uiState?.collectAsStateWithLifecycle()?.value ?: LibraryUiState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var search by rememberSaveable { mutableStateOf("") }
    val isMatch: (List<String?>) -> Boolean = { texts -> texts.any { it?.contains(search.trim(), ignoreCase = true) == true } }
    val answers = uiState.savedAnswers.filter { isMatch(listOf(it.title, it.summary, it.detailedExplanation)) }
    val notes = uiState.notes.filter { isMatch(listOf(it.content)) }
    val chats = uiState.chats.filter { isMatch(listOf(it.title)) }

    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search your library") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
        PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Saved answers") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Notes") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Chats") })
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = MIC_BUTTON_SPACE),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                uiState.isLoading -> Unit
                tab == 0 && answers.isEmpty() -> item {
                    EmptyNote(
                        if (search.isBlank()) "Nothing saved yet. After an answer, say \u201Csave this\u201D or tap its bookmark."
                        else "No saved answers match your search."
                    )
                }
                tab == 0 -> items(answers, key = { it.id }) { answer ->
                    SavedAnswerCard(answer, onListen = { onListen(answer.id) }, onRemove = { viewModel?.remove(answer.id) })
                }
                tab == 1 -> {
                    item { NewNote(onAdd = { viewModel?.addNote(it) }) }
                    if (notes.isEmpty() && search.isNotBlank()) item { EmptyNote("No notes match your search.") }
                    items(notes, key = { it.id }) { note ->
                        NoteCard(note, onDelete = { viewModel?.deleteNote(note.id) })
                    }
                }
                chats.isEmpty() -> item {
                    EmptyNote(
                        if (search.isBlank()) "No chats yet. Tap the microphone to start one."
                        else "No chats match your search."
                    )
                }
                else -> items(chats, key = { it.id }) { chat -> ChatCard(chat, onOpen = { onOpenChat(chat.id) }) }
            }
        }
    }
}

@Composable
private fun EmptyNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SavedAnswerCard(answer: SavedResearchEntity, onListen: () -> Unit, onRemove: () -> Unit) {
    var isOpen by rememberSaveable(answer.id) { mutableStateOf(false) }
    KnowraCard(onClick = { isOpen = !isOpen }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(answer.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            EvidenceStatusBadge(
                EvidenceStatus.entries.find { it.name == answer.evidenceStatus } ?: EvidenceStatus.UNVERIFIED
            )
            Text(
                answerText(answer.summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (isOpen) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis
            )
            if (isOpen) {
                answer.detailedExplanation?.takeIf { it.isNotBlank() }?.let {
                    Text(answerText(it), style = MaterialTheme.typography.bodyMedium)
                }
                decodeSourceNames(answer.citationsJson)?.takeIf { it.isNotEmpty() }?.let { sources ->
                    Text(
                        "Sources: " + sources.joinToString { "[${it.index}] ${it.title}" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onListen) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Listen")
                }
                TextButton(onClick = onRemove) { Text("Remove") }
                Spacer(Modifier.weight(1f))
                TimeAgo(answer.savedAt)
            }
        }
    }
}

@Composable
private fun NewNote(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Tap the microphone and say \u201Ctake a note\u201D and your note, or type it here. Knowra uses your notes when it answers. To change how it answers, start with \u201Cfrom now on\u201D.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("New note") },
            trailingIcon = {
                TextButton(onClick = { onAdd(text); text = "" }, enabled = text.isNotBlank()) { Text("Add") }
            },
            shape = RoundedCornerShape(16.dp),
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun NoteCard(note: UserNoteEntity, onDelete: () -> Unit) {
    KnowraCard {
        Column {
            Text(note.content, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimeAgo(note.updatedAt)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}

@Composable
private fun ChatCard(chat: ConversationEntity, onOpen: () -> Unit) {
    KnowraCard(onClick = onOpen) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                chat.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            TimeAgo(chat.updatedAt)
        }
    }
}

@Composable
private fun TimeAgo(time: Long) {
    Text(
        DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
