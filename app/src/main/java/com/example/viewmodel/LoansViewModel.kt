package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalArchiveManager
import com.example.data.model.Loan
import com.example.data.model.UiState
import com.example.data.model.User
import com.example.data.remote.LibraryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LoansViewModel(
    private val repository: LibraryRepository,
    private val archiveManager: LocalArchiveManager
) : ViewModel() {

    private val _loansState = MutableStateFlow<UiState<List<Loan>>>(UiState.Loading)
    val loansState: StateFlow<UiState<List<Loan>>> = _loansState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusFilter = MutableStateFlow("SEMUA")
    val statusFilter: StateFlow<String> = _statusFilter.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var searchJob: Job? = null

    init {
        loadLoans()
    }

    fun loadLoans() {
        viewModelScope.launch {
            _loansState.value = UiState.Loading
            repository.getLoans(
                query = _searchQuery.value,
                status = _statusFilter.value
            )
                .onSuccess { list -> _loansState.value = UiState.Success(list) }
                .onFailure { err ->
                    _loansState.value = UiState.Error(err.message ?: "Gagal memuat transaksi peminjaman")
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(250)
            loadLoans()
        }
    }

    fun onStatusFilterSelected(status: String) {
        _statusFilter.value = status
        loadLoans()
    }

    fun returnLoan(loanId: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.returnLoan(loanId)
                .onSuccess { returned ->
                    _isBusy.value = false
                    val fineText = if (returned.denda > 0) " (Denda: Rp ${returned.denda})" else ""
                    _actionMessage.value = "Pengembalian buku \"${returned.judulBuku}\" divalidasi$fineText."
                    loadLoans()
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionMessage.value = err.message ?: "Gagal memproses pengembalian."
                }
        }
    }

    fun deleteLoan(loanId: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteLoan(loanId)
                .onSuccess { msg ->
                    _isBusy.value = false
                    _actionMessage.value = msg.message
                    loadLoans()
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionMessage.value = err.message ?: "Gagal membatalkan transaksi."
                }
        }
    }

    fun saveLoanReceiptPdf(loan: Loan, currentUser: User?) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val saved = archiveManager.generateLoanReceiptPdf(loan, currentUser)
                _actionMessage.value = "Bukti PDF tersimpan di Arsip Lokal: ${saved.fileName}"
            } catch (e: Exception) {
                _actionMessage.value = "Gagal membuat PDF bukti pinjam: ${e.message}"
            } finally {
                _isBusy.value = false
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
            return LoansViewModel(repository, archiveManager) as T
        }
    }
}
