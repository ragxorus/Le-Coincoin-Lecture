package com.example.coincoinlecture.ui.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.model.Group
import com.example.coincoinlecture.model.GroupLoan

// Liste des groupes : un clic ouvre la discussion du groupe.
@Composable
fun GroupView(
    groups: List<Group>,
    loans: List<GroupLoan>,
    onOpenGroup: (groupId: String) -> Unit,
    onCreateGroup: () -> Unit,
    onJoinWithCode: (String) -> Unit
) {
    var showCodeDialog by remember { mutableStateOf(false) }

    if (showCodeDialog) {
        CodeDialog(
            onConfirm = { code ->
                showCodeDialog = false
                onJoinWithCode(extractGroupCode(code))
            },
            onDismiss = { showCodeDialog = false }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedButton(onClick = { showCodeDialog = true }) {
                    Text("Rejoindre avec un code")
                }
            }
            if (groups.isEmpty()) {
                item { Text("Aucun groupe pour le moment. Appuie sur + pour en créer un.") }
            }
            items(groups, key = { it.id }) { group ->
                val loanCount = loans.count { it.groupId == group.id }
                Card(
                    onClick = { onOpenGroup(group.id) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "💬 ${group.name}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            plural(group.members.size, "membre", "membres") +
                                    " · " + plural(loanCount, "livre prêté", "livres prêtés"),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = onCreateGroup,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(40.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Créer un groupe")
        }
    }
}

// Accepte un code seul, un lien coincoin://join/<code>, ou tout le message d'invitation collé :
// dans tous les cas on ne garde que le code.
private fun extractGroupCode(input: String): String {
    Regex("join/([A-Za-z0-9]+)").find(input)?.let { return it.groupValues[1] }
    return input.trim().split(Regex("\\s+")).last()
}

@Composable
private fun CodeDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rejoindre un groupe") },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Code du groupe") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(enabled = code.isNotBlank(), onClick = { onConfirm(code.trim()) }) {
                Text("Rejoindre")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
