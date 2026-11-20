package com.example.data.remote

import com.example.data.local.SessionManager
import com.example.data.model.AuthResponse
import com.example.data.model.Book
import com.example.data.model.BookWriteRequest
import com.example.data.model.Category
import com.example.data.model.CategoryWriteRequest
import com.example.data.model.ErrorResponse
import com.example.data.model.Loan
import com.example.data.model.LoanCreateRequest
import com.example.data.model.LoanReturnRequest
import com.example.data.model.LoginRequest
import com.example.data.model.MessageResponse
import com.example.data.model.RefreshTokenRequest
import com.example.data.model.RegisterRequest
import com.example.data.model.ServerMode
import com.example.data.model.User
import com.example.data.model.UserWriteRequest
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

class LibraryRepository(
    private val apiProvider: ApiClientProvider,
    private val sessionManager: SessionManager
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val errorAdapter = moshi.adapter(ErrorResponse::class.java)

    private fun api(): LibraryApiService = apiProvider.getApiService()

    suspend fun verifyOrRefreshSession(): Result<User?> = safeCall {
        val access = sessionManager.getAccessTokenSync()
        val refresh = sessionManager.getRefreshTokenSync()
        if (access.isNullOrBlank() && refresh.isNullOrBlank()) {
            return@safeCall null
        }
        try {
            val me = api().getMe()
            sessionManager.updateCurrentUser(me)
            me
        } catch (e: HttpException) {
            if (e.code() == 401 && !refresh.isNullOrBlank()) {
                val res = api().refreshTokenSync(RefreshTokenRequest(refresh)).execute()
                val body = res.body()
                if (res.isSuccessful && body != null) {
                    sessionManager.saveSession(body)
                    body.user
                } else {
                    sessionManager.clearSession()
                    null
                }
            } else {
                sessionManager.clearSession()
                null
            }
        }
    }

    suspend fun login(identifier: String, password: String): Result<AuthResponse> = safeCall {
        val res = api().login(LoginRequest(identifier = identifier.trim(), password = password))
        sessionManager.saveSession(res)
        res
    }

    suspend fun register(request: RegisterRequest): Result<AuthResponse> = safeCall {
        val res = api().register(request)
        sessionManager.saveSession(res)
        res
    }

    suspend fun logout() {
        sessionManager.clearSession()
    }

    suspend fun setServerConfig(mode: ServerMode, customUrl: String) {
        sessionManager.setServerConfig(mode, customUrl)
        apiProvider.invalidate()
    }

    // Books
    suspend fun getBooks(query: String? = null, categoryId: Int? = null): Result<List<Book>> =
        safeCall {
            api().getBooks(
                query = query?.takeIf { it.isNotBlank() },
                categoryId = categoryId?.takeIf { it > 0 }
            )
        }

    suspend fun getBookById(bookId: Int): Result<Book> = safeCall {
        api().getBookById(bookId)
    }

    suspend fun createBook(request: BookWriteRequest): Result<Book> = safeCall {
        api().createBook(request)
    }

    suspend fun updateBook(bookId: Int, request: BookWriteRequest): Result<Book> = safeCall {
        api().updateBook(bookId, request)
    }

    suspend fun deleteBook(bookId: Int): Result<MessageResponse> = safeCall {
        api().deleteBook(bookId)
    }

    // Categories
    suspend fun getCategories(query: String? = null): Result<List<Category>> = safeCall {
        api().getCategories(query = query?.takeIf { it.isNotBlank() })
    }

    suspend fun createCategory(request: CategoryWriteRequest): Result<Category> = safeCall {
        api().createCategory(request)
    }

    suspend fun updateCategory(categoryId: Int, request: CategoryWriteRequest): Result<Category> =
        safeCall {
            api().updateCategory(categoryId, request)
        }

    suspend fun deleteCategory(categoryId: Int): Result<MessageResponse> = safeCall {
        api().deleteCategory(categoryId)
    }

    // Loans
    suspend fun getLoans(query: String? = null, status: String? = null): Result<List<Loan>> =
        safeCall {
            api().getLoans(
                query = query?.takeIf { it.isNotBlank() },
                status = status?.takeIf { it.isNotBlank() && it != "SEMUA" }
            )
        }

    suspend fun createLoan(bookId: Int, durasiHari: Int): Result<Loan> = safeCall {
        api().createLoan(LoanCreateRequest(idBook = bookId, durasiHari = durasiHari))
    }

    suspend fun returnLoan(loanId: Int, catatan: String? = null): Result<Loan> = safeCall {
        api().returnLoan(loanId, LoanReturnRequest(catatan = catatan))
    }

    suspend fun deleteLoan(loanId: Int): Result<MessageResponse> = safeCall {
        api().deleteLoan(loanId)
    }

    // Users / Members
    suspend fun getUsers(query: String? = null): Result<List<User>> = safeCall {
        api().getUsers(query = query?.takeIf { it.isNotBlank() })
    }

    suspend fun createUser(request: UserWriteRequest): Result<User> = safeCall {
        api().createUser(request)
    }

    suspend fun updateUser(userId: Int, request: UserWriteRequest): Result<User> = safeCall {
        val updated = api().updateUser(userId, request)
        if (sessionManager.currentUser.value?.idUser == updated.idUser) {
            sessionManager.updateCurrentUser(updated)
        }
        updated
    }

    suspend fun deleteUser(userId: Int): Result<MessageResponse> = safeCall {
        api().deleteUser(userId)
    }

    private suspend fun <T> safeCall(block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(block())
            } catch (e: HttpException) {
                val rawBody = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
                val parsedMsg = rawBody?.let {
                    runCatching { errorAdapter.fromJson(it) }.getOrNull()
                }?.let { it.message ?: it.error }
                val message = parsedMsg ?: when (e.code()) {
                    400 -> "Data permintaan tidak valid (400)."
                    401 -> "Sesi berakhir atau kredensial salah (401)."
                    403 -> "Akses ditolak untuk peran Anda (403)."
                    404 -> "Data tidak ditemukan di server (404)."
                    409 -> "Konflik data pada server (409)."
                    else -> "Terjadi kesalahan server (${e.code()})."
                }
                Result.failure(IllegalStateException(message, e))
            } catch (e: IOException) {
                Result.failure(
                    IllegalStateException(
                        "Gagal terhubung ke server REST API. Periksa koneksi jaringan atau URL backend Anda.",
                        e
                    )
                )
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(e.message ?: "Terjadi kesalahan tak terduga.", e)
                )
            }
        }
}
