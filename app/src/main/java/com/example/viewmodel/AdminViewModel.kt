package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.Book
import com.example.data.model.BookWriteRequest
import com.example.data.model.Category
import com.example.data.model.CategoryWriteRequest
import com.example.data.model.Loan
import com.example.data.model.UiState
import com.example.data.model.User
import com.example.data.model.UserWriteRequest
import com.example.data.remote.LibraryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: LibraryRepository
) : ViewModel() {

    private val _booksState = MutableStateFlow<UiState<List<Book>>>(UiState.Loading)
    val booksState: StateFlow<UiState<List<Book>>> = _booksState.asStateFlow()

    private val _categoriesState = MutableStateFlow<UiState<List<Category>>>(UiState.Loading)
    val categoriesState: StateFlow<UiState<List<Category>>> = _categoriesState.asStateFlow()

    private val _loansState = MutableStateFlow<UiState<List<Loan>>>(UiState.Loading)
    val loansState: StateFlow<UiState<List<Loan>>> = _loansState.asStateFlow()

    private val _usersState = MutableStateFlow<UiState<List<User>>>(UiState.Loading)
    val usersState: StateFlow<UiState<List<User>>> = _usersState.asStateFlow()

    private val _bookSearch = MutableStateFlow("")
    val bookSearch: StateFlow<String> = _bookSearch.asStateFlow()

    private val _categorySearch = MutableStateFlow("")
    val categorySearch: StateFlow<String> = _categorySearch.asStateFlow()

    private val _loanSearch = MutableStateFlow("")
    val loanSearch: StateFlow<String> = _loanSearch.asStateFlow()

    private val _userSearch = MutableStateFlow("")
    val userSearch: StateFlow<String> = _userSearch.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var searchJob: Job? = null

    init {
        refreshAll()
    }

    fun refreshAll() {
        loadBooks()
        loadCategories()
        loadLoans()
        loadUsers()
    }

    fun loadBooks() {
        viewModelScope.launch {
            _booksState.value = UiState.Loading
            repository.getBooks(query = _bookSearch.value)
                .onSuccess { _booksState.value = UiState.Success(it) }
                .onFailure { _booksState.value = UiState.Error(it.message ?: "Gagal memuat buku") }
        }
    }

    fun loadCategories() {
        viewModelScope.launch {
            _categoriesState.value = UiState.Loading
            repository.getCategories(query = _categorySearch.value)
                .onSuccess { _categoriesState.value = UiState.Success(it) }
                .onFailure { _categoriesState.value = UiState.Error(it.message ?: "Gagal memuat kategori") }
        }
    }

    fun loadLoans() {
        viewModelScope.launch {
            _loansState.value = UiState.Loading
            repository.getLoans(query = _loanSearch.value)
                .onSuccess { _loansState.value = UiState.Success(it) }
                .onFailure { _loansState.value = UiState.Error(it.message ?: "Gagal memuat peminjaman") }
        }
    }

    fun loadUsers() {
        viewModelScope.launch {
            _usersState.value = UiState.Loading
            repository.getUsers(query = _userSearch.value)
                .onSuccess { _usersState.value = UiState.Success(it) }
                .onFailure { _usersState.value = UiState.Error(it.message ?: "Gagal memuat data anggota") }
        }
    }

    fun onBookSearch(q: String) {
        _bookSearch.value = q
        debounce { loadBooks() }
    }

    fun onCategorySearch(q: String) {
        _categorySearch.value = q
        debounce { loadCategories() }
    }

    fun onLoanSearch(q: String) {
        _loanSearch.value = q
        debounce { loadLoans() }
    }

    fun onUserSearch(q: String) {
        _userSearch.value = q
        debounce { loadUsers() }
    }

    private fun debounce(action: () -> Unit) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(250)
            action()
        }
    }

    // Books CRUDS
    fun saveBook(editingId: Int?, req: BookWriteRequest, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = if (editingId == null) repository.createBook(req) else repository.updateBook(editingId, req)
            res.onSuccess {
                _isBusy.value = false
                _actionMessage.value = if (editingId == null) "Buku baru ditambahkan." else "Data buku diperbarui."
                loadBooks()
                loadCategories()
                onSuccess()
            }.onFailure {
                _isBusy.value = false
                _actionMessage.value = it.message ?: "Gagal menyimpan buku."
            }
        }
    }

    fun deleteBook(id: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteBook(id)
                .onSuccess {
                    _isBusy.value = false
                    _actionMessage.value = it.message
                    loadBooks()
                    loadCategories()
                }
                .onFailure {
                    _isBusy.value = false
                    _actionMessage.value = it.message ?: "Gagal menghapus buku."
                }
        }
    }

    // Categories CRUDS
    fun saveCategory(editingId: Int?, req: CategoryWriteRequest, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = if (editingId == null) {
                repository.createCategory(req)
            } else {
                repository.updateCategory(editingId, req)
            }
            res.onSuccess {
                _isBusy.value = false
                _actionMessage.value = if (editingId == null) "Kategori & rak ditambahkan." else "Kategori diperbarui."
                loadCategories()
                loadBooks()
                onSuccess()
            }.onFailure {
                _isBusy.value = false
                _actionMessage.value = it.message ?: "Gagal menyimpan kategori."
            }
        }
    }

    fun deleteCategory(id: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteCategory(id)
                .onSuccess {
                    _isBusy.value = false
                    _actionMessage.value = it.message
                    loadCategories()
                }
                .onFailure {
                    _isBusy.value = false
                    _actionMessage.value = it.message ?: "Gagal menghapus kategori."
                }
        }
    }

    // Loans Return Validation & Delete
    fun returnLoan(loanId: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.returnLoan(loanId)
                .onSuccess { loan ->
                    _isBusy.value = false
                    val fine = if (loan.denda > 0) " • Denda: Rp ${loan.denda}" else ""
                    _actionMessage.value = "Pengembalian #${loan.idLoan} berhasil divalidasi$fine."
                    loadLoans()
                    loadBooks()
                }
                .onFailure {
                    _isBusy.value = false
                    _actionMessage.value = it.message ?: "Gagal memvalidasi pengembalian."
                }
        }
    }

    fun deleteLoan(loanId: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteLoan(loanId)
                .onSuccess {
                    _isBusy.value = false
                    _actionMessage.value = it.message
                    loadLoans()
                    loadBooks()
                }
                .onFailure {
                    _isBusy.value = false
                    _actionMessage.value = it.message ?: "Gagal menghapus transaksi."
                }
        }
    }

    // Users / Members CRUDS
    fun saveUser(editingId: Int?, req: UserWriteRequest, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = if (editingId == null) repository.createUser(req) else repository.updateUser(editingId, req)
            res.onSuccess {
                _isBusy.value = false
                _actionMessage.value = if (editingId == null) "Anggota baru ditambahkan." else "Data anggota diperbarui."
                loadUsers()
                onSuccess()
            }.onFailure {
                _isBusy.value = false
                _actionMessage.value = it.message ?: "Gagal menyimpan data anggota."
            }
        }
    }

    fun deleteUser(userId: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteUser(userId)
                .onSuccess {
                    _isBusy.value = false
                    _actionMessage.value = it.message
                    loadUsers()
                }
                .onFailure {
                    _isBusy.value = false
                    _actionMessage.value = it.message ?: "Gagal menghapus anggota."
                }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    class Factory(
        private val repository: LibraryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AdminViewModel(repository) as T
        }
    }
}
