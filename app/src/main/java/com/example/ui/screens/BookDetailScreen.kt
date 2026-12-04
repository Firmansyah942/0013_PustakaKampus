package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Book
import com.example.data.model.BookWriteRequest
import com.example.data.model.Category
import com.example.data.model.UiState
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.ui.components.BookCoverImage
import com.example.ui.components.BookFormDialog
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.StockBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    bookId: Int,
    currentUser: User?,
    bookDetailState: UiState<Book>,
    categories: List<Category>,
    isBusy: Boolean,
    actionMessage: String?,
    onLoadBook: (Int) -> Unit,
    onBorrowBook: (Int, Int) -> Unit,
    onDownloadPreview: (Book) -> Unit,
    onUpdateBook: (Int, BookWriteRequest, () -> Unit) -> Unit,
    onDeleteBook: (Int, () -> Unit) -> Unit,
    onClearMessage: () -> Unit,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showBorrowDialog by remember { mutableStateOf(false) }
    var borrowDuration by remember { mutableIntStateOf(7) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(bookId) {
        onLoadBook(bookId)
    }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearMessage()
        }
    }

    val loadedBook = (bookDetailState as? UiState.Success)?.data

    if (showBorrowDialog && loadedBook != null) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) showBorrowDialog = false },
            icon = { Icon(Icons.Outlined.MenuBook, contentDescription = null) },
            title = { Text("Konfirmasi Peminjaman Buku") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Anda akan meminjam \"${loadedBook.judul}\" dari Rak ${loadedBook.kodeRak}.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Pilih Durasi Peminjaman:",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = borrowDuration == 7,
                            onClick = { borrowDuration = 7 },
                            label = { Text("7 Hari (Reguler)") }
                        )
                        FilterChip(
                            selected = borrowDuration == 14,
                            onClick = { borrowDuration = 14 },
                            label = { Text("14 Hari (Riset)") }
                        )
                    }
                    Text(
                        text = "Keterlambatan pengembalian dikenakan denda Rp 2.000 / hari.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        onBorrowBook(loadedBook.idBook, borrowDuration)
                        showBorrowDialog = false
                    },
                    modifier = Modifier.testTag("confirm_borrow_button")
                ) {
                    Text("Ajukan Peminjaman")
                }
            },
            dismissButton = {
                TextButton(enabled = !isBusy, onClick = { showBorrowDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showEditDialog && loadedBook != null) {
        BookFormDialog(
            editingBook = loadedBook,
            categories = categories,
            isBusy = isBusy,
            onDismiss = { showEditDialog = false },
            onSubmit = { req ->
                onUpdateBook(loadedBook.idBook, req) { showEditDialog = false }
            }
        )
    }

    if (showDeleteConfirm && loadedBook != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Buku dari Katalog?") },
            text = { Text("Buku \"${loadedBook.judul}\" akan dihapus permanen dari database server.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteBook(loadedBook.idBook, onBack)
                    },
                    modifier = Modifier.testTag("confirm_delete_book_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detail Literatur") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("book_detail_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    if (currentUser?.role == UserRole.ADMIN && loadedBook != null) {
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("detail_edit_book_button")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit Buku")
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("detail_delete_book_button")
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus Buku")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (bookDetailState) {
                is UiState.Loading -> LoadingStateView("Memuat detail literatur...")
                is UiState.Error -> ErrorStateView(
                    message = bookDetailState.message,
                    onRetry = { onLoadBook(bookId) }
                )
                is UiState.Success -> {
                    val book = bookDetailState.data
                    Column(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            BookCoverImage(
                                coverUrl = book.coverUrl,
                                title = book.judul,
                                modifier = Modifier.size(width = 118.dp, height = 166.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StockBadge(stock = book.stokTersedia)
                                Text(
                                    text = book.judul,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Text(
                                    text = book.penulis,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Inventory2,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${book.namaKategori} • ${book.kodeRak}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }

                        // Metadata Grid Card
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Informasi Bibliografi",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                MetaRow("ISBN", book.isbn)
                                MetaRow("Penerbit", book.penerbit)
                                MetaRow("Tahun Terbit", book.tahunTerbit.toString())
                                MetaRow("Lokasi Rak", book.kodeRak)
                                MetaRow("Stok Tersedia", "${book.stokTersedia} eksemplar")
                            }
                        }

                        // Synopsis
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Sinopsis & Ringkasan",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = book.sinopsis?.takeIf { it.isNotBlank() }
                                        ?: "Literatur akademik resmi koleksi perpustakaan kampus untuk menunjang kegiatan perkuliahan dan penelitian mahasiswa maupun dosen.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Primary Actions
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { showBorrowDialog = true },
                                enabled = book.stokTersedia > 0 && !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("borrow_book_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Book,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (book.stokTersedia > 0) "Pinjam Buku Ini" else "Stok Sedang Kosong"
                                )
                            }

                            OutlinedButton(
                                onClick = { onDownloadPreview(book) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("download_ebook_preview_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Unduh Preview E-Book (PDF Lokal)")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
