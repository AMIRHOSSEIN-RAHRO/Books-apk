package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class Book(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val coverImagePath: String? = null,  // Absolute path to the copied cover image in internal storage
    val pdfFilePath: String,              // Absolute path to the copied PDF in internal storage
    val lastReadPage: Int = 0,            // Last-read page number (0-indexed)
    val totalPages: Int = 0,
    val isFavorite: Boolean = false,
    val sourceFilePath: String? = null,  // Absolute path to the copied source document in internal storage, or null if none
    val dateAdded: Long = System.currentTimeMillis()
)
