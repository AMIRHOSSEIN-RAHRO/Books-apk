package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.itextpdf.text.pdf.PdfReader
import com.itextpdf.text.pdf.parser.PdfTextExtractor
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

data class SearchMatch(
    val book: Book,
    val pageNumber: Int,
    val snippet: String
)

class BookRepository(private val context: Context) {
    private val appDatabase = AppDatabase.getDatabase(context)
    private val bookDao = appDatabase.bookDao()

    val allBooks: Flow<List<Book>> = bookDao.getAllBooks()

    init {
        // Purge any previously created sample book once, safely recording to SharedPreferences
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            try {
                purgeSampleBooksOnce()
            } catch (e: Exception) {
                Log.e("BookRepository", "Error in init purge", e)
            }
        }

        // Asynchronously check and re-index all existing books once so they are optimally formatted.
        // This makes sure both search, snippet generation, and content formatting are in perfect logical sync.
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            try {
                delay(1200)
                allBooks.first().forEach { book ->
                    val file = File(book.pdfFilePath)
                    if (file.exists()) {
                        Log.d("BookRepository", "Auto re-indexing book for optimal search: ${book.title}")
                        indexBookContent(book.id, file, book.sourceFilePath, book.totalPages)
                    }
                }
            } catch (e: Exception) {
                Log.e("BookRepository", "Failed background auto re-indexing", e)
            }
        }
    }

    /**
     * One-time cleanup for the old template sample book.
     * Uses SharedPreferences flag so it runs only once and NEVER touches user-imported books afterwards.
     */
    suspend fun purgeSampleBooksOnce() = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("app_reader_settings", Context.MODE_PRIVATE)
        val isPurged = prefs.getBoolean("sample_book_purged_once", false)
        if (!isPurged) {
            try {
                val all = bookDao.getAllBooksDirect()
                for (book in all) {
                    // Only match the exact template title or internal minimalist guide path
                    if (book.title == "The Art of Simplicity.pdf" || book.pdfFilePath.contains("minimalist_guide")) {
                        deleteBook(book)
                    }
                }
                prefs.edit().putBoolean("sample_book_purged_once", true).apply()
            } catch (e: Exception) {
                Log.e("BookRepository", "Failed cleaning up sample books once", e)
            }
        }
    }

    fun getBookByIdFlow(id: Long): Flow<Book?> = bookDao.getBookByIdFlow(id)
    suspend fun getBookById(id: Long): Book? = bookDao.getBookById(id)

    /**
     * Imports a PDF, copies it to internal storage, extracts total pages,
     * generates a default cover from page 1, indexes text content page-by-page,
     * and saves details to the Room database.
     */
    suspend fun importNewBook(
        title: String,
        pdfUri: Uri,
        customCoverUri: Uri? = null,
        sourceFileUri: Uri? = null,
        sourceFileName: String? = null
    ): Book = withContext(Dispatchers.IO) {
        val uniqueId = UUID.randomUUID().toString()
        val booksDir = File(context.filesDir, "books").apply { mkdirs() }
        val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
        val sourcesDir = File(context.filesDir, "sources").apply { mkdirs() }

        // 1. Copy PDF to secure internal storage
        val pdfFileName = "pdf_$uniqueId.pdf"
        val destPdfFile = File(booksDir, pdfFileName)
        copyUriToFile(pdfUri, destPdfFile)

        // 2. Determine total page count dynamically using built-in PdfRenderer
        val totalPages = try {
            val pfd = ParcelFileDescriptor.open(destPdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val count = renderer.pageCount
            renderer.close()
            pfd.close()
            count
        } catch (e: Exception) {
            Log.e("BookRepository", "Failed to count PDF pages", e)
            0
        }

        // 3. Resolve cover image (custom or automatically generated from page 1)
        val coverFileName = "cover_$uniqueId.jpg"
        val destCoverFile = File(coversDir, coverFileName)
        var coverImagePath: String? = null

        if (customCoverUri != null) {
            try {
                copyUriToFile(customCoverUri, destCoverFile)
                coverImagePath = destCoverFile.absolutePath
            } catch (e: Exception) {
                Log.e("BookRepository", "Failed to copy custom cover image", e)
            }
        }

        if (coverImagePath == null) {
            // Generate standard clean monochrome cover from page 1
            val success = generateCoverImageFromPdf(destPdfFile, destCoverFile)
            if (success) {
                coverImagePath = destCoverFile.absolutePath
            }
        }

        // 4. Copy optional source text document if uploaded
        var sourceFilePath: String? = null
        if (sourceFileUri != null && sourceFileName != null) {
            val ext = sourceFileName.substringAfterLast('.', "txt")
            val destSourceFile = File(sourcesDir, "source_$uniqueId.$ext")
            try {
                copyUriToFile(sourceFileUri, destSourceFile)
                sourceFilePath = destSourceFile.absolutePath
            } catch (e: Exception) {
                Log.e("BookRepository", "Failed to copy optional source document", e)
            }
        }

        // 5. Save Book record initially to get a database ID
        val dummyBook = Book(
            title = title,
            pdfFilePath = destPdfFile.absolutePath,
            coverImagePath = coverImagePath,
            totalPages = totalPages,
            sourceFilePath = sourceFilePath
        )
        val bookId = bookDao.insertBook(dummyBook)
        val finalBook = dummyBook.copy(id = bookId)

        // 6. Index content (either from source file or falling back to PDF text)
        indexBookContent(bookId, destPdfFile, sourceFilePath, totalPages)

        return@withContext finalBook
    }

    /**
     * Updates an existing book (e.g. title changes, custom covers, modified PDF attachment).
     */
    suspend fun updateBookDetails(
        book: Book,
        newTitle: String,
        newPdfUri: Uri? = null,
        newCoverUri: Uri? = null,
        newSourceUri: Uri? = null,
        newSourceFileName: String? = null
    ): Book = withContext(Dispatchers.IO) {
        var currentBook = book.copy(title = newTitle)
        val uniqueId = UUID.randomUUID().toString()
        var needsReindexing = false

        // If a new PDF file is selected
        if (newPdfUri != null) {
            val oldPdf = File(book.pdfFilePath)
            if (oldPdf.exists()) oldPdf.delete()

            val booksDir = File(context.filesDir, "books").apply { mkdirs() }
            val destPdfFile = File(booksDir, "pdf_$uniqueId.pdf")
            copyUriToFile(newPdfUri, destPdfFile)

            val totalPages = try {
                val pfd = ParcelFileDescriptor.open(destPdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                val count = renderer.pageCount
                renderer.close()
                pfd.close()
                count
            } catch (e: Exception) {
                0
            }

            currentBook = currentBook.copy(
                pdfFilePath = destPdfFile.absolutePath,
                totalPages = totalPages
            )
            needsReindexing = true
        }

        // If a new cover image is selected
        if (newCoverUri != null) {
            // Delete old cover if it was within internal storage
            book.coverImagePath?.let { path ->
                val oldCover = File(path)
                if (oldCover.exists() && path.contains(context.filesDir.absolutePath)) {
                    oldCover.delete()
                }
            }

            val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
            val destCoverFile = File(coversDir, "cover_$uniqueId.jpg")
            try {
                copyUriToFile(newCoverUri, destCoverFile)
                currentBook = currentBook.copy(coverImagePath = destCoverFile.absolutePath)
            } catch (e: Exception) {
                Log.e("BookRepository", "Failed to copy cover image update", e)
            }
        }

        // If a new source text document is uploaded
        if (newSourceUri != null && newSourceFileName != null) {
            // Delete old source document if exists
            book.sourceFilePath?.let { path ->
                val oldSource = File(path)
                if (oldSource.exists() && path.contains(context.filesDir.absolutePath)) {
                    oldSource.delete()
                }
            }

            val sourcesDir = File(context.filesDir, "sources").apply { mkdirs() }
            val ext = newSourceFileName.substringAfterLast('.', "txt")
            val destSourceFile = File(sourcesDir, "source_$uniqueId.$ext")
            try {
                copyUriToFile(newSourceUri, destSourceFile)
                currentBook = currentBook.copy(sourceFilePath = destSourceFile.absolutePath)
                needsReindexing = true
            } catch (e: Exception) {
                Log.e("BookRepository", "Failed to copy source file update", e)
            }
        }

        if (needsReindexing) {
            val pdfFile = File(currentBook.pdfFilePath)
            if (pdfFile.exists()) {
                indexBookContent(book.id, pdfFile, currentBook.sourceFilePath, currentBook.totalPages)
            }
        }

        bookDao.updateBook(currentBook)
        return@withContext currentBook
    }

    /**
     * Updates only internal book variables such as favorites or page location (last read).
     */
    suspend fun saveBookState(book: Book) {
        withContext(Dispatchers.IO) {
            bookDao.updateBook(book)
        }
    }

    /**
     * Deletes a book, its files (PDF and cover image), and its index database definitions.
     */
    suspend fun deleteBook(book: Book) = withContext(Dispatchers.IO) {
        // Delete PDF file
        val pdfFile = File(book.pdfFilePath)
        if (pdfFile.exists()) {
            pdfFile.delete()
        }

        // Delete Cover image if it's stored inside sandbox covers directory
        book.coverImagePath?.let { path ->
            val coverFile = File(path)
            if (coverFile.exists() && path.contains(context.filesDir.absolutePath)) {
                coverFile.delete()
            }
        }

        // Delete optional Source document if it exists in safe sandbox sources directory
        book.sourceFilePath?.let { path ->
            val sourceFile = File(path)
            if (sourceFile.exists() && path.contains(context.filesDir.absolutePath)) {
                sourceFile.delete()
            }
        }

        // Clean db record and text index pages definitions
        bookDao.deletePagesByBookId(book.id)
        bookDao.deleteBook(book)
    }

    private fun normalizeArabicPresentationForms(text: String): String {
        val builder = java.lang.StringBuilder()
        for (char in text) {
            when (char) {
                '\uFE8D', '\uFE8E' -> builder.append('ا')
                '\uFE8F', '\uFE90', '\uFE91', '\uFE92' -> builder.append('ب')
                '\uFE93', '\uFE94' -> builder.append('ة')
                '\uFE95', '\uFE96', '\uFE97', '\uFE98' -> builder.append('ت')
                '\uFE99', '\uFE9A', '\uFE9B', '\uFE9C' -> builder.append('ث')
                '\uFE9D', '\uFE9E', '\uFE9F', '\uFEA0' -> builder.append('ج')
                '\uFEA1', '\uFEA2', '\uFEA3', '\uFEA4' -> builder.append('ح')
                '\uFEA5', '\uFEA6', '\uFEA7', '\uFEA8' -> builder.append('خ')
                '\uFEA9', '\uFEAA' -> builder.append('د')
                '\uFEAB', '\uFEAC' -> builder.append('ذ')
                '\uFEAD', '\uFEAE' -> builder.append('ر')
                '\uFEAF', '\uFEB0' -> builder.append('ز')
                '\uFEB1', '\uFEB2', '\uFEB3', '\uFEB4' -> builder.append('س')
                '\uFEB5', '\uFEB6', '\uFEB7', '\uFEB8' -> builder.append('ش')
                '\uFEB9', '\uFEBA', '\uFEBB', '\uFEBC' -> builder.append('ص')
                '\uFEBD', '\uFEBE', '\uFEBF', '\uFEC0' -> builder.append('ض')
                '\uFEC1', '\uFEC2', '\uFEC3', '\uFEC4' -> builder.append('ط')
                '\uFEC5', '\uFEC6', '\uFEC7', '\uFEC8' -> builder.append('ظ')
                '\uFEC9', '\uFECA', '\uFECB', '\uFECC' -> builder.append('ع')
                '\uFECD', '\uFECE', '\uFECF', '\uFED0' -> builder.append('غ')
                '\uFED1', '\uFED2', '\uFED3', '\uFED4' -> builder.append('ف')
                '\uFED5', '\uFED6', '\uFED7', '\uFED8' -> builder.append('ق')
                '\uFED9', '\uFEDA', '\uFEDB', '\uFEDC' -> builder.append('ك')
                '\uFEDD', '\uFEDE', '\uFEDF', '\uFEE0' -> builder.append('ل')
                '\uFEE1', '\uFEE2', '\uFEE3', '\uFEE4' -> builder.append('م')
                '\uFEE5', '\uFEE6', '\uFEE7', '\uFEE8' -> builder.append('ن')
                '\uFEE9', '\uFEEA', '\uFEEB', '\uFEEC' -> builder.append('ه')
                '\uFEED', '\uFEEE' -> builder.append('و')
                '\uFEEF', '\uFEF0', '\uFBFC', '\uFBFD', '\uFBFE', '\uFBFF' -> builder.append('ی')
                '\uFEF1', '\uFEF2', '\uFEF3', '\uFEF4' -> builder.append('ي')
                '\uFB8E', '\uFB8F', '\uFB90', '\uFB91' -> builder.append('گ')
                '\uFB56', '\uFB57', '\uFB58', '\uFB59' -> builder.append('پ')
                '\uFB7A', '\uFB7B', '\uFB7C', '\uFB7D' -> builder.append('چ')
                '\uFB8A', '\uFB8B' -> builder.append('ژ')
                '\uFB88', '\uFB89' -> builder.append('و')
                '\uFBD3', '\uFBD4', '\uFBD5', '\uFBD6' -> builder.append('و')
                '\uFB92', '\uFB93', '\uFB94', '\uFB95' -> builder.append('گ')
                '\uFEF5', '\uFEF6', '\uFEFB', '\uFEFC' -> builder.append("لا")
                else -> builder.append(char)
            }
        }
        return builder.toString()
    }

    private fun reverseRtlRuns(text: String): String {
        val result = java.lang.StringBuilder()
        var i = 0
        val len = text.length
        
        fun isRtlChar(c: Char): Boolean {
            return (c in '\u0600'..'\u06FF') ||
                   (c in '\u0750'..'\u077F') ||
                   (c in '\uFB50'..'\uFDFF') ||
                   (c in '\uFE70'..'\uFEFF')
        }

        fun isRtlNeutral(c: Char): Boolean {
            return c.isWhitespace() || c == '\u200C' || c == '\u200B' || 
                   c == '.' || c == ',' || c == '،' || c == '؛' || c == '؟' || c == '!' || 
                   c == '-' || c == '(' || c == ')' || c == '[' || c == ']' || c == '{' || c == '}' ||
                   c == ':' || c == '"' || c == '\'' || c == '/' || c == '\\' || c == '*' || c == '+' || c == '='
        }

        fun hasRtlAhead(startIdx: Int): Boolean {
            for (idx in startIdx until len) {
                val c = text[idx]
                if (isRtlChar(c)) return true
                if (!isRtlNeutral(c)) return false
            }
            return false
        }

        while (i < len) {
            val c = text[i]
            if (isRtlChar(c) || (isRtlNeutral(c) && hasRtlAhead(i))) {
                val runStart = i
                var lastRtlIndex = i
                
                while (i < len) {
                    val curr = text[i]
                    if (isRtlChar(curr)) {
                        lastRtlIndex = i
                    } else if (!isRtlNeutral(curr)) {
                        break
                    }
                    i++
                }
                
                val actualEnd = lastRtlIndex + 1
                val rtlPart = text.substring(runStart, actualEnd)
                result.append(rtlPart.reversed())
                
                if (actualEnd < i) {
                    result.append(text.substring(actualEnd, i))
                }
            } else {
                result.append(c)
                i++
            }
        }
        return result.toString()
    }

    private fun convertVisualToLogical(text: String): String {
        val normalizedForms = normalizeArabicPresentationForms(text)
        return normalizedForms.split('\n').map { line ->
            reverseRtlRuns(line)
        }.joinToString("\n")
    }

    fun normalizeText(text: String): String {
        if (text.isBlank()) return ""

        val normalizedForms = normalizeArabicPresentationForms(text)

        var res = normalizedForms
            .replace("\u200C", "") // Remove ZWNJ for matching
            .replace("\u200B", "") // Remove Zero Width Space for matching
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('إ', 'ا')
            .replace('أ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
        return res
    }

    fun normalizeQueryText(text: String): String {
        return normalizeText(text)
    }

    private fun getSearchVariants(query: String): List<String> {
        val trimmedRaw = query.trim()
        if (trimmedRaw.isEmpty()) return emptyList()
        val normalized = normalizeQueryText(trimmedRaw)
        return listOf(trimmedRaw, normalized).distinct()
    }

    /**
     * Performs an integrated offline text search across all books simultaneously.
     */
    suspend fun searchAcrossAllBooks(query: String): List<SearchMatch> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val variants = getSearchVariants(query)
        val allPages = mutableListOf<PdfPage>()
        for (v in variants) {
            allPages.addAll(bookDao.searchPages(v))
        }
        val uniquePages = allPages.distinctBy { it.id }
        
        val results = mutableListOf<SearchMatch>()
        val bookCache = mutableMapOf<Long, Book?>()

        for (page in uniquePages) {
            val book = bookCache.getOrPut(page.bookId) {
                bookDao.getBookById(page.bookId)
            }

            if (book != null) {
                val matchedVariant = variants.find { page.content.contains(it, ignoreCase = true) } ?: query
                val snippet = generateSnippet(page.content, matchedVariant)
                results.add(SearchMatch(book = book, pageNumber = page.pageNumber, snippet = snippet))
            }
        }

        return@withContext results
    }

    /**
     * Performs an in-book text search matching specific book pages.
     */
    suspend fun searchLocalBook(bookId: Long, query: String): List<PdfPage> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val variants = getSearchVariants(query)
        val allPages = mutableListOf<PdfPage>()
        for (v in variants) {
            allPages.addAll(bookDao.searchPagesInBook(bookId, v))
        }
        return@withContext allPages.distinctBy { it.id }
    }

    /**
     * Spawns iTextG extraction in background to parse each page and index content.
     */
    private suspend fun indexPdfPages(bookId: Long, pdfFile: File) = withContext(Dispatchers.IO) {
        var reader: PdfReader? = null
        try {
            reader = PdfReader(pdfFile.absolutePath)
            val totalPages = reader.numberOfPages
            val pagesToIndex = mutableListOf<PdfPage>()

            for (i in 1..totalPages) {
                val rawText = PdfTextExtractor.getTextFromPage(reader, i) ?: ""
                val text = convertVisualToLogical(rawText)
                pagesToIndex.add(
                    PdfPage(
                        bookId = bookId,
                        pageNumber = i - 1, // Store as 0-indexed internally
                        content = text,
                        searchContent = normalizeText(text)
                    )
                )

                // Insert in batches of 50 pages to prevent memory issues for long texts
                if (pagesToIndex.size >= 50) {
                    bookDao.insertPages(pagesToIndex)
                    pagesToIndex.clear()
                }
            }

            if (pagesToIndex.isNotEmpty()) {
                bookDao.insertPages(pagesToIndex)
            }
        } catch (e: Exception) {
            Log.e("BookRepository", "Error parsing PDF for indexing", e)
        } finally {
            try {
                reader?.close()
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    private fun findMatchIndexInOriginal(content: String, query: String): Int {
        val normQuery = normalizeText(query)
        if (normQuery.isBlank()) return -1
        
        val normContent = normalizeText(content)
        val normIndex = normContent.indexOf(normQuery, ignoreCase = true)
        if (normIndex == -1) return -1
        
        // Direct exact match
        val directIndex = content.indexOf(query, ignoreCase = true)
        if (directIndex != -1) return directIndex
        
        // Estimate index and find best matching substring
        if (normContent.isNotEmpty()) {
            val ratio = content.length.toDouble() / normContent.length.toDouble()
            val estimatedStart = (normIndex * ratio).toInt().coerceIn(0, content.length - 1)
            
            val searchStart = (estimatedStart - 50).coerceAtLeast(0)
            val searchEnd = (estimatedStart + normQuery.length + 50).coerceAtMost(content.length)
            
            for (i in searchStart..searchEnd) {
                for (len in normQuery.length..(normQuery.length + 10)) {
                    if (i + len <= content.length) {
                        val sub = content.substring(i, i + len)
                        if (normalizeText(sub).contains(normQuery, ignoreCase = true)) {
                            return i
                        }
                    }
                }
            }
            return estimatedStart
        }
        return -1
    }

    /**
     * Generates a sleek preview snippet around a matching search word.
     */
    private fun generateSnippet(content: String, query: String): String {
        val index = findMatchIndexInOriginal(content, query)
        if (index == -1) return content.take(120) + "..."

        val start = (index - 50).coerceAtLeast(0)
        val end = (index + query.length + 50).coerceAtMost(content.length)

        var snippet = content.substring(start, end).replace('\n', ' ')
        if (start > 0) snippet = "..." + snippet
        if (end < content.length) snippet = snippet + "..."
        return snippet.trim()
    }

    private fun readTextFromUri(uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } ?: ""
    }

    private fun parseHtmlFromUri(uri: Uri): String {
        val rawText = readTextFromUri(uri)
        var cleared = rawText.replace(Regex("<script[\\s\\S]*?>[\\s\\S]*?<\\/script>", RegexOption.IGNORE_CASE), " ")
        cleared = cleared.replace(Regex("<style[\\s\\S]*?>[\\s\\S]*?<\\/style>", RegexOption.IGNORE_CASE), " ")
        cleared = cleared.replace(Regex("<[^>]*>"), " ")
        cleared = cleared
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
        return cleared
    }

    private fun parseRtfFromUri(uri: Uri): String {
        val raw = readTextFromUri(uri)
        val length = raw.length
        val builder = java.lang.StringBuilder()
        var i = 0
        var skipDepth = 0
        
        while (i < length) {
            val c = raw[i]
            if (c == '{') {
                i++
                if (i < length) {
                    if (raw.startsWith("\\fonttbl", i) ||
                        raw.startsWith("\\colortbl", i) ||
                        raw.startsWith("\\stylesheet", i) ||
                        raw.startsWith("\\info", i) ||
                        raw.startsWith("\\*", i) ||
                        raw.startsWith("\\themeData", i) ||
                        raw.startsWith("\\colorscheme", i)
                    ) {
                        skipDepth++
                    }
                }
            } else if (c == '}') {
                if (skipDepth > 0) {
                    skipDepth--
                }
                i++
            } else if (skipDepth > 0) {
                i++
            } else if (c == '\\') {
                i++
                if (i >= length) break
                val next = raw[i]
                if (next == '\\' || next == '{' || next == '}') {
                    builder.append(next)
                    i++
                } else if (next == '\'') {
                    i += 3  // Skip control characters hex
                } else if (next.isLetter()) {
                    val startCmd = i
                    while (i < length && raw[i].isLetter()) {
                        i++
                    }
                    val cmd = raw.substring(startCmd, i)
                    val startNum = i
                    if (i < length && raw[i] == '-') {
                        i++
                    }
                    while (i < length && raw[i].isDigit()) {
                        i++
                    }
                    val numStr = raw.substring(startNum, i)
                    if (i < length && raw[i] == ' ') {
                        i++
                    }
                    if (cmd == "u" && numStr.isNotEmpty()) {
                        try {
                            var code = numStr.toInt()
                            if (code < 0) {
                                code += 65536
                            }
                            builder.append(code.toChar())
                            if (i < length && raw[i] == '?') {
                                i++
                            }
                        } catch (e: Exception) {}
                    } else if (cmd == "par" || cmd == "line") {
                        builder.append("\n")
                    }
                } else {
                    i++
                }
            } else {
                builder.append(c)
                i++
            }
        }
        return builder.toString()
    }

    private fun parseDocxFromUri(uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { inputStream ->
            java.util.zip.ZipInputStream(inputStream).use { zip ->
                var entry = zip.nextEntry
                var rawXml = ""
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        rawXml = zip.bufferedReader(Charsets.UTF_8).readText()
                        break
                    }
                    entry = zip.nextEntry
                }
                if (rawXml.isEmpty()) return@use ""
                val builder = java.lang.StringBuilder()
                val pattern = java.util.regex.Pattern.compile("<w:t[^>]*>(.*?)</w:t>|<w:p\\b|</w:p>")
                val matcher = pattern.matcher(rawXml)
                while (matcher.find()) {
                    val match = matcher.group()
                    if (match.startsWith("<w:t")) {
                        val text = matcher.group(1) ?: ""
                        val docPart = text
                            .replace("&amp;", "&")
                            .replace("&lt;", "<")
                            .replace("&gt;", ">")
                            .replace("&quot;", "\"")
                            .replace("&apos;", "'")
                        builder.append(docPart)
                    } else if (match == "</w:p>") {
                        builder.append("\n")
                    }
                }
                builder.toString()
            }
        } ?: ""
    }

    private fun parseOdtFromUri(uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { inputStream ->
            java.util.zip.ZipInputStream(inputStream).use { zip ->
                var entry = zip.nextEntry
                var rawXml = ""
                while (entry != null) {
                    if (entry.name == "content.xml") {
                        rawXml = zip.bufferedReader(Charsets.UTF_8).readText()
                        break
                    }
                    entry = zip.nextEntry
                }
                if (rawXml.isEmpty()) return@use ""
                val builder = java.lang.StringBuilder()
                var insideTag = false
                val length = rawXml.length
                var i = 0
                val tagBuffer = java.lang.StringBuilder()
                while (i < length) {
                    val c = rawXml[i]
                    if (c == '<') {
                        insideTag = true
                        tagBuffer.clear()
                        tagBuffer.append(c)
                        i++
                    } else if (c == '>') {
                        insideTag = false
                        tagBuffer.append(c)
                        val tag = tagBuffer.toString()
                        if (tag == "</text:p>" || tag == "</text:h>") {
                            builder.append("\n")
                        }
                        i++
                    } else if (insideTag) {
                        tagBuffer.append(c)
                        i++
                    } else {
                        builder.append(c)
                        i++
                    }
                }
                builder.toString()
                    .replace("&amp;", "&")
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .replace("&quot;", "\"")
                    .replace("&apos;", "'")
            }
        } ?: ""
    }

    suspend fun extractTextFromSourceUri(uri: Uri, fileName: String): String = withContext(Dispatchers.IO) {
        try {
            val extension = fileName.substringAfterLast('.', "").lowercase()
            when {
                extension == "txt" || extension == "md" -> readTextFromUri(uri)
                extension == "html" || extension == "htm" -> parseHtmlFromUri(uri)
                extension == "rtf" -> parseRtfFromUri(uri)
                extension == "docx" -> parseDocxFromUri(uri)
                extension == "odt" -> parseOdtFromUri(uri)
                else -> readTextFromUri(uri)
            }
        } catch (e: Exception) {
            Log.e("BookRepository", "Error parsing optional source file: $fileName", e)
            ""
        }
    }

    private fun chunkSourceText(text: String, totalPages: Int): List<String> {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return List(totalPages) { "" }
        }
        if (totalPages <= 1) return listOf(cleanText)

        val paragraphs = cleanText.split(Regex("\\n+"))
        if (paragraphs.size >= totalPages) {
            val pages = List(totalPages) { java.lang.StringBuilder() }
            val paragraphsPerPage = paragraphs.size.toDouble() / totalPages
            for (i in paragraphs.indices) {
                val pIndex = (i / paragraphsPerPage).toInt().coerceIn(0, totalPages - 1)
                pages[pIndex].append(paragraphs[i]).append("\n")
            }
            return pages.map { it.toString().trim() }
        }

        val pages = mutableListOf<String>()
        val totalChars = cleanText.length
        val targetPageSize = totalChars / totalPages
        var currentIndex = 0

        for (p in 0 until totalPages) {
            if (p == totalPages - 1) {
                pages.add(cleanText.substring(currentIndex))
                break
            }

            var nextEnd = currentIndex + targetPageSize
            if (nextEnd >= totalChars) {
                pages.add(cleanText.substring(currentIndex))
                currentIndex = totalChars
                continue
            }

            var spaceIndex = cleanText.indexOf(' ', nextEnd)
            if (spaceIndex == -1 || spaceIndex - nextEnd > 100) {
                spaceIndex = cleanText.lastIndexOf(' ', nextEnd)
            }

            if (spaceIndex != -1 && spaceIndex > currentIndex) {
                pages.add(cleanText.substring(currentIndex, spaceIndex))
                currentIndex = spaceIndex + 1
            } else {
                pages.add(cleanText.substring(currentIndex, nextEnd))
                currentIndex = nextEnd
            }
        }

        while (pages.size < totalPages) {
            pages.add("")
        }
        return pages
    }

    private fun tokenizeAndNormalize(text: String): Set<String> {
        if (text.isBlank()) return emptySet()
        val normalized = normalizeText(text)
        val words = normalized.split(Regex("[\\s\\p{Punct}]+"))
            .map { it.trim() }
            .filter { it.length >= 3 }
        return words.toSet()
    }

    private fun alignSourceTextToPdfPages(
        sourceText: String,
        pdfFile: File,
        totalPages: Int
    ): List<String> {
        val paragraphs = sourceText.split(Regex("\\n+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            
        if (paragraphs.isEmpty() || totalPages <= 0) {
            return List(totalPages) { "" }
        }

        var reader: PdfReader? = null
        val pdfPageTokens = try {
            reader = PdfReader(pdfFile.absolutePath)
            List(totalPages) { pageIdx ->
                val pageText = try {
                    val rawText = PdfTextExtractor.getTextFromPage(reader, pageIdx + 1) ?: ""
                    convertVisualToLogical(rawText)
                } catch (e: Exception) {
                    ""
                }
                tokenizeAndNormalize(pageText)
            }
        } catch (e: Exception) {
            Log.e("BookRepository", "Failed to open PDF for page alignment", e)
            List(totalPages) { emptySet() }
        } finally {
            try {
                reader?.close()
            } catch (e: Exception) {
                // Ignore
            }
        }

        val paragraphsByPage = HashMap<Int, ArrayList<String>>()
        var lastPage = 0

        for ((idx, para) in paragraphs.withIndex()) {
            val paraTokens = tokenizeAndNormalize(para)
            var bestPage = -1
            var maxOverlap = 0

            if (paraTokens.isNotEmpty()) {
                for (pageIdx in 0 until totalPages) {
                    val overlap = paraTokens.intersect(pdfPageTokens[pageIdx]).size
                    if (overlap > maxOverlap) {
                        maxOverlap = overlap
                        bestPage = pageIdx
                    }
                }
            }

            val assignedPage = if (maxOverlap >= 1 && bestPage != -1) {
                bestPage
            } else {
                val progressRatio = idx.toFloat() / paragraphs.size.coerceAtLeast(1)
                val estimatedPage = (progressRatio * totalPages).toInt().coerceIn(0, totalPages - 1)
                if (estimatedPage >= lastPage) estimatedPage else lastPage
            }

            lastPage = assignedPage
            paragraphsByPage.getOrPut(assignedPage) { ArrayList() }.add(para)
        }

        val pageTexts = ArrayList<String>()
        var openedReader: PdfReader? = null
        try {
            openedReader = PdfReader(pdfFile.absolutePath)
        } catch (e: Exception) {
            // Ignore
        }

        for (pageIdx in 0 until totalPages) {
            val pageParas = paragraphsByPage[pageIdx]
            val content = if (pageParas != null && pageParas.isNotEmpty()) {
                pageParas.joinToString("\n\n")
            } else {
                val directText = try {
                    if (openedReader != null) {
                        val rawText = PdfTextExtractor.getTextFromPage(openedReader, pageIdx + 1) ?: ""
                        convertVisualToLogical(rawText)
                    } else ""
                } catch (e: Exception) {
                    ""
                }
                directText
            }
            pageTexts.add(content)
        }

        try {
            openedReader?.close()
        } catch (e: Exception) {
            // Ignore
        }

        return pageTexts
    }

    suspend fun indexBookContent(
        bookId: Long,
        pdfFile: File,
        sourceFilePath: String?,
        totalPagesCount: Int
    ) = withContext(Dispatchers.IO) {
        bookDao.deletePagesByBookId(bookId)

        if (sourceFilePath != null) {
            val sFile = File(sourceFilePath)
            if (sFile.exists()) {
                try {
                    val sUri = Uri.fromFile(sFile)
                    val rawText = extractTextFromSourceUri(sUri, sFile.name)
                    if (rawText.isNotBlank()) {
                        Log.d("BookRepository", "Indexing from attached source file and aligning with PDF: ${sFile.name}")
                        val chunks = alignSourceTextToPdfPages(rawText, pdfFile, totalPagesCount)
                        val pagesToIndex = chunks.mapIndexed { index, content ->
                            PdfPage(
                                bookId = bookId,
                                pageNumber = index,
                                content = content,
                                searchContent = normalizeText(content)
                            )
                        }
                        var i = 0
                        while (i < pagesToIndex.size) {
                            val end = (i + 50).coerceAtMost(pagesToIndex.size)
                            bookDao.insertPages(pagesToIndex.subList(i, end))
                            i += 50
                        }
                        return@withContext
                    }
                } catch (e: Exception) {
                    Log.e("BookRepository", "Failed to index from source file $sourceFilePath, falling back to PDF", e)
                }
            }
        }

        indexPdfPages(bookId, pdfFile)
    }

    private fun copyUriToFile(uri: Uri, destFile: File) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalArgumentException("Cannot open stream for Uri: $uri")
    }

    private fun generateCoverImageFromPdf(pdfFile: File, outputFile: File): Boolean {
        try {
            val input = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(input)
            if (renderer.pageCount > 0) {
                val page = renderer.openPage(0)
                val width = 450
                val height = 600
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)
                canvas.drawColor(android.graphics.Color.WHITE)

                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                renderer.close()
                input.close()

                val out = FileOutputStream(outputFile)
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                out.flush()
                out.close()
                return true
            }
            renderer.close()
            input.close()
        } catch (e: Exception) {
            Log.e("BookRepository", "Failed generating PDF preview cover", e)
        }
        return false
    }
}
