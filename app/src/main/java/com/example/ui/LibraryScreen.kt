package com.example.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.theme.MyApplicationTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.Book
import com.example.data.SearchMatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

object Locales {
    val en = mapOf(
        "app_title" to "VAZIR DIGITAL",
        "app_subtitle" to "A minimalist space for thoughts and literature",
        "search_hint" to "Search keywords across all books...",
        "empty_title" to "Library is currently empty",
        "empty_desc" to "Touch the floating button to load your PDF books inside our offline storage database.",
        "edit_details" to "Edit manual details",
        "delete_book" to "Delete book",
        "import_pdf" to "Import PDF Book",
        "book_title" to "Book Title",
        "title_placeholder" to "E.g. Philosophy manual",
        "pdf_attachment" to "PDF File attachment",
        "select_pdf" to "Select PDF...",
        "custom_cover" to "Custom Thumbnail Cover (Optional)",
        "cover_desc" to "Leave blank to auto-generate a premium minimal print thumbnail directly from page 1.",
        "pick_cover" to "Pick cover...",
        "cancel" to "Cancel",
        "import" to "Import Book",
        "edit_metadata" to "Edit Book Metadata",
        "modify_pdf" to "Modify PDF File (Optional)",
        "modify_cover" to "Modify Cover Thumbnail (Optional)",
        "replace_file" to "Replace file...",
        "replace_cover" to "Replace cover...",
        "dismiss" to "Dismiss",
        "save" to "Save Details",
        "find_text" to "Find text in manual...",
        "page_of" to "Page %d of %d",
        "results_for" to "Search Results for \"%s\"",
        "matches_found" to "%d matches found",
        "no_matches" to "No matching phrases found.",
        "favorites" to "Favorites",
        "last_read" to "Last read: p. %d",
        "pages" to "%d pages",
        "attached" to "✓ Attached",
        "none_attached" to "None attached",
        "picked" to "✓ Picked",
        "auto_cover" to "Auto cover active",
        "copied" to "✓ Newly attached",
        "keep_file" to "Keep original file",
        "keep_cover" to "Keep current cover"
    )

    val fa = mapOf(
        "app_title" to "وزیر دیجیتال",
        "app_subtitle" to "فضایی خالص برای اندیشه و مطالعه کتاب‌های الکترونیک",
        "search_hint" to "جستجوی واژگان در تمام کتاب‌ها...",
        "empty_title" to "کتابخانه شما خالی است",
        "empty_desc" to "برای اضافه کردن کتاب‌های پی‌دی‌اف (PDF) دکمه شناور پایین را لمس کنید تا در دیتابیس لوکال ذخیره شوند.",
        "edit_details" to "ویرایش مشخصات کتاب",
        "delete_book" to "حذف دائم کتاب",
        "import_pdf" to "افزودن کتاب جدید (پی‌دی‌اف)",
        "book_title" to "نام یا عنوان کتاب",
        "title_placeholder" to "مثال: دیوان حافظ شیرازی",
        "pdf_attachment" to "بارگذاری فایل PDF کتاب",
        "select_pdf" to "انتخاب فایل PDF...",
        "custom_cover" to "بارگذاری کاور سفارشی (اختیاری)",
        "cover_desc" to "برای ساخت خودکار یک کاور مینیمالیستی تک‌رنگ و گرافیکی از صفحه اول کتاب، این بخش را خالی بگذارید.",
        "pick_cover" to "انتخاب تصویر کاور...",
        "cancel" to "انصراف",
        "import" to "وارد کردن کتاب",
        "edit_metadata" to "ویرایش متادیتا و مشخصات کتاب",
        "modify_pdf" to "تغییر فایل PDF مرتبط (اختیاری)",
        "modify_cover" to "تغییر تصویر کاور کتاب (اختیاری)",
        "replace_file" to "جایگزینی فایل PDF...",
        "replace_cover" to "جایگزینی تصویر جدید...",
        "dismiss" to "بستن",
        "save" to "ذخیره اطلاعات",
        "find_text" to "جستجوی واژگان در کتاب...",
        "page_of" to "صفحه %d از %d",
        "results_for" to "نتایج جستجو برای «%s»",
        "matches_found" to "%d مورد منطبق یافت شد",
        "no_matches" to "هیچ موردی پیدا نشد.",
        "favorites" to "نشان شده",
        "last_read" to "آخرین بار: صفحه %d",
        "pages" to "%d صفحه",
        "attached" to "✓ الصاق شد",
        "none_attached" to "فایلی انتخاب نشده",
        "picked" to "✓ انتخاب شده",
        "auto_cover" to "کاور خودکار فعال است",
        "copied" to "✓ فایل جدید پیوست شد",
        "keep_file" to "حفظ فایل قبلی",
        "keep_cover" to "حفظ کاور قبلی",
        "optional_source" to "سند منبع اختیاری (DOCX, TXT, RTF, ODT, HTML, MD)",
        "select_source" to "انتخاب فایل منبع...",
        "source_attached" to "✓ فایل منبع پیوست شد",
        "no_source_attached" to "بدون منبع. استخراج مستقیم از PDF انجام می‌شود.",
        "modify_source" to "تغییر فایل منبع متن کتاب (اختیاری)",
        "replace_source" to "جایگزینی فایل منبع...",
        "keep_source" to "حفظ فایل منبع قبلی",
        "copied_source" to "✓ فایل منبع جدید پیوست شد"
    )

    fun get(key: String, isPersian: Boolean): String {
        return if (isPersian) {
            fa[key] ?: en[key] ?: key
        } else {
            en[key] ?: key
        }
    }
}

@Composable
fun LibraryScreen(viewModel: LibraryViewModel) {
    val route by viewModel.currentRoute.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val isPersian by viewModel.isPersian.collectAsStateWithLifecycle()

    val layoutDirection = if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr

    MyApplicationTheme(darkTheme = isDarkTheme) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Crossfade(
                    targetState = route,
                    animationSpec = spring(),
                    label = "route_crossfade"
                ) { currentRoute ->
                    when (currentRoute) {
                        is Route.Library -> {
                            LibraryDashboard(viewModel)
                        }
                        is Route.Reader -> {
                            PdfReaderScreen(
                                viewModel = viewModel,
                                bookId = currentRoute.bookId
                            )
                        }
                        is Route.EditBook -> {
                            EditBookWrapper(
                                viewModel = viewModel,
                                bookId = currentRoute.bookId
                            )
                        }
                    }
                }
            }
        }
    }
}

fun getFileNameFromUri(context: android.content.Context, uri: Uri): String {
    var result: String? = null
    if (uri.scheme == "content") {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        try {
            if (cursor != null && cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index != -1) {
                    result = cursor.getString(index)
                }
            }
        } finally {
            cursor?.close()
        }
    }
    if (result == null) {
        result = uri.path
        val cut = result?.lastIndexOf('/') ?: -1
        if (cut != -1) {
            result = result?.substring(cut + 1)
        }
    }
    return result ?: "source_file"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryDashboard(viewModel: LibraryViewModel) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val searchQuery by viewModel.globalSearchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.globalSearchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isGlobalSearching.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val isPersian by viewModel.isPersian.collectAsStateWithLifecycle()

    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                // Branding Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = Locales.get("app_title", isPersian),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = Locales.get("app_subtitle", isPersian),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                            letterSpacing = 0.5.sp
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Dynamic Language Toggle Button
                        Button(
                            onClick = { viewModel.toggleLanguage() },
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("language_toggle"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onBackground
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Text(
                                text = if (isPersian) "EN" else "فارسی",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Style toggler (Light/Dark Monochromatic mode change)
                        IconButton(
                            onClick = { viewModel.toggleTheme() },
                            modifier = Modifier
                                .testTag("light_dark_toggle")
                                .size(38.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle color scheme",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Global Search Input Bar
                SearchBar(
                    query = searchQuery,
                    onQueryChange = { viewModel.setGlobalSearchQuery(it) },
                    onClear = { viewModel.setGlobalSearchQuery("") },
                    placeholder = Locales.get("search_hint", isPersian)
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .testTag("add_book_fab")
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = Locales.get("import_pdf", isPersian)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (searchQuery.trim().length >= 2) {
                // Global Search Results View
                GlobalSearchResultsBlock(
                    query = searchQuery,
                    results = searchResults,
                    isSearching = isSearching,
                    onResultClick = { bookId, pageNumber ->
                        viewModel.navigateTo(Route.Reader(bookId, pageNumber, searchQuery))
                    }
                )
            } else {
                // Natural Books Grid Layout
                if (books.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoStories,
                                contentDescription = null,
                                modifier = Modifier.size(54.dp),
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = Locales.get("empty_title", isPersian),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = Locales.get("empty_desc", isPersian),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        contentPadding = PaddingValues(bottom = 90.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        items(books, key = { it.id }) { book ->
                            BookCardItem(
                                book = book,
                                isPersian = isPersian,
                                onClick = {
                                    viewModel.navigateTo(Route.Reader(book.id, book.lastReadPage))
                                },
                                onToggleFavorite = {
                                    viewModel.toggleFavorite(book)
                                },
                                onDelete = {
                                    viewModel.deleteBook(book)
                                },
                                onEdit = {
                                    viewModel.navigateTo(Route.EditBook(book.id))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ImportBookDialog(
            isPersian = isPersian,
            onDismiss = { showAddDialog = false },
            onImport = { title, pdfUri, coverUri, sourceUri, sourceFilename ->
                viewModel.importBook(title, pdfUri, coverUri, sourceUri, sourceFilename)
                showAddDialog = false
            }
        )
    }
}

@Composable
fun BookCardItem(
    book: Book,
    isPersian: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 2.dp,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Book Cover Graphic Section
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (book.coverImagePath != null) {
                        AsyncImage(
                            model = File(book.coverImagePath),
                            contentDescription = "Cover for ${book.title}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        // Minimalist Geometric Placeholder
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Book,
                                contentDescription = null,
                                modifier = Modifier.size(32.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = book.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Favorite Indicator Overlay (Monochrome ribbon)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier
                                .size(32.dp)
                                .background(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
                                    RoundedCornerShape(6.dp)
                                )
                        ) {
                            Icon(
                                imageVector = if (book.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Toggle favorite status",
                                modifier = Modifier.size(16.dp),
                                tint = if (book.isFavorite) Color.Yellow else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    // Context Menu Trigger Button
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier
                                .size(32.dp)
                                .background(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
                                    RoundedCornerShape(6.dp)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More book controls",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                        ) {
                            DropdownMenuItem(
                                text = { Text(Locales.get("edit_details", isPersian)) },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    onEdit()
                                }
                            )
                            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            DropdownMenuItem(
                                text = { Text(Locales.get("delete_book", isPersian), color = Color.Red) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = Color.Red) },
                                onClick = {
                                    showMenu = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }

                // Title and Page Tracker details
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Text(
                        text = book.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Locales.get("pages", isPersian).replace("%d", book.totalPages.toString()),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )

                        if (book.lastReadPage > 0) {
                            Text(
                                text = Locales.get("last_read", isPersian).replace("%d", (book.lastReadPage + 1).toString()),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    placeholder: String
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = placeholder,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear query inputs",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.onBackground,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("global_search_bar")
    )
}

@Composable
fun GlobalSearchResultsBlock(
    query: String,
    results: List<SearchMatch>,
    isSearching: Boolean,
    onResultClick: (Long, Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Search Results for \"$query\"",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            if (isSearching) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text(
                    text = "${results.size} matches found",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
            }
        }

        if (results.isEmpty() && !isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching phrases found.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
            }
        } else {
            // Group the global search results by book as specified in the spec!
            val groupedMatches = remember(results) {
                results.groupBy { it.book }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                groupedMatches.forEach { (book, matches) ->
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                // Book heading inside grouped search
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(bottom = 10.dp)
                                ) {
                                    if (book.coverImagePath != null) {
                                        AsyncImage(
                                            model = File(book.coverImagePath),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(24.dp, 32.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Book,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = book.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                matches.forEachIndexed { i, match ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onResultClick(book.id, match.pageNumber) }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        // Rounded numeric card
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f),
                                                    RoundedCornerShape(4.dp)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "Page ${match.pageNumber + 1}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                        }

                                        val isRtlSnippet = match.snippet.any { it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFDFF' || it in '\uFE70'..'\uFEFF' }
                                        CompositionLocalProvider(
                                            LocalLayoutDirection provides (if (isRtlSnippet) LayoutDirection.Rtl else LayoutDirection.Ltr)
                                        ) {
                                            Text(
                                                text = match.snippet,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                                                modifier = Modifier.weight(1f),
                                                style = LocalTextStyle.current.copy(
                                                    textDirection = if (isRtlSnippet) androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.Ltr
                                                )
                                            )
                                        }
                                    }

                                    if (i < matches.size - 1) {
                                        Divider(
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * PDF Book Reader Screen View
 */
@Composable
fun PdfReaderScreen(viewModel: LibraryViewModel, bookId: Long) {
    val book by viewModel.activeBook.collectAsStateWithLifecycle()
    val totalPages by viewModel.activeBookPagesTotal.collectAsStateWithLifecycle()
    val currentPage by viewModel.currentPage.collectAsStateWithLifecycle()
    val zoom by viewModel.zoomLevel.collectAsStateWithLifecycle()
    val isFullScreen by viewModel.isFullScreenReader.collectAsStateWithLifecycle()
    val isPersian by viewModel.isPersian.collectAsStateWithLifecycle()

    val localSearchQuery by viewModel.localSearchQuery.collectAsStateWithLifecycle()
    val localMatches by viewModel.localSearchResults.collectAsStateWithLifecycle()
    val activeMatchIndex by viewModel.currentMatchIndex.collectAsStateWithLifecycle()
    val isLocalSearching by viewModel.isLocalSearching.collectAsStateWithLifecycle()

    var showLocalSearch by remember { mutableStateOf(false) }

    // Intercept back actions
    BackHandler {
        if (showLocalSearch) {
            showLocalSearch = false
            viewModel.setLocalSearchQuery("")
        } else {
            viewModel.goBack()
        }
    }

    if (book == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    val currentFile = book!!.pdfFilePath

    Scaffold(
        topBar = {
            if (!isFullScreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewModel.goBack() }) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = Locales.get("dismiss", isPersian),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = book!!.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    // Toolbar actions
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Toggle local in-book search dialog overlay
                        IconButton(
                            onClick = {
                                showLocalSearch = !showLocalSearch
                                if (!showLocalSearch) {
                                    viewModel.setLocalSearchQuery("")
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (showLocalSearch) Icons.Default.SearchOff else Icons.Default.FindInPage,
                                contentDescription = Locales.get("find_text", isPersian),
                                tint = if (showLocalSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                            )
                        }

                        // Fullscreen modes
                        IconButton(onClick = { viewModel.toggleFullScreen() }) {
                            Icon(
                                imageVector = Icons.Default.Fullscreen,
                                contentDescription = Locales.get("dismiss", isPersian),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (!isFullScreen) {
                // Bottom control panel
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .navigationBarsPadding()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .padding(vertical = 12.dp, horizontal = 16.dp)
                ) {
                    if (showLocalSearch) {
                        // In-Book search row configuration
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = localSearchQuery,
                                onValueChange = { viewModel.setLocalSearchQuery(it) },
                                placeholder = {
                                    Text(
                                        Locales.get("find_text", isPersian),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )

                            if (localMatches.isNotEmpty()) {
                                Text(
                                    text = "${activeMatchIndex + 1}/${localMatches.size}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )

                                IconButton(
                                    onClick = { viewModel.navigateToPrevMatch() },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match result")
                                }

                                IconButton(
                                    onClick = { viewModel.navigateToNextMatch() },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match result")
                                }
                            } else if (localSearchQuery.length >= 2 && !isLocalSearching) {
                                Text(
                                    text = Locales.get("no_matches", isPersian),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    // Pagination slider and zoom row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Decrement page
                        IconButton(
                            onClick = { viewModel.selectPage(currentPage - 1) },
                            enabled = currentPage > 0
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous page")
                        }

                        // Page tracker and slider integration
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val pageOfText = Locales.get("page_of", isPersian)
                                .replaceFirst("%d", (currentPage + 1).toString())
                                .replaceFirst("%d", totalPages.toString())
                            Text(
                                text = pageOfText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            if (totalPages > 1) {
                                Slider(
                                    value = currentPage.toFloat(),
                                    onValueChange = { viewModel.selectPage(it.roundToInt()) },
                                    valueRange = 0f..(totalPages - 1).toFloat(),
                                    steps = if (totalPages > 2) totalPages - 2 else 0,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary,
                                        inactiveTrackColor = MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(16.dp)
                                )
                            }
                        }

                        // Increment page
                        IconButton(
                            onClick = { viewModel.selectPage(currentPage + 1) },
                            enabled = currentPage < totalPages - 1
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next page")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Zoom adjustment row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.setZoom(zoom - 0.5f) },
                            modifier = Modifier
                                .size(36.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Zoom out", modifier = Modifier.size(16.dp))
                        }

                        Text(
                            text = "${(zoom * 100).roundToInt()}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        IconButton(
                            onClick = { viewModel.setZoom(zoom + 0.5f) },
                            modifier = Modifier
                                .size(36.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Zoom in", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF222222)) // Keep reader core viewport dark for optimal paper eyesafety
        ) {
            // Immersive gesture-enabled zoom and offsets
            var gestureScale by remember { mutableStateOf(1f) }
            var gestureOffsetX by remember { mutableStateOf(0f) }
            var gestureOffsetY by remember { mutableStateOf(0f) }

            // Sync ViewModel zoom resets
            LaunchedEffect(zoom) {
                gestureScale = zoom
                gestureOffsetX = 0f
                gestureOffsetY = 0f
            }

            // Sync page changes with offset resetting
            LaunchedEffect(currentPage) {
                gestureOffsetX = 0f
                gestureOffsetY = 0f
            }

            // Set up HorizontalPager state
            val pagerState = rememberPagerState(
                initialPage = currentPage,
                pageCount = { totalPages }
            )

            // Two-way sync: PagerState -> ViewModel
            LaunchedEffect(pagerState.currentPage) {
                if (pagerState.currentPage != currentPage) {
                    viewModel.selectPage(pagerState.currentPage)
                }
            }

            // Two-way sync: ViewModel -> PagerState
            LaunchedEffect(currentPage) {
                if (pagerState.currentPage != currentPage) {
                    pagerState.scrollToPage(currentPage)
                }
            }

            val layoutDirection = if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = (gestureScale <= 1.05f),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(0.dp)
                ) { page ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(page) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        val pointersCount = event.changes.size

                                        if (pointersCount > 1) {
                                            // Multi-touch: execute pinch to zoom and pan, consume events
                                            event.changes.forEach { it.consume() }
                                            val zoomChange = event.calculateZoom()
                                            val panChange = event.calculatePan()

                                            gestureScale = (gestureScale * zoomChange).coerceIn(1f, 4f)
                                            if (gestureScale > 1.05f) {
                                                val maxOffsetX = 300f * (gestureScale - 1f)
                                                val maxOffsetY = 500f * (gestureScale - 1f)
                                                gestureOffsetX = (gestureOffsetX + panChange.x).coerceIn(-maxOffsetX, maxOffsetX)
                                                gestureOffsetY = (gestureOffsetY + panChange.y).coerceIn(-maxOffsetY, maxOffsetY)
                                            } else {
                                                gestureOffsetX = 0f
                                                gestureOffsetY = 0f
                                            }
                                        } else if (gestureScale > 1.05f) {
                                            // Zoomed in: single finger drag should pan, consume events
                                            event.changes.forEach { it.consume() }
                                            val panChange = event.calculatePan()
                                            val maxOffsetX = 300f * (gestureScale - 1f)
                                            val maxOffsetY = 500f * (gestureScale - 1f)
                                            gestureOffsetX = (gestureOffsetX + panChange.x).coerceIn(-maxOffsetX, maxOffsetX)
                                            gestureOffsetY = (gestureOffsetY + panChange.y).coerceIn(-maxOffsetY, maxOffsetY)
                                        }
                                        // Zoomed out (gestureScale <= 1.05f) & single finger: do NOT consume events so they propagate to the HorizontalPager!
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                            .pointerInput(page) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (gestureScale > 1.05f) {
                                            gestureScale = 1f
                                            gestureOffsetX = 0f
                                            gestureOffsetY = 0f
                                        } else {
                                            gestureScale = 2.2f
                                        }
                                    },
                                    onTap = {
                                        if (isFullScreen) {
                                            viewModel.toggleFullScreen()
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        PdfPageImage(
                            pdfFilePath = currentFile,
                            pageNumber = page,
                            zoom = gestureScale,
                            modifier = Modifier
                                .graphicsLayer(
                                    scaleX = gestureScale,
                                    scaleY = gestureScale,
                                    translationX = gestureOffsetX,
                                    translationY = gestureOffsetY
                                )
                                .shadow(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .testTag("pdf_view_pane")
                        )
                    }
                }
            }

            // Smart Highlighting Overlay Card for Search Query matches on current page
            val currentMatch = remember(localMatches, currentPage) {
                localMatches.find { it.pageNumber == currentPage }
            }
            if (localSearchQuery.isNotBlank() && currentMatch != null) {
                val normQuery = viewModel.normalizeText(localSearchQuery)
                val sentences = currentMatch.content.split(Regex("[\\n.]+"))
                    .map { it.trim() }
                    .filter { sentence ->
                        val normSentence = viewModel.normalizeText(sentence)
                        normQuery.isNotBlank() && normSentence.contains(normQuery, ignoreCase = true)
                    }
                if (sentences.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (isFullScreen) 80.dp else 24.dp)
                            .padding(horizontal = 24.dp)
                            .fillMaxWidth()
                            .zIndex(15f)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f)
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FindInPage,
                                        contentDescription = "Matched search results highlight on page",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isPersian) "متن منطبق روی این صفحه" else "Matched Text On This Page",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))

                                val joinedText = sentences.joinToString("\n...\n")
                                val annotatedText = buildAnnotatedString {
                                    var currentIdx = 0
                                    if (normQuery.isNotBlank() && joinedText.isNotBlank()) {
                                        val normQueryLen = normQuery.length
                                        while (currentIdx < joinedText.length) {
                                            var foundMatch = false
                                            var matchStart = -1
                                            var matchEnd = -1
                                            
                                            for (i in currentIdx until joinedText.length) {
                                                for (len in normQueryLen..(normQueryLen + 10)) {
                                                    if (i + len <= joinedText.length) {
                                                        val sub = joinedText.substring(i, i + len)
                                                        val normSub = viewModel.normalizeText(sub)
                                                        if (normSub.equals(normQuery, ignoreCase = true) || 
                                                            (normSub.startsWith(normQuery, ignoreCase = true) && normQueryLen >= 3)) {
                                                            matchStart = i
                                                            matchEnd = i + len
                                                            foundMatch = true
                                                            break
                                                        }
                                                    }
                                                }
                                                if (foundMatch) break
                                            }
                                            
                                            if (foundMatch && matchStart != -1 && matchEnd != -1) {
                                                append(joinedText.substring(currentIdx, matchStart))
                                                withStyle(style = SpanStyle(
                                                    background = Color(0xFFFFD54F),
                                                    color = Color.Black,
                                                    fontWeight = FontWeight.Bold
                                                )) {
                                                    append(joinedText.substring(matchStart, matchEnd))
                                                }
                                                currentIdx = matchEnd
                                            } else {
                                                append(joinedText.substring(currentIdx))
                                                break
                                            }
                                        }
                                    } else {
                                        append(joinedText)
                                    }
                                }

                                val isRtlText = joinedText.any { it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFDFF' || it in '\uFE70'..'\uFEFF' }
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides (if (isRtlText) LayoutDirection.Rtl else LayoutDirection.Ltr)
                                ) {
                                    Text(
                                        text = annotatedText,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.fillMaxWidth(),
                                        style = LocalTextStyle.current.copy(
                                            textDirection = if (isRtlText) androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.Ltr
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Exit Fullscreen Mode overlay button
            if (isFullScreen) {
                IconButton(
                    onClick = { viewModel.toggleFullScreen() },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color.White.copy(alpha = 0.8f), CircleShape)
                        .size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FullscreenExit,
                        contentDescription = "Collapse fullscreen views",
                        tint = Color.Black
                    )
                }

                // Quick page indicator count
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Page ${currentPage + 1} of $totalPages",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

/**
 * Clean helper rendering actual pages onto Jetpack Compose surface
 */
@Composable
fun PdfPageImage(
    pdfFilePath: String,
    pageNumber: Int,
    zoom: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(pdfFilePath, pageNumber) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(pdfFilePath, pageNumber) {
        withContext(Dispatchers.IO) {
            try {
                val file = File(pdfFilePath)
                if (!file.exists()) return@withContext
                val input = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(input)
                if (pageNumber in 0 until renderer.pageCount) {
                    val page = renderer.openPage(pageNumber)
                    // High-fidelity standard page resolution with adaptive zoom sizing
                    val baseWidth = 640
                    val baseHeight = 880
                    val width = (baseWidth * zoom).roundToInt().coerceIn(100, 2048)
                    val height = (baseHeight * zoom).roundToInt().coerceIn(150, 2048)

                    val pageBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(pageBitmap)
                    canvas.drawColor(android.graphics.Color.WHITE) // Background fill

                    page.render(pageBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap = pageBitmap
                    page.close()
                }
                renderer.close()
                input.close()
            } catch (e: Exception) {
                Log.e("PdfPageImage", "Failed rendering target PDF page", e)
            }
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Page content ${pageNumber + 1}",
            modifier = modifier,
            contentScale = ContentScale.Fit
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth(0.85f)
                .aspectRatio(0.7f)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Color.Black)
        }
    }
}

/**
 * Import PDF dialog
 */
@Composable
fun ImportBookDialog(
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onImport: (String, Uri, Uri?, Uri?, String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var coverUri by remember { mutableStateOf<Uri?>(null) }
    var sourceUri by remember { mutableStateOf<Uri?>(null) }

    var pdfFilename by remember { mutableStateOf("") }
    var coverFilename by remember { mutableStateOf("") }
    var sourceFilename by remember { mutableStateOf("") }

    val context = LocalContext.current

    // Launcher for PDF choice
    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            pdfUri = uri
            pdfFilename = "File selected"
            if (title.isEmpty()) {
                title = "New Uploaded Book"
            }
        }
    }

    // Launcher for Custom Cover Choice
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            coverUri = uri
            coverFilename = "Image selected"
        }
    }

    // Launcher for Optional Source Document Choice
    val sourcePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            sourceUri = uri
            sourceFilename = getFileNameFromUri(context, uri)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = Locales.get("import_pdf", isPersian),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Title Input
                Text(Locales.get("book_title", isPersian), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text(Locales.get("title_placeholder", isPersian), fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.onSurface
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Pick PDF Attachment
                Text(Locales.get("pdf_attachment", isPersian), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { pdfPicker.launch("application/pdf") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface,
                            contentColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(Locales.get("select_pdf", isPersian), fontSize = 12.sp)
                    }

                    Text(
                        text = if (pdfUri != null) Locales.get("attached", isPersian) else Locales.get("none_attached", isPersian),
                        fontSize = 12.sp,
                        color = if (pdfUri != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Optional custom cover illustration
                Text(Locales.get("custom_cover", isPersian), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    Locales.get("cover_desc", isPersian),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    lineHeight = 14.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { coverPicker.launch("image/*") },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(Locales.get("pick_cover", isPersian), fontSize = 12.sp)
                    }

                    Text(
                        text = if (coverUri != null) Locales.get("picked", isPersian) else Locales.get("auto_cover", isPersian),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Optional Source file picker
                Text(Locales.get("optional_source", isPersian), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { sourcePicker.launch("*/*") },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(Locales.get("select_source", isPersian), fontSize = 12.sp)
                    }

                    Text(
                        text = if (sourceUri != null) sourceFilename else Locales.get("no_source_attached", isPersian),
                        fontSize = 12.sp,
                        color = if (sourceUri != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Actions buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(Locales.get("cancel", isPersian), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            if (pdfUri != null && title.isNotBlank()) {
                                onImport(title, pdfUri!!, coverUri, sourceUri, if (sourceUri != null) sourceFilename else null)
                            }
                        },
                        enabled = pdfUri != null && title.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(Locales.get("import", isPersian), fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/**
 * Edit Book wrapper matching navigation trigger
 */
@Composable
fun EditBookWrapper(viewModel: LibraryViewModel, bookId: Long) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val isPersian by viewModel.isPersian.collectAsStateWithLifecycle()
    val book = remember(books, bookId) {
        books.find { it.id == bookId }
    }

    if (book == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    EditBookDialog(
        book = book,
        isPersian = isPersian,
        onDismiss = { viewModel.goBack() },
        onSave = { updatedTitle, pdfUri, coverUri, sourceUri, sourceFilename ->
            viewModel.updateBook(book, updatedTitle, pdfUri, coverUri, sourceUri, sourceFilename)
            viewModel.goBack()
        }
    )
}

/**
 * Fully functional Edit dialog
 */
@Composable
fun EditBookDialog(
    book: Book,
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Uri?, Uri?, Uri?, String?) -> Unit
) {
    var title by remember { mutableStateOf(book.title) }
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var coverUri by remember { mutableStateOf<Uri?>(null) }
    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var sourceFilename by remember { mutableStateOf("") }

    val context = LocalContext.current

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) pdfUri = uri }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) coverUri = uri }

    val sourcePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            sourceUri = uri
            sourceFilename = getFileNameFromUri(context, uri)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = Locales.get("edit_metadata", isPersian),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Title
                Text(Locales.get("book_title", isPersian), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.onSurface
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Replace PDF
                Text(Locales.get("modify_pdf", isPersian), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { pdfPicker.launch("application/pdf") },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(Locales.get("replace_file", isPersian), fontSize = 12.sp)
                    }

                    Text(
                        text = if (pdfUri != null) Locales.get("copied", isPersian) else Locales.get("keep_file", isPersian),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Replace Cover
                Text(Locales.get("modify_cover", isPersian), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { coverPicker.launch("image/*") },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(Locales.get("replace_cover", isPersian), fontSize = 12.sp)
                    }

                    Text(
                        text = if (coverUri != null) Locales.get("picked", isPersian) else Locales.get("keep_cover", isPersian),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Replace Source
                Text(Locales.get("modify_source", isPersian), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { sourcePicker.launch("*/*") },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(Locales.get("replace_source", isPersian), fontSize = 12.sp)
                    }

                    Text(
                        text = when {
                            sourceUri != null -> sourceFilename
                            book.sourceFilePath != null -> Locales.get("source_attached", isPersian)
                            else -> Locales.get("no_source_attached", isPersian)
                        },
                        fontSize = 12.sp,
                        color = if (sourceUri != null || book.sourceFilePath != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(Locales.get("dismiss", isPersian), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onSave(title, pdfUri, coverUri, sourceUri, if (sourceUri != null) sourceFilename else null)
                            }
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(Locales.get("save", isPersian))
                    }
                }
            }
        }
    }
}

