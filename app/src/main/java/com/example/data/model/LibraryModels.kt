package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class UserRole {
    ADMIN,
    USER
}

enum class LoanStatus {
    DIPINJAM,
    DIKEMBALIKAN,
    TERLAMBAT
}

enum class ServerMode {
    SANDBOX,
    CUSTOM_API
}

enum class ArchiveFileType {
    PDF_BUKTI,
    EBOOK_PREVIEW,
    SAMPUL_BUKU
}

@JsonClass(generateAdapter = true)
data class User(
    @Json(name = "id_user") val idUser: Int,
    @Json(name = "nim_nidn") val nimNidn: String,
    @Json(name = "nama_lengkap") val namaLengkap: String,
    @Json(name = "email") val email: String,
    @Json(name = "password_hash") val passwordHash: String? = null,
    @Json(name = "role") val role: UserRole = UserRole.USER,
    @Json(name = "foto_profil_url") val fotoProfilUrl: String? = null,
    @Json(name = "is_active") val isActive: Boolean = true,
    @Json(name = "created_at") val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class Category(
    @Json(name = "id_category") val idCategory: Int,
    @Json(name = "nama_kategori") val namaKategori: String,
    @Json(name = "kode_rak") val kodeRak: String,
    @Json(name = "deskripsi") val deskripsi: String,
    @Json(name = "jumlah_koleksi") val jumlahKoleksi: Int = 0
)

@JsonClass(generateAdapter = true)
data class Book(
    @Json(name = "id_book") val idBook: Int,
    @Json(name = "id_category") val idCategory: Int,
    @Json(name = "nama_kategori") val namaKategori: String = "",
    @Json(name = "kode_rak") val kodeRak: String = "",
    @Json(name = "isbn") val isbn: String,
    @Json(name = "judul") val judul: String,
    @Json(name = "penulis") val penulis: String,
    @Json(name = "penerbit") val penerbit: String,
    @Json(name = "tahun_terbit") val tahunTerbit: Int,
    @Json(name = "stok_tersedia") val stokTersedia: Int,
    @Json(name = "cover_url") val coverUrl: String? = null,
    @Json(name = "file_preview_url") val filePreviewUrl: String? = null,
    @Json(name = "sinopsis") val sinopsis: String? = null
)

@JsonClass(generateAdapter = true)
data class Loan(
    @Json(name = "id_loan") val idLoan: Int,
    @Json(name = "id_user") val idUser: Int,
    @Json(name = "id_book") val idBook: Int,
    @Json(name = "nama_peminjam") val namaPeminjam: String = "",
    @Json(name = "nim_peminjam") val nimPeminjam: String = "",
    @Json(name = "judul_buku") val judulBuku: String = "",
    @Json(name = "isbn_buku") val isbnBuku: String = "",
    @Json(name = "kode_rak") val kodeRak: String = "",
    @Json(name = "tanggal_pinjam") val tanggalPinjam: String,
    @Json(name = "tenggat_kembali") val tenggatKembali: String,
    @Json(name = "tanggal_kembali") val tanggalKembali: String? = null,
    @Json(name = "status") val status: LoanStatus = LoanStatus.DIPINJAM,
    @Json(name = "denda") val denda: Long = 0L
)

// Auth DTOs
@JsonClass(generateAdapter = true)
data class LoginRequest(
    @Json(name = "identifier") val identifier: String,
    @Json(name = "password") val password: String
)

@JsonClass(generateAdapter = true)
data class RegisterRequest(
    @Json(name = "nim_nidn") val nimNidn: String,
    @Json(name = "nama_lengkap") val namaLengkap: String,
    @Json(name = "email") val email: String,
    @Json(name = "password") val password: String,
    @Json(name = "role") val role: UserRole = UserRole.USER
)

@JsonClass(generateAdapter = true)
data class RefreshTokenRequest(
    @Json(name = "refresh_token") val refreshToken: String
)

@JsonClass(generateAdapter = true)
data class AuthResponse(
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "refresh_token") val refreshToken: String,
    @Json(name = "expires_in") val expiresIn: Long = 3600L,
    @Json(name = "user") val user: User
)

@JsonClass(generateAdapter = true)
data class MessageResponse(
    @Json(name = "success") val success: Boolean = true,
    @Json(name = "message") val message: String
)

@JsonClass(generateAdapter = true)
data class ErrorResponse(
    @Json(name = "error") val error: String? = null,
    @Json(name = "message") val message: String? = null
)

// Write Request DTOs
@JsonClass(generateAdapter = true)
data class BookWriteRequest(
    @Json(name = "id_category") val idCategory: Int,
    @Json(name = "isbn") val isbn: String,
    @Json(name = "judul") val judul: String,
    @Json(name = "penulis") val penulis: String,
    @Json(name = "penerbit") val penerbit: String,
    @Json(name = "tahun_terbit") val tahunTerbit: Int,
    @Json(name = "stok_tersedia") val stokTersedia: Int,
    @Json(name = "cover_url") val coverUrl: String? = null,
    @Json(name = "file_preview_url") val filePreviewUrl: String? = null,
    @Json(name = "sinopsis") val sinopsis: String? = null
)

@JsonClass(generateAdapter = true)
data class CategoryWriteRequest(
    @Json(name = "nama_kategori") val namaKategori: String,
    @Json(name = "kode_rak") val kodeRak: String,
    @Json(name = "deskripsi") val deskripsi: String
)

@JsonClass(generateAdapter = true)
data class LoanCreateRequest(
    @Json(name = "id_book") val idBook: Int,
    @Json(name = "durasi_hari") val durasiHari: Int = 7
)

@JsonClass(generateAdapter = true)
data class LoanReturnRequest(
    @Json(name = "tanggal_kembali") val tanggalKembali: String? = null,
    @Json(name = "catatan") val catatan: String? = null
)

@JsonClass(generateAdapter = true)
data class UserWriteRequest(
    @Json(name = "nim_nidn") val nimNidn: String,
    @Json(name = "nama_lengkap") val namaLengkap: String,
    @Json(name = "email") val email: String,
    @Json(name = "password") val password: String? = null,
    @Json(name = "role") val role: UserRole = UserRole.USER,
    @Json(name = "is_active") val isActive: Boolean = true
)

// Local File Storage Model
@JsonClass(generateAdapter = true)
data class LocalArchiveItem(
    @Json(name = "id") val id: String,
    @Json(name = "file_name") val fileName: String,
    @Json(name = "file_path") val filePath: String,
    @Json(name = "type") val type: ArchiveFileType,
    @Json(name = "mime_type") val mimeType: String,
    @Json(name = "size_bytes") val sizeBytes: Long,
    @Json(name = "downloaded_at") val downloadedAt: String,
    @Json(name = "notes") val notes: String = "",
    @Json(name = "related_title") val relatedTitle: String = ""
)
