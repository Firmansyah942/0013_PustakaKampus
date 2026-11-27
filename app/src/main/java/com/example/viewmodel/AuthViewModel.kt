package com.example.viewmodel

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.SessionManager
import com.example.data.model.RegisterRequest
import com.example.data.model.ServerMode
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.remote.LibraryRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SplashDestination {
    CHECKING,
    AUTHENTICATED,
    UNAUTHENTICATED
}

data class AuthUiState(
    val splashDestination: SplashDestination = SplashDestination.CHECKING,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val identifierError: String? = null,
    val passwordError: String? = null,
    val nimError: String? = null,
    val nameError: String? = null,
    val emailError: String? = null,
    val confirmPasswordError: String? = null
)

class AuthViewModel(
    private val repository: LibraryRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val currentUser: StateFlow<User?> = sessionManager.currentUser
    val serverMode: StateFlow<ServerMode> = sessionManager.serverMode
    val customBaseUrl: StateFlow<String> = sessionManager.customBaseUrl

    init {
        checkSessionOnLaunch()
    }

    fun checkSessionOnLaunch() {
        viewModelScope.launch {
            _uiState.update { it.copy(splashDestination = SplashDestination.CHECKING) }
            delay(550)
            val result = repository.verifyOrRefreshSession()
            val user = result.getOrNull()
            _uiState.update {
                it.copy(
                    splashDestination = if (user != null) {
                        SplashDestination.AUTHENTICATED
                    } else {
                        SplashDestination.UNAUTHENTICATED
                    }
                )
            }
        }
    }

    fun login(identifier: String, password: String, onSuccess: () -> Unit) {
        val cleanId = identifier.trim()
        var idErr: String? = null
        var passErr: String? = null

        if (cleanId.isEmpty()) {
            idErr = "NIM/NIDN atau email kampus wajib diisi."
        } else if (cleanId.contains("@") && !Patterns.EMAIL_ADDRESS.matcher(cleanId).matches()) {
            idErr = "Format email kampus tidak valid."
        }

        if (password.isBlank()) {
            passErr = "Kata sandi wajib diisi."
        } else if (password.length < 6) {
            passErr = "Kata sandi minimal 6 karakter."
        }

        if (idErr != null || passErr != null) {
            _uiState.update {
                it.copy(
                    identifierError = idErr,
                    passwordError = passErr,
                    errorMessage = null
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    identifierError = null,
                    passwordError = null
                )
            }
            repository.login(cleanId, password)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            splashDestination = SplashDestination.AUTHENTICATED
                        )
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Login gagal."
                        )
                    }
                }
        }
    }

    fun register(
        nimNidn: String,
        namaLengkap: String,
        email: String,
        password: String,
        confirmPassword: String,
        role: UserRole,
        onSuccess: () -> Unit
    ) {
        val cleanNim = nimNidn.trim()
        val cleanName = namaLengkap.trim()
        val cleanEmail = email.trim()

        val nimErr = if (cleanNim.length < 5) "NIM/NIDN minimal 5 karakter." else null
        val nameErr = if (cleanName.length < 3) "Nama lengkap minimal 3 karakter." else null
        val emailErr = if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            "Masukkan format email kampus yang valid."
        } else null
        val passErr = if (password.length < 6) "Kata sandi minimal 6 karakter." else null
        val confirmErr = if (confirmPassword != password) "Konfirmasi kata sandi tidak cocok." else null

        if (nimErr != null || nameErr != null || emailErr != null || passErr != null || confirmErr != null) {
            _uiState.update {
                it.copy(
                    nimError = nimErr,
                    nameError = nameErr,
                    emailError = emailErr,
                    passwordError = passErr,
                    confirmPasswordError = confirmErr,
                    errorMessage = null
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    nimError = null,
                    nameError = null,
                    emailError = null,
                    passwordError = null,
                    confirmPasswordError = null
                )
            }
            repository.register(
                RegisterRequest(
                    nimNidn = cleanNim,
                    namaLengkap = cleanName,
                    email = cleanEmail,
                    password = password,
                    role = role
                )
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        splashDestination = SplashDestination.AUTHENTICATED
                    )
                }
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Registrasi gagal."
                    )
                }
            }
        }
    }

    fun updateServerConfig(mode: ServerMode, customUrl: String) {
        viewModelScope.launch {
            repository.setServerConfig(mode, customUrl)
            _uiState.update {
                it.copy(
                    successMessage = if (mode == ServerMode.SANDBOX) {
                        "Mode Sandbox REST API Lokal aktif."
                    } else {
                        "Terhubung ke URL Backend: $customUrl"
                    },
                    errorMessage = null
                )
            }
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.logout()
            _uiState.update {
                AuthUiState(splashDestination = SplashDestination.UNAUTHENTICATED)
            }
            onDone()
        }
    }

    fun clearErrors() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                successMessage = null,
                identifierError = null,
                passwordError = null,
                nimError = null,
                nameError = null,
                emailError = null,
                confirmPasswordError = null
            )
        }
    }

    class Factory(
        private val repository: LibraryRepository,
        private val sessionManager: SessionManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(repository, sessionManager) as T
        }
    }
}
