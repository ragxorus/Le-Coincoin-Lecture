package com.example.coincoinlecture.ui.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.model.ChatMessage
import com.example.coincoinlecture.model.Group
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Ce qu'on affiche dans la liste : un message, ou une pastille de date.
private sealed interface ChatItem {
    data class Msg(val message: ChatMessage) : ChatItem
    data class Day(val label: String, val key: String) : ChatItem
}

// Les messages arrivent du plus récent au plus ancien : on ajoute une pastille de date
// après le dernier message de chaque jour (donc au-dessus à l'écran, la liste étant inversée).
private fun buildItems(messages: List<ChatMessage>): List<ChatItem> {
    val zone = ZoneId.systemDefault()
    fun dayOf(m: ChatMessage): LocalDate = Instant.ofEpochMilli(m.createdAt).atZone(zone).toLocalDate()

    val out = ArrayList<ChatItem>()
    messages.forEachIndexed { i, m ->
        out.add(ChatItem.Msg(m))
        val older = messages.getOrNull(i + 1)
        if (older == null || dayOf(older) != dayOf(m)) {
            out.add(ChatItem.Day(dayLabel(dayOf(m)), m.id))
        }
    }
    return out
}

private fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Aujourd'hui"
        today.minusDays(1) -> "Hier"
        else -> date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH))
    }
}

private fun timeLabel(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm"))

// Fenêtre de discussion d'un groupe.
@Composable
fun GroupChatView(
    group: Group?,
    messages: List<ChatMessage>,        // du plus récent au plus ancien
    currentUid: String,
    onSend: (String) -> Unit,
    onBack: () -> Unit,
    onOpenInfo: () -> Unit
) {
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val chatItems = remember(messages) { buildItems(messages) }

    // quand un nouveau message arrive : on descend en bas, sauf si on lit l'historique
    // (un message qu'on vient d'envoyer fait toujours descendre)
    val newest = messages.firstOrNull()
    LaunchedEffect(newest?.id) {
        if (newest != null &&
            (listState.firstVisibleItemIndex <= 2 || newest.senderUid == currentUid)
        ) {
            listState.animateScrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        ScreenTopBar(
            title = group?.name ?: "Groupe",
            subtitle = group?.let { plural(it.members.size, "membre", "membres") },
            onBack = onBack,
            actions = {
                IconButton(onClick = onOpenInfo) {
                    Icon(Icons.Default.Info, contentDescription = "Infos du groupe")
                }
            }
        )

        Box(modifier = Modifier.weight(1f)) {
            if (messages.isEmpty()) {
                Text(
                    "Aucun message pour le moment. Dis bonjour !",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp)
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                reverseLayout = true,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    chatItems,
                    key = {
                        when (it) {
                            is ChatItem.Msg -> "m-" + it.message.id
                            is ChatItem.Day -> "d-" + it.key
                        }
                    }
                ) { item ->
                    when (item) {
                        is ChatItem.Msg -> MessageBubble(
                            message = item.message,
                            mine = item.message.senderUid == currentUid
                        )
                        is ChatItem.Day -> DayChip(item.label)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Message") },
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                enabled = draft.isNotBlank(),
                onClick = {
                    onSend(draft)
                    draft = ""
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Envoyer")
            }
        }
    }
}

@Composable
private fun DayChip(label: String) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage, mine: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (mine) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomEnd = if (mine) 4.dp else 16.dp,
                bottomStart = if (mine) 16.dp else 4.dp
            ),
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!mine) {
                    Text(
                        message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(message.text)
                Text(
                    timeLabel(message.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}
