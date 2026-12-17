package com.example.coincoinlecture.model

// Un message du chat d'un groupe (Groups/{groupId}/Messages/{id}).
data class ChatMessage(
    val id: String,
    val senderUid: String,
    val senderName: String,
    val text: String,
    val createdAt: Long          // millisecondes depuis 1970
)
