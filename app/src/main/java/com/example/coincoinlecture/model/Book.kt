package com.example.coincoinlecture.model

import java.time.LocalDate

data class Book(
    val id: String = "",
    val isbn : String,
    val title : String,
    val author : String,
    val cover: String = "",
    val tags: List<String> = emptyList()
){}