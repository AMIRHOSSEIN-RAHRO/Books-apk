package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Book
import com.example.data.BookRepository
import com.example.data.PdfPage
import com.example.data.SearchMatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed class Route {
    object Library : Route()
    data class Reader(val bookId: Long, val initialPage: Int = -1, val searchQuery: String? = null) : Route()
    data class EditBook(val bookId: Long) : Route()
}

@OptIn(FlowPreview::class)
class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BookRepository(application)

    // Navigation backstack state
    private val _currentRoute = MutableStateFlow<Route>(Route.Library)
    val currentRoute: StateFlow<Route> = _currentRoute.asStateFlow()

    // Library books
    val books: StateFlow<List<Book>> = repository.allBooks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    // Global Search State
    private val _globalSearchQuery = MutableStateFlow("")
    val globalSearchQuery: StateFlow<String> = _globalSearchQuery.asStateFlow()

    private val _globalSearchResults = MutableStateFlow<List<SearchMatch>>(emptyList())
    val globalSearchResults: StateFlow<List<SearchMatch>> = _globalSearchResults.asStateFlow()

    private val _isGlobalSearching = MutableStateFlow(false)
    val isGlobalSearching: StateFlow<Boolean> = _isGlobalSearching.asStateFlow()

    // Import State
    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _importProgress = MutableStateFlow<String?>(null)
    val importProgress: StateFlow<String?> = _importProgress.asStateFlow()

    // Reader State
    private val _activeBook = MutableStateFlow<Book?>(null)
    val activeBook: StateFlow<Book?> = _activeBook.asStateFlow()

    private val _activeBookPagesTotal = MutableStateFlow(0)
    val activeBookPagesTotal: StateFlow<Int> = _activeBookPagesTotal.asStateFlow()

    private val _currentPage = MutableStateFlow(0)
    val currentPage: StateFlow<Int> = _currentPage.asStateFlow()

    private val _zoomLevel = MutableStateFlow(1f)
    val zoomLevel: StateFlow<Float> = _zoomLevel.asStateFlow()

    private val _isFullScreenReader = MutableStateFlow(false)
    val isFullScreenReader: StateFlow<Boolean> = _isFullScreenReader.asStateFlow()

    // In-Book Local Search State
    private val _localSearchQuery = MutableStateFlow("")
    val localSearchQuery: StateFlow<String> = _localSearchQuery.asStateFlow()

    private val _localSearchResults = MutableStateFlow<List<PdfPage>>(emptyList())
    val localSearchResults: StateFlow<List<PdfPage>> = _localSearchResults.asStateFlow()

    private val _currentMatchIndex = MutableStateFlow(-1)
    val currentMatchIndex: StateFlow<Int> = _currentMatchIndex.asStateFlow()

    private val _isLocalSearching = MutableStateFlow(false)
    val isLocalSearching: StateFlow<Boolean> = _isLocalSearching.asStateFlow()

    // Dark/Light State
    private val _isDarkTheme = MutableStateFlow(true) // Start with elegant premium Dark Mode as default
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    // Language State: Persian by default as requested
    private val _isPersian = MutableStateFlow(true)
    val isPersian: StateFlow<Boolean> = _isPersian.asStateFlow()

    fun toggleLanguage() {
        _isPersian.value = !_isPersian.value
    }

    init {
        // Setup Reactive Global Search
        viewModelScope.launch {
            _globalSearchQuery
                .debounce(350)
                .distinctUntilChanged()
                .collect { query ->
                    if (query.trim().length >= 2) {
                        _isGlobalSearching.value = true
                        val matches = repository.searchAcrossAllBooks(query.trim())
                        _globalSearchResults.value = matches
                        _isGlobalSearching.value = false
                    } else {
                        _globalSearchResults.value = emptyList()
                    }
                }
        }

        // Setup Reactive In-Book Search
        viewModelScope.launch {
            combine(
                _localSearchQuery,
                _activeBook.map { it?.id }.distinctUntilChanged()
            ) { query, bookId ->
                Pair(query, bookId)
            }
            .debounce(250)
            .collect { (query, bookId) ->
                if (bookId != null && query.trim().length >= 2) {
                    _isLocalSearching.value = true
                    val results = repository.searchLocalBook(bookId, query.trim())
                    _localSearchResults.value = results
                    if (results.isNotEmpty()) {
                        val index = results.indexOfFirst { it.pageNumber == _currentPage.value }
                        if (index != -1) {
                            _currentMatchIndex.value = index
                        } else {
                            _currentMatchIndex.value = 0
                            _currentPage.value = results[0].pageNumber
                        }
                    } else {
                        _currentMatchIndex.value = -1
                    }
                    _isLocalSearching.value = false
                } else {
                    _localSearchResults.value = emptyList()
                    _currentMatchIndex.value = -1
                }
            }
        }

        // Clean up and purge old template sample book once (safe via SharedPreferences)
        viewModelScope.launch(Dispatchers.IO) {
            repository.purgeSampleBooksOnce()
        }
    }

    fun toggleTheme() {
        _isDarkTheme.value = !_isDarkTheme.value
    }

    // Navigation triggers
    fun navigateTo(route: Route) {
        _currentRoute.value = route
        if (route is Route.Reader) {
            setupReader(route.bookId, route.initialPage, route.searchQuery)
        } else if (route is Route.Library) {
            clearReader()
        }
    }

    fun goBack() {
        _currentRoute.value = Route.Library
        clearReader()
    }

    // Set search queries
    fun setGlobalSearchQuery(query: String) {
        _globalSearchQuery.value = query
    }

    fun setLocalSearchQuery(query: String) {
        _localSearchQuery.value = query
    }

    /**
     * Imports a PDF file chosen by user
     */
    fun importBook(
        title: String,
        pdfUri: Uri,
        testCoverUri: Uri? = null,
        sourceUri: Uri? = null,
        sourceFileName: String? = null
    ) {
        viewModelScope.launch {
            _isImporting.value = true
            _importProgress.value = "Indexing and processing PDF pages..."
            try {
                repository.importNewBook(title, pdfUri, testCoverUri, sourceUri, sourceFileName)
                _importProgress.value = "Import successful!"
            } catch (e: Exception) {
                Log.e("LibraryViewModel", "Error importing book", e)
                _importProgress.value = "Import failed: ${e.localizedMessage}"
            } finally {
                _isImporting.value = false
                _importProgress.value = null
            }
        }
    }

    /**
     * Edits a book's basic assets
     */
    fun updateBook(
        book: Book,
        newTitle: String,
        updatedPdf: Uri? = null,
        updatedCover: Uri? = null,
        updatedSource: Uri? = null,
        updatedSourceFileName: String? = null
    ) {
        viewModelScope.launch {
            _isImporting.value = true
            _importProgress.value = "Updating book assets..."
            try {
                repository.updateBookDetails(book, newTitle, updatedPdf, updatedCover, updatedSource, updatedSourceFileName)
                _importProgress.value = "Update complete"
            } catch (e: Exception) {
                _importProgress.value = "Update failed: ${e.localizedMessage}"
            } finally {
                _isImporting.value = false
                _importProgress.value = null
            }
        }
    }

    /**
     * Deletes a book from physical drive & database
     */
    fun deleteBook(book: Book) {
        viewModelScope.launch {
            repository.deleteBook(book)
        }
    }

    /**
     * Toggles favorite status of book
     */
    fun toggleFavorite(book: Book) {
        viewModelScope.launch {
            repository.saveBookState(book.copy(isFavorite = !book.isFavorite))
        }
    }

    // Reader UI events
    fun selectPage(index: Int) {
        val total = _activeBookPagesTotal.value
        if (index in 0 until total) {
            _currentPage.value = index
            saveActiveBookPageState(index)
        }
    }

    fun setZoom(level: Float) {
        _zoomLevel.value = level.coerceIn(1f, 4f)
    }

    fun toggleFullScreen() {
        _isFullScreenReader.value = !_isFullScreenReader.value
    }

    // In-Book search traversal
    fun navigateToNextMatch() {
        val matches = _localSearchResults.value
        val currentIndex = _currentMatchIndex.value
        if (matches.isNotEmpty() && currentIndex != -1) {
            val nextIndex = (currentIndex + 1) % matches.size
            _currentMatchIndex.value = nextIndex
            _currentPage.value = matches[nextIndex].pageNumber
            saveActiveBookPageState(matches[nextIndex].pageNumber)
        }
    }

    fun navigateToPrevMatch() {
        val matches = _localSearchResults.value
        val currentIndex = _currentMatchIndex.value
        if (matches.isNotEmpty() && currentIndex != -1) {
            val prevIndex = if (currentIndex - 1 < 0) matches.size - 1 else currentIndex - 1
            _currentMatchIndex.value = prevIndex
            _currentPage.value = matches[prevIndex].pageNumber
            saveActiveBookPageState(matches[prevIndex].pageNumber)
        }
    }

    private fun setupReader(bookId: Long, initialPage: Int, searchQuery: String? = null) {
        viewModelScope.launch {
            val book = repository.getBookById(bookId)
            if (book != null) {
                _activeBook.value = book
                _activeBookPagesTotal.value = book.totalPages
                _currentPage.value = if (initialPage >= 0) initialPage else book.lastReadPage
                _zoomLevel.value = 1f
                _isFullScreenReader.value = false
                _localSearchQuery.value = searchQuery ?: ""
                _localSearchResults.value = emptyList()
                _currentMatchIndex.value = -1
            }
        }
    }

    private fun saveActiveBookPageState(pageIndex: Int) {
        val book = _activeBook.value
        if (book != null) {
            viewModelScope.launch {
                val updated = book.copy(lastReadPage = pageIndex)
                _activeBook.value = updated
                repository.saveBookState(updated)
            }
        }
    }

    private fun clearReader() {
        _activeBook.value = null
        _currentPage.value = 0
        _zoomLevel.value = 1f
        _isFullScreenReader.value = false
        _localSearchQuery.value = ""
        _localSearchResults.value = emptyList()
        _currentMatchIndex.value = -1
    }

    fun normalizeText(text: String): String {
        return repository.normalizeText(text)
    }
}
