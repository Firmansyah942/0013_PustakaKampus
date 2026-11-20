package com.example.data.remote

import com.example.data.model.AuthResponse
import com.example.data.model.Book
import com.example.data.model.BookWriteRequest
import com.example.data.model.Category
import com.example.data.model.CategoryWriteRequest
import com.example.data.model.Loan
import com.example.data.model.LoanCreateRequest
import com.example.data.model.LoanReturnRequest
import com.example.data.model.LoginRequest
import com.example.data.model.MessageResponse
import com.example.data.model.RefreshTokenRequest
import com.example.data.model.RegisterRequest
import com.example.data.model.User
import com.example.data.model.UserWriteRequest
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface LibraryApiService {

    // Authentication
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse

    @POST("auth/refresh")
    fun refreshTokenSync(@Body request: RefreshTokenRequest): Call<AuthResponse>

    @GET("auth/me")
    suspend fun getMe(): User

    // Books CRUDS
    @GET("books")
    suspend fun getBooks(
        @Query("q") query: String? = null,
        @Query("category_id") categoryId: Int? = null
    ): List<Book>

    @GET("books/{id}")
    suspend fun getBookById(@Path("id") bookId: Int): Book

    @POST("books")
    suspend fun createBook(@Body request: BookWriteRequest): Book

    @PUT("books/{id}")
    suspend fun updateBook(@Path("id") bookId: Int, @Body request: BookWriteRequest): Book

    @DELETE("books/{id}")
    suspend fun deleteBook(@Path("id") bookId: Int): MessageResponse

    // Categories CRUDS
    @GET("categories")
    suspend fun getCategories(@Query("q") query: String? = null): List<Category>

    @POST("categories")
    suspend fun createCategory(@Body request: CategoryWriteRequest): Category

    @PUT("categories/{id}")
    suspend fun updateCategory(
        @Path("id") categoryId: Int,
        @Body request: CategoryWriteRequest
    ): Category

    @DELETE("categories/{id}")
    suspend fun deleteCategory(@Path("id") categoryId: Int): MessageResponse

    // Loans CRUDS
    @GET("loans")
    suspend fun getLoans(
        @Query("q") query: String? = null,
        @Query("status") status: String? = null
    ): List<Loan>

    @POST("loans")
    suspend fun createLoan(@Body request: LoanCreateRequest): Loan

    @PUT("loans/{id}/return")
    suspend fun returnLoan(
        @Path("id") loanId: Int,
        @Body request: LoanReturnRequest = LoanReturnRequest()
    ): Loan

    @DELETE("loans/{id}")
    suspend fun deleteLoan(@Path("id") loanId: Int): MessageResponse

    // Users / Members CRUDS
    @GET("users")
    suspend fun getUsers(@Query("q") query: String? = null): List<User>

    @POST("users")
    suspend fun createUser(@Body request: UserWriteRequest): User

    @PUT("users/{id}")
    suspend fun updateUser(@Path("id") userId: Int, @Body request: UserWriteRequest): User

    @DELETE("users/{id}")
    suspend fun deleteUser(@Path("id") userId: Int): MessageResponse
}
