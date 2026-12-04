package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalArchiveManager
import com.example.data.model.Book
import com.example.data.model.BookWriteRequest
import com.example.data.model.Category
import com.example.data.model.UiState
import com.example.data.remote.LibraryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CatalogViewModel(
    private val repository: LibraryRepository,
    private val archiveManager: LocalArchiveManager
) : ViewModel() {

    private val _booksState = MutableStateFlow<UiState<List<Book>>>(UiState.Loading)
    val booksState: StateFlow<UiState<List<Book>>> = _booksState.asStateFlow()

    private val _categoriesState = MutableStateFlow<UiState<List<Category>>>(UiState.Loading)
    val categoriesState: StateFlow<UiState<List<Category>>> = _categoriesState.asStateFlow()

    private val _bookDetailState = MutableStateFlow<UiState<Book>>(UiState.Loading)
    val bookDetailState: StateFlow<UiState<Book>> = _bookDetailState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<Int?>(null)
    val selectedCategoryId: StateFlow<Int?> = _selectedCategoryId.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var searchJob: Job? = null

    init {
        refreshCatalog()
    }

    fun refreshCatalog() {
        loadCategories()
        loadBooks()
    }

    fun loadCategories() {
        viewModelScope.launch {
            _categoriesState.value = UiState.Loading
            repository.getCategories()
                .onSuccess { list -> _categoriesState.value = UiState.Success(list) }
                .onFailure { err ->
                    _categoriesState.value = UiState.Error(err.message ?: "Gagal memuat kategori")
                }
        }
    }

    fun loadBooks() {
        viewModelScope.launch {
            _booksState.value = UiState.Loading
            repository.getBooks(_searchQuery.value, _selectedCategoryId.value)
                .onSuccess { list -> _booksState.value = UiState.Success(list) }
                .onFailure { err ->
                    _booksState.value = UiState.Error(err.message ?: "Gagal memuat katalog buku")
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(250)
            loadBooks()
        }
    }

    fun onCategorySelected(categoryId: Int?) {
        _selectedCategoryId.value = if (_selectedCategoryId.value == categoryId) null else categoryId
        loadBooks()
    }

    fun loadBookDetail(bookId: Int) {
        viewModelScope.launch {
            _bookDetailState.value = UiState.Loading
            repository.getBookById(bookId)
                .onSuccess { book -> _bookDetailState.value = UiState.Success(book) }
                .onFailure { err ->
                    _bookDetailState.value = UiState.Error(err.message ?: "Gagal memuat detail buku")
                }
        }
    }

    fun borrowBook(bookId: Int, durasiHari: Int, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createLoan(bookId, durasiHari)
                .onSuccess { loan ->
                    _isBusy.value = false
                    _actionMessage.value = "Berhasil meminjam \"${loan.judulBuku}\". Tenggat kembali: ${loan.tenggatKembali}."
                    loadBookDetail(bookId)
                    loadBooks()
                    onSuccess()
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionMessage.value = err.message ?: "Gagal mengajukan peminjaman."
                }
        }
    }

    fun downloadEbookPreview(book: Book) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val saved = archiveManager.saveEbookPreviewPdf(book)
                _actionMessage.value = "Preview E-Book disimpan ke Arsip Lokal: ${saved.fileName}"
            } catch (e: Exception) {
                _actionMessage.value = "Gagal menyimpan preview e-book: ${e.message}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveBook(
        editingBookId: Int?,
        request: BookWriteRequest,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (editingBookId == null) {
                repository.createBook(request)
            } else {
                repository.updateBook(editingBookId, request)
            }
            result
                .onSuccess { saved ->
                    _isBusy.value = false
                    _actionMessage.value = if (editingBookId == null) {
                        "Buku \"${saved.judul}\" ditambahkan ke katalog."
                    } else {
                        "Data buku \"${saved.judul}\" berhasil diperbarui."
                    }
                    refreshCatalog()
                    if (editingBookId != null) loadBookDetail(editingBookId)
                    onDone()
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionMessage.value = err.message ?: "Gagal menyimpan data buku."
                }
        }
    }

    fun deleteBook(bookId: Int, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteBook(bookId)
                .onSuccess { msg ->
                    _isBusy.value = false
                    _actionMessage.value = msg.message
                    refreshCatalog()
                    onDone()
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionMessage.value = err.message ?: "Gagal menghapus buku."
                }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    class Factory(
        private val repository: LibraryRepository,
        private val archiveManager: LocalArchiveManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CatalogViewModel(repository, archiveManager) as T
        }
    }
}
