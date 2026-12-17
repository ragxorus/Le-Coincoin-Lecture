package com.example.coincoinlecture.model

data class Book(
    val id: String = "",
    val isbn : String,
    val title : String,
    val author : String,
    // couverture : image réduite encodée en base64 ("" = pas de couverture)
    val cover: String = "",
    val tags: List<String> = emptyList(),
    // catégorie (rayon) dans laquelle le livre est rangé ; null = pas encore rangé
    val categoryId: String? = null
)
