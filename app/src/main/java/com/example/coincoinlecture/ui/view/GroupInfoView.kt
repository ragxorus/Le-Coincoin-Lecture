package com.example.coincoinlecture.ui.view

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.coincoinlecture.model.Book
import com.example.coincoinlecture.model.Group
import com.example.coincoinlecture.model.GroupLoan
import com.example.coincoinlecture.model.Member

// Infos du groupe : membres ("C'est moi"), livres prêtés, partage du lien, suppression.
@Composable
fun GroupInfoView(
    group: Group?,
    loans: List<GroupLoan>,
    currentUid: String,
    onBack: () -> Unit,
    onAddMember: (groupId: String, member: String) -> Unit,
    onRemoveMember: (groupId: String, member: Member) -> Unit,
    onDeleteGroup: (groupId: String) -> Unit,
    onClaim: (groupId: String, memberId: String) -> Unit,
    loanToBook: (loan: GroupLoan) -> Book?
) {
    if (group == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(title = "Groupe introuvable", onBack = onBack)
            Text("Ce groupe n'existe plus.", modifier = Modifier.padding(16.dp))
        }
        return
    }

    val context = LocalContext.current
    var newMember by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    val isOwner = group.ownerId == currentUid
    val alreadyAssigned = group.members.any { it.uid == currentUid }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Supprimer « ${group.name} » ?",
            message = "Le groupe disparaîtra pour tous ses membres.",
            onConfirm = {
                confirmDelete = false
                onDeleteGroup(group.id)
            },
            onDismiss = { confirmDelete = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(title = group.name, subtitle = "Infos du groupe", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Membres", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            if (group.members.isEmpty()) {
                Text("Aucun membre")
            }
            group.members.forEach { member ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    when {
                        member.uid == currentUid -> Text("${member.name} (moi)", fontWeight = FontWeight.Bold)
                        member.uid != null -> Text("${member.name} ✓")
                        else -> Text(member.name)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (member.uid == null && !alreadyAssigned) {
                            TextButton(onClick = { onClaim(group.id, member.id) }) {
                                Text("C'est moi")
                            }
                        }
                        if (isOwner && member.uid == null) {
                            IconButton(onClick = { onRemoveMember(group.id, member) }) {
                                Icon(Icons.Default.Close, contentDescription = "Retirer ${member.name}")
                            }
                        }
                    }
                }
            }

            if (isOwner) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newMember,
                        onValueChange = { newMember = it },
                        label = { Text("Nouvelle personne") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            onAddMember(group.id, newMember)
                            newMember = ""
                        },
                        enabled = newMember.isNotBlank()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Ajouter")
                    }
                }
            }

            Text(
                "Livres prêtés",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp)
            )
            if (loans.isEmpty()) {
                Text("Aucun livre prêté dans ce groupe")
            }
            loans.forEach { loan ->
                val b: Book? = loanToBook(loan)
                if (b != null) {
                    val since = loan.startDate?.let { " (depuis le $it)" } ?: ""
                    Text("« ${b.title} » : ${loan.ownerName} → ${loan.borrowerName}$since")
                }
            }

            Row(
                modifier = Modifier.padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // copie UNIQUEMENT le code du groupe (sans le message d'invitation)
                OutlinedButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Code du groupe", group.id))
                    Toast.makeText(context, "Code copié", Toast.LENGTH_SHORT).show()
                }) { Text("Copier le code") }
                OutlinedButton(onClick = {
                    val text = "Rejoins mon groupe « ${group.name} » sur CoinCoin !\n" +
                            "coincoin://join/${group.id}\n\n" +
                            "Si le lien ne s'ouvre pas, entre ce code dans l'appli (Groupe → Rejoindre avec un code) :\n" +
                            group.id
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(send, "Partager le groupe"))
                }) { Text("Partager") }
                if (isOwner) {
                    TextButton(onClick = { confirmDelete = true }) { Text("Supprimer le groupe") }
                }
            }
        }
    }
}
