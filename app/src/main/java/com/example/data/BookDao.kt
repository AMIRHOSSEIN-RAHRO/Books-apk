package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY dateAdded DESC")
    fun getAllBooks(): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    suspend fun getBookById(id: Long): Book?

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    fun getBookByIdFlow(id: Long): Flow<Book?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: Book): Long

    @Update
    suspend fun updateBook(book: Book)

    @Delete
    suspend fun deleteBook(book: Book)

    // Index pages operations
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPages(pages: List<PdfPage>)

    @Query("DELETE FROM pdf_pages WHERE bookId = :bookId")
    suspend fun deletePagesByBookId(bookId: Long)

    // Global Search across pages
    @Query("SELECT * FROM pdf_pages WHERE searchContent LIKE '%' || :query || '%'")
    suspend fun searchPages(query: String): List<PdfPage>

    // In-Book Search of pages
    @Query("SELECT * FROM books")
    suspend fun getAllBooksDirect(): List<Book>

    @Query("SELECT * FROM pdf_pages WHERE bookId = :bookId AND searchContent LIKE '%' || :query || '%' ORDER BY pageNumber ASC")
    suspend fun searchPagesInBook(bookId: Long, query: String): List<PdfPage>
}
