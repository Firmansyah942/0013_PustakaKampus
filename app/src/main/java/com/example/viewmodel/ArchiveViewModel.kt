package com.example.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalArchiveManager
import com.example.data.model.LocalArchiveItem
import com.example.data.model.UiState
import com.example.data.model.User
import com.example.data.model.UserWriteRequest
import com.example.data.remote.LibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ArchiveViewModel(
    private val archiveManager: LocalArchiveManager,
    private val repository: LibraryRepository
) : ViewModel() {

    private val _archivesState = MutableStateFlow<UiState<List<LocalArchiveItem>>>(UiState.Loading)
    val archivesState: StateFlow<UiState<List<LocalArchiveItem>>> = _archivesState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _viewerItem = MutableStateFlow<LocalArchiveItem?>(null)
    val viewerItem: StateFlow<LocalArchiveItem?> = _viewerItem.asStateFlow()

    private val _pdfPagesState = MutableStateFlow<UiState<List<Bitmap>>>(UiState.Loading)
    val pdfPagesState: StateFlow<UiState<List<Bitmap>>> = _pdfPagesState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        loadArchives()
    }

    fun loadArchives() {
        viewModelScope.launch {
            _archivesState.value = UiState.Loading
            try {
                val list = archiveManager.getArchives(_searchQuery.value)
                _archivesState.value = UiState.Success(list)
            } catch (e: Exception) {
                _archivesState.value = UiState.Error(e.message ?: "Gagal membaca penyimpanan lokal.")
            }
        }
    }

    fun onSearchQueryChanged(q: String) {
        _searchQuery.value = q
        loadArchives()
    }

    fun openArchive(item: LocalArchiveItem) {
        _viewerItem.value = item
        viewModelScope.launch {
            _pdfPagesState.value = UiState.Loading
            try {
                val pages = archiveManager.renderPdfPages(item)
                _pdfPagesState.value = UiState.Success(pages)
            } catch (e: Exception) {
                _pdfPagesState.value = UiState.Error("Gagal merender PDF: ${e.message}")
            }
        }
    }

    fun closeViewer() {
        _viewerItem.value = null
    }

    fun updateArchive(id: String, newName: String, newNotes: String, onDone: () -> Unit = {}) {
        if (newName.isBlank()) {
            _actionMessage.value = "Nama file tidak boleh kosong."
            return
        }
        viewModelScope.launch {
            try {
                val updated = archiveManager.updateArchive(id, newName, newNotes)
                _actionMessage.value = "Arsip diperbarui menjadi \"${updated.fileName}\"."
                loadArchives()
                onDone()
            } catch (e: Exception) {
                _actionMessage.value = "Gagal memperbarui arsip: ${e.message}"
            }
        }
    }

    fun deleteArchive(id: String) {
        viewModelScope.launch {
            try {
                if (archiveManager.deleteArchive(id)) {
                    _actionMessage.value = "File lokal berhasil dihapus dari perangkat."
                    loadArchives()
                }
            } catch (e: Exception) {
                _actionMessage.value = "Gagal menghapus file: ${e.message}"
            }
        }
    }

    fun updateSelfProfile(user: User, newName: String, newEmail: String, onDone: () -> Unit) {
        if (newName.trim().length < 3 || newEmail.trim().isEmpty()) {
            _actionMessage.value = "Nama lengkap minimal 3 karakter dan email wajib diisi."
            return
        }
        viewModelScope.launch {
            repository.updateUser(
                user.idUser,
                UserWriteRequest(
                    nimNidn = user.nimNidn,
                    namaLengkap = newName.trim(),
                    email = newEmail.trim(),
                    role = user.role,
                    isActive = user.isActive
                )
            ).onSuccess {
                _actionMessage.value = "Profil Anda berhasil diperbarui."
                onDone()
            }.onFailure {
                _actionMessage.value = it.message ?: "Gagal memperbarui profil."
            }
        }
    }

    fun getShareUri(item: LocalArchiveItem): Uri = archiveManager.getShareUri(item)

    fun clearMessage() {
        _actionMessage.value = null
    }

    class Factory(
        private val archiveManager: LocalArchiveManager,
        private val repository: LibraryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ArchiveViewModel(archiveManager, repository) as T
        }
    }
}
