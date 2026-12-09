package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pdf_pages")
data class PdfPage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val pageNumber: Int,     // 0-indexed page index (for simple programmatic alignment)
    val content: String,     // Extracted text content from this page exactly as written
    val searchContent: String = "" // Pre-normalized copy of content for search
)
