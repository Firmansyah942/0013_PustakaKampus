package com.example.data.remote

import android.content.Context
import android.util.Base64
import com.example.data.model.AuthResponse
import com.example.data.model.Book
import com.example.data.model.BookWriteRequest
import com.example.data.model.Category
import com.example.data.model.CategoryWriteRequest
import com.example.data.model.ErrorResponse
import com.example.data.model.Loan
import com.example.data.model.LoanCreateRequest
import com.example.data.model.LoanReturnRequest
import com.example.data.model.LoanStatus
import com.example.data.model.LoginRequest
import com.example.data.model.MessageResponse
import com.example.data.model.RefreshTokenRequest
import com.example.data.model.RegisterRequest
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.UserWriteRequest
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

@JsonClass(generateAdapter = true)
data class SandboxDatabaseSnapshot(
    val users: MutableList<User>,
    val categories: MutableList<Category>,
    val books: MutableList<Book>,
    val loans: MutableList<Loan>,
    val nextUserId: Int,
    val nextCategoryId: Int,
    val nextBookId: Int,
    val nextLoanId: Int
)

/**
 * Embedded local HTTP/1.1 REST API server simulating a relational MySQL/PostgreSQL backend
 * so Retrofit + OkHttp + Moshi + JWT AuthInterceptor + TokenAuthenticator work end-to-end
 * out of the box when the user has not yet pointed the app to a remote server URL.
 */
class LocalSandboxHttpServer(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val dbFile = File(context.filesDir, "sandbox_backend_state.json")
    private val snapshotAdapter = moshi.adapter(SandboxDatabaseSnapshot::class.java)
    private val executor = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "sandbox-http-worker").apply { isDaemon = true }
    }

    private var serverSocket: ServerSocket? = null
    @Volatile
    private var running = false
    private val lock = Any()

    private lateinit var db: SandboxDatabaseSnapshot
    private val activeRefreshTokens = mutableMapOf<String, Int>() // refreshToken -> userId

    var port: Int = 0
        private set

    fun startIfNeeded(): String {
        synchronized(lock) {
            if (running && serverSocket != null && !serverSocket!!.isClosed) {
                return "http://127.0.0.1:$port/api/v1/"
            }
            db = loadOrSeedDatabase()
            val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
            serverSocket = socket
            port = socket.localPort
            running = true
            executor.execute { acceptLoop(socket) }
            return "http://127.0.0.1:$port/api/v1/"
        }
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (running && !socket.isClosed) {
            try {
                val client = socket.accept()
                executor.execute { handleClient(client) }
            } catch (_: Exception) {
                if (!running) break
            }
        }
    }

    private fun handleClient(client: Socket) {
        client.use { socket ->
            socket.soTimeout = 10_000
            val input = BufferedInputStream(socket.getInputStream())
            val headerBytes = ByteArrayOutputStream()
            var prev = -1
            var crlfCount = 0
            while (true) {
                val b = input.read()
                if (b == -1) return
                headerBytes.write(b)
                if (b == '\n'.code && prev == '\r'.code) {
                    crlfCount++
                    if (crlfCount == 2) break
                } else if (b != '\r'.code) {
                    crlfCount = 0
                }
                prev = b
            }

            val headerText = headerBytes.toString(Charsets.UTF_8.name())
            val lines = headerText.split("\r\n")
            if (lines.isEmpty()) return

            val requestParts = lines[0].split(" ")
            if (requestParts.size < 2) return
            val method = requestParts[0].uppercase(Locale.US)
            val rawTarget = requestParts[1]

            val headers = mutableMapOf<String, String>()
            for (i in 1 until lines.size) {
                val line = lines[i]
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase(Locale.US)] =
                        line.substring(colon + 1).trim()
                }
            }

            val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
            val bodyBytes = if (contentLength > 0) {
                val buf = ByteArray(contentLength)
                var readTotal = 0
                while (readTotal < contentLength) {
                    val n = input.read(buf, readTotal, contentLength - readTotal)
                    if (n == -1) break
                    readTotal += n
                }
                String(buf, 0, readTotal, Charsets.UTF_8)
            } else {
                ""
            }

            val (statusCode, statusText, responseJson) = synchronized(lock) {
                routeRequest(method, rawTarget, headers, bodyBytes)
            }

            val payload = responseJson.toByteArray(Charsets.UTF_8)
            val httpResponse = buildString {
                append("HTTP/1.1 $statusCode $statusText\r\n")
                append("Content-Type: application/json; charset=utf-8\r\n")
                append("Content-Length: ${payload.size}\r\n")
                append("Connection: close\r\n\r\n")
            }.toByteArray(Charsets.UTF_8)

            val out = socket.getOutputStream()
            out.write(httpResponse)
            out.write(payload)
            out.flush()
        }
    }

    private fun routeRequest(
        method: String,
        rawTarget: String,
        headers: Map<String, String>,
        body: String
    ): Triple<Int, String, String> {
        val qIdx = rawTarget.indexOf('?')
        val path = (if (qIdx >= 0) rawTarget.substring(0, qIdx) else rawTarget)
            .removePrefix("/api/v1")
        val queryMap = if (qIdx >= 0) parseQuery(rawTarget.substring(qIdx + 1)) else emptyMap()

        // Auth public endpoints
        if (method == "POST" && path == "/auth/login") {
            val req = moshi.adapter(LoginRequest::class.java).fromJson(body)
                ?: return error(400, "Format permintaan login tidak valid.")
            val user = db.users.find {
                (it.email.equals(req.identifier.trim(), ignoreCase = true) ||
                    it.nimNidn.equals(req.identifier.trim(), ignoreCase = true)) &&
                    it.passwordHash == req.password
            } ?: return error(401, "Email/NIM atau kata sandi salah.")

            if (!user.isActive) {
                return error(403, "Akun Anda dinonaktifkan oleh admin perpustakaan.")
            }
            return ok(200, issueAuthResponse(user))
        }

        if (method == "POST" && path == "/auth/register") {
            val req = moshi.adapter(RegisterRequest::class.java).fromJson(body)
                ?: return error(400, "Data registrasi tidak valid.")
            if (req.nimNidn.isBlank() || req.namaLengkap.isBlank() || req.email.isBlank() || req.password.length < 6) {
                return error(400, "Lengkapi seluruh field wajib (password minimal 6 karakter).")
            }
            if (db.users.any { it.email.equals(req.email.trim(), true) || it.nimNidn.equals(req.nimNidn.trim(), true) }) {
                return error(409, "NIM/NIDN atau email kampus sudah terdaftar.")
            }
            val newUser = User(
                idUser = db.nextUserId,
                nimNidn = req.nimNidn.trim(),
                namaLengkap = req.namaLengkap.trim(),
                email = req.email.trim(),
                passwordHash = req.password,
                role = req.role,
                fotoProfilUrl = null,
                isActive = true,
                createdAt = todayDate()
            )
            db = db.copy(nextUserId = db.nextUserId + 1)
            db.users.add(newUser)
            persistDatabase()
            return ok(201, issueAuthResponse(newUser))
        }

        if (method == "POST" && path == "/auth/refresh") {
            val req = moshi.adapter(RefreshTokenRequest::class.java).fromJson(body)
                ?: return error(400, "Refresh token wajib disertakan.")
            val userId = activeRefreshTokens[req.refreshToken]
                ?: parseUserIdFromToken(req.refreshToken)
                ?: return error(401, "Refresh token tidak valid atau kedaluwarsa.")
            val user = db.users.find { it.idUser == userId && it.isActive }
                ?: return error(401, "Pengguna tidak ditemukan.")
            activeRefreshTokens.remove(req.refreshToken)
            return ok(200, issueAuthResponse(user))
        }

        // All routes below require valid Bearer Access Token
        val authUser = authenticateHeader(headers["authorization"])
            ?: return error(401, "Sesi JWT tidak valid atau telah kedaluwarsa.")

        if (method == "GET" && path == "/auth/me") {
            return ok(200, sanitizeUser(authUser))
        }

        // BOOKS CRUDS
        if (method == "GET" && path == "/books") {
            val q = queryMap["q"]?.trim()?.lowercase(Locale.getDefault()).orEmpty()
            val catId = queryMap["category_id"]?.toIntOrNull()
            val result = db.books
                .map { enrichBook(it) }
                .filter { book ->
                    val matchCat = catId == null || catId == 0 || book.idCategory == catId
                    val matchQ = q.isEmpty() ||
                        book.judul.lowercase(Locale.getDefault()).contains(q) ||
                        book.penulis.lowercase(Locale.getDefault()).contains(q) ||
                        book.isbn.lowercase(Locale.getDefault()).contains(q)
                    matchCat && matchQ
                }
            return okList(result, Book::class.java)
        }

        if (method == "GET" && path.startsWith("/books/")) {
            val id = path.removePrefix("/books/").toIntOrNull() ?: return error(400, "ID buku tidak valid")
            val book = db.books.find { it.idBook == id } ?: return error(404, "Buku tidak ditemukan")
            return ok(200, enrichBook(book))
        }

        if (method == "POST" && path == "/books") {
            if (authUser.role != UserRole.ADMIN) return error(403, "Hanya Admin yang dapat menambah buku.")
            val req = moshi.adapter(BookWriteRequest::class.java).fromJson(body)
                ?: return error(400, "Payload buku tidak valid.")
            if (req.judul.isBlank() || req.penulis.isBlank() || req.isbn.isBlank() || req.stokTersedia < 0) {
                return error(400, "Judul, penulis, ISBN wajib diisi dan stok tidak boleh negatif.")
            }
            val newBook = Book(
                idBook = db.nextBookId,
                idCategory = req.idCategory,
                isbn = req.isbn.trim(),
                judul = req.judul.trim(),
                penulis = req.penulis.trim(),
                penerbit = req.penerbit.trim(),
                tahunTerbit = req.tahunTerbit,
                stokTersedia = req.stokTersedia,
                coverUrl = req.coverUrl,
                filePreviewUrl = req.filePreviewUrl,
                sinopsis = req.sinopsis
            )
            db = db.copy(nextBookId = db.nextBookId + 1)
            db.books.add(0, newBook)
            persistDatabase()
            return ok(201, enrichBook(newBook))
        }

        if (method == "PUT" && path.startsWith("/books/")) {
            if (authUser.role != UserRole.ADMIN) return error(403, "Hanya Admin yang dapat mengubah buku.")
            val id = path.removePrefix("/books/").toIntOrNull() ?: return error(400, "ID buku tidak valid")
            val req = moshi.adapter(BookWriteRequest::class.java).fromJson(body)
                ?: return error(400, "Payload pembaruan buku tidak valid.")
            if (req.stokTersedia < 0) return error(400, "Stok tersedia tidak boleh negatif.")
            val idx = db.books.indexOfFirst { it.idBook == id }
            if (idx == -1) return error(404, "Buku tidak ditemukan.")
            val updated = db.books[idx].copy(
                idCategory = req.idCategory,
                isbn = req.isbn.trim(),
                judul = req.judul.trim(),
                penulis = req.penulis.trim(),
                penerbit = req.penerbit.trim(),
                tahunTerbit = req.tahunTerbit,
                stokTersedia = req.stokTersedia,
                coverUrl = req.coverUrl,
                filePreviewUrl = req.filePreviewUrl,
                sinopsis = req.sinopsis
            )
            db.books[idx] = updated
            persistDatabase()
            return ok(200, enrichBook(updated))
        }

        if (method == "DELETE" && path.startsWith("/books/")) {
            if (authUser.role != UserRole.ADMIN) return error(403, "Hanya Admin yang dapat menghapus buku.")
            val id = path.removePrefix("/books/").toIntOrNull() ?: return error(400, "ID buku tidak valid")
            val hasActiveLoan = db.loans.any { it.idBook == id && it.status != LoanStatus.DIKEMBALIKAN }
            if (hasActiveLoan) {
                return error(409, "Buku sedang dipinjam dan tidak dapat dihapus sebelum dikembalikan.")
            }
            val removed = db.books.removeAll { it.idBook == id }
            if (!removed) return error(404, "Buku tidak ditemukan.")
            persistDatabase()
            return ok(200, MessageResponse(true, "Buku berhasil dihapus dari katalog."))
        }

        // CATEGORIES CRUDS
        if (method == "GET" && path == "/categories") {
            val q = queryMap["q"]?.trim()?.lowercase(Locale.getDefault()).orEmpty()
            val enriched = db.categories.map { cat ->
                cat.copy(jumlahKoleksi = db.books.count { it.idCategory == cat.idCategory })
            }.filter { cat ->
                q.isEmpty() ||
                    cat.namaKategori.lowercase(Locale.getDefault()).contains(q) ||
                    cat.kodeRak.lowercase(Locale.getDefault()).contains(q)
            }
            return okList(enriched, Category::class.java)
        }

        if (method == "POST" && path == "/categories") {
            if (authUser.role != UserRole.ADMIN) return error(403, "Hanya Admin yang dapat menambah kategori.")
            val req = moshi.adapter(CategoryWriteRequest::class.java).fromJson(body)
                ?: return error(400, "Payload kategori tidak valid.")
            if (req.namaKategori.isBlank() || req.kodeRak.isBlank()) {
                return error(400, "Nama kategori dan kode rak wajib diisi.")
            }
            val cat = Category(
                idCategory = db.nextCategoryId,
                namaKategori = req.namaKategori.trim(),
                kodeRak = req.kodeRak.trim().uppercase(Locale.US),
                deskripsi = req.deskripsi.trim(),
                jumlahKoleksi = 0
            )
            db = db.copy(nextCategoryId = db.nextCategoryId + 1)
            db.categories.add(cat)
            persistDatabase()
            return ok(201, cat)
        }

        if (method == "PUT" && path.startsWith("/categories/")) {
            if (authUser.role != UserRole.ADMIN) return error(403, "Hanya Admin yang dapat mengubah kategori.")
            val id = path.removePrefix("/categories/").toIntOrNull() ?: return error(400, "ID kategori tidak valid")
            val req = moshi.adapter(CategoryWriteRequest::class.java).fromJson(body)
                ?: return error(400, "Payload kategori tidak valid.")
            val idx = db.categories.indexOfFirst { it.idCategory == id }
            if (idx == -1) return error(404, "Kategori tidak ditemukan.")
            val updated = db.categories[idx].copy(
                namaKategori = req.namaKategori.trim(),
                kodeRak = req.kodeRak.trim().uppercase(Locale.US),
                deskripsi = req.deskripsi.trim(),
                jumlahKoleksi = db.books.count { it.idCategory == id }
            )
            db.categories[idx] = updated
            persistDatabase()
            return ok(200, updated)
        }

        if (method == "DELETE" && path.startsWith("/categories/")) {
            if (authUser.role != UserRole.ADMIN) return error(403, "Hanya Admin yang dapat menghapus kategori.")
            val id = path.removePrefix("/categories/").toIntOrNull() ?: return error(400, "ID kategori tidak valid")
            if (db.books.any { it.idCategory == id }) {
                return error(409, "Kategori masih memiliki koleksi buku. Pindahkan atau hapus buku terlebih dahulu.")
            }
            val removed = db.categories.removeAll { it.idCategory == id }
            if (!removed) return error(404, "Kategori tidak ditemukan.")
            persistDatabase()
            return ok(200, MessageResponse(true, "Kategori berhasil dihapus."))
        }

        // LOANS CRUDS
        if (method == "GET" && path == "/loans") {
            val q = queryMap["q"]?.trim()?.lowercase(Locale.getDefault()).orEmpty()
            val statusFilter = queryMap["status"]?.trim()?.uppercase(Locale.US).orEmpty()

            val baseLoans = if (authUser.role == UserRole.ADMIN) {
                db.loans
            } else {
                db.loans.filter { it.idUser == authUser.idUser }
            }

            val result = baseLoans
                .map { enrichAndRefreshLoan(it) }
                .filter { loan ->
                    val matchStatus = statusFilter.isEmpty() || statusFilter == "SEMUA" ||
                        loan.status.name == statusFilter
                    val matchQ = q.isEmpty() ||
                        loan.namaPeminjam.lowercase(Locale.getDefault()).contains(q) ||
                        loan.judulBuku.lowercase(Locale.getDefault()).contains(q) ||
                        loan.status.name.lowercase(Locale.getDefault()).contains(q)
                    matchStatus && matchQ
                }
                .sortedByDescending { it.idLoan }
            return okList(result, Loan::class.java)
        }

        if (method == "POST" && path == "/loans") {
            val req = moshi.adapter(LoanCreateRequest::class.java).fromJson(body)
                ?: return error(400, "Permintaan peminjaman tidak valid.")
            val bookIdx = db.books.indexOfFirst { it.idBook == req.idBook }
            if (bookIdx == -1) return error(404, "Buku tidak ditemukan.")
            val book = db.books[bookIdx]
            if (book.stokTersedia <= 0) {
                return error(409, "Stok buku sedang kosong.")
            }
            val alreadyBorrowing = db.loans.any {
                it.idUser == authUser.idUser && it.idBook == req.idBook && it.status != LoanStatus.DIKEMBALIKAN
            }
            if (alreadyBorrowing) {
                return error(409, "Anda sedang meminjam buku yang sama.")
            }

            // Decrement stock automatically
            db.books[bookIdx] = book.copy(stokTersedia = book.stokTersedia - 1)
            val durasi = req.durasiHari.coerceIn(1, 30)
            val newLoan = Loan(
                idLoan = db.nextLoanId,
                idUser = authUser.idUser,
                idBook = book.idBook,
                tanggalPinjam = todayDate(),
                tenggatKembali = addDaysToToday(durasi),
                tanggalKembali = null,
                status = LoanStatus.DIPINJAM,
                denda = 0L
            )
            db = db.copy(nextLoanId = db.nextLoanId + 1)
            db.loans.add(0, newLoan)
            persistDatabase()
            return ok(201, enrichAndRefreshLoan(newLoan))
        }

        if (method == "PUT" && path.matches(Regex("^/loans/\\d+/return$"))) {
            if (authUser.role != UserRole.ADMIN) {
                return error(403, "Hanya Admin/Pustakawan yang dapat memvalidasi pengembalian.")
            }
            val id = path.removePrefix("/loans/").removeSuffix("/return").toIntOrNull()
                ?: return error(400, "ID peminjaman tidak valid.")
            val idx = db.loans.indexOfFirst { it.idLoan == id }
            if (idx == -1) return error(404, "Transaksi peminjaman tidak ditemukan.")
            val current = db.loans[idx]
            if (current.status == LoanStatus.DIKEMBALIKAN) {
                return error(409, "Buku sudah dikembalikan sebelumnya.")
            }

            val req = runCatching {
                moshi.adapter(LoanReturnRequest::class.java).fromJson(body)
            }.getOrNull()
            val returnDate = req?.tanggalKembali?.takeIf { it.isNotBlank() } ?: todayDate()
            val lateDays = daysBetween(current.tenggatKembali, returnDate).coerceAtLeast(0L)
            val calculatedFine = lateDays * 2000L

            val updatedLoan = current.copy(
                tanggalKembali = returnDate,
                status = LoanStatus.DIKEMBALIKAN,
                denda = calculatedFine
            )
            db.loans[idx] = updatedLoan

            // Increment stock back
            val bookIdx = db.books.indexOfFirst { it.idBook == current.idBook }
            if (bookIdx != -1) {
                db.books[bookIdx] = db.books[bookIdx].copy(
                    stokTersedia = db.books[bookIdx].stokTersedia + 1
                )
            }
            persistDatabase()
            return ok(200, enrichAndRefreshLoan(updatedLoan))
        }

        if (method == "DELETE" && path.startsWith("/loans/")) {
            val id = path.removePrefix("/loans/").toIntOrNull() ?: return error(400, "ID peminjaman tidak valid.")
            val loan = db.loans.find { it.idLoan == id } ?: return error(404, "Transaksi tidak ditemukan.")
            if (authUser.role != UserRole.ADMIN && loan.idUser != authUser.idUser) {
                return error(403, "Anda tidak memiliki izin membatalkan transaksi ini.")
            }
            // Restore stock if cancelled while still active
            if (loan.status != LoanStatus.DIKEMBALIKAN) {
                val bookIdx = db.books.indexOfFirst { it.idBook == loan.idBook }
                if (bookIdx != -1) {
                    db.books[bookIdx] = db.books[bookIdx].copy(
                        stokTersedia = db.books[bookIdx].stokTersedia + 1
                    )
                }
            }
            db.loans.removeAll { it.idLoan == id }
            persistDatabase()
            return ok(200, MessageResponse(true, "Transaksi peminjaman berhasil dibatalkan/dihapus."))
        }

        // USERS / MEMBERS CRUDS
        if (method == "GET" && path == "/users") {
            if (authUser.role != UserRole.ADMIN) return error(403, "Hanya Admin yang dapat mengakses daftar anggota.")
            val q = queryMap["q"]?.trim()?.lowercase(Locale.getDefault()).orEmpty()
            val result = db.users
                .map { sanitizeUser(it) }
                .filter { user ->
                    q.isEmpty() ||
                        user.nimNidn.lowercase(Locale.getDefault()).contains(q) ||
                        user.namaLengkap.lowercase(Locale.getDefault()).contains(q) ||
                        user.email.lowercase(Locale.getDefault()).contains(q)
                }
            return okList(result, User::class.java)
        }

        if (method == "POST" && path == "/users") {
            if (authUser.role != UserRole.ADMIN) return error(403, "Hanya Admin yang dapat menambah anggota.")
            val req = moshi.adapter(UserWriteRequest::class.java).fromJson(body)
                ?: return error(400, "Payload anggota tidak valid.")
            if (req.nimNidn.isBlank() || req.namaLengkap.isBlank() || req.email.isBlank()) {
                return error(400, "NIM/NIDN, nama lengkap, dan email wajib diisi.")
            }
            if (db.users.any { it.email.equals(req.email.trim(), true) || it.nimNidn.equals(req.nimNidn.trim(), true) }) {
                return error(409, "NIM/NIDN atau email sudah digunakan.")
            }
            val newUser = User(
                idUser = db.nextUserId,
                nimNidn = req.nimNidn.trim(),
                namaLengkap = req.namaLengkap.trim(),
                email = req.email.trim(),
                passwordHash = req.password?.takeIf { it.isNotBlank() } ?: "kampus123",
                role = req.role,
                isActive = req.isActive,
                createdAt = todayDate()
            )
            db = db.copy(nextUserId = db.nextUserId + 1)
            db.users.add(newUser)
            persistDatabase()
            return ok(201, sanitizeUser(newUser))
        }

        if (method == "PUT" && path.startsWith("/users/")) {
            val id = path.removePrefix("/users/").toIntOrNull() ?: return error(400, "ID anggota tidak valid")
            if (authUser.role != UserRole.ADMIN && authUser.idUser != id) {
                return error(403, "Tidak memiliki izin memperbarui profil pengguna lain.")
            }
            val req = moshi.adapter(UserWriteRequest::class.java).fromJson(body)
                ?: return error(400, "Payload pembaruan anggota tidak valid.")
            val idx = db.users.indexOfFirst { it.idUser == id }
            if (idx == -1) return error(404, "Anggota tidak ditemukan.")
            val existing = db.users[idx]
            val updated = existing.copy(
                nimNidn = req.nimNidn.trim(),
                namaLengkap = req.namaLengkap.trim(),
                email = req.email.trim(),
                passwordHash = req.password?.takeIf { it.isNotBlank() } ?: existing.passwordHash,
                role = if (authUser.role == UserRole.ADMIN) req.role else existing.role,
                isActive = if (authUser.role == UserRole.ADMIN) req.isActive else existing.isActive
            )
            db.users[idx] = updated
            persistDatabase()
            return ok(200, sanitizeUser(updated))
        }

        if (method == "DELETE" && path.startsWith("/users/")) {
            if (authUser.role != UserRole.ADMIN) return error(403, "Hanya Admin yang dapat menghapus anggota.")
            val id = path.removePrefix("/users/").toIntOrNull() ?: return error(400, "ID anggota tidak valid")
            if (id == authUser.idUser) {
                return error(409, "Anda tidak dapat menghapus akun Admin yang sedang aktif.")
            }
            if (db.loans.any { it.idUser == id && it.status != LoanStatus.DIKEMBALIKAN }) {
                return error(409, "Anggota masih memiliki tanggungan peminjaman aktif.")
            }
            val removed = db.users.removeAll { it.idUser == id }
            if (!removed) return error(404, "Anggota tidak ditemukan.")
            persistDatabase()
            return ok(200, MessageResponse(true, "Akun anggota berhasil dihapus."))
        }

        return error(404, "Endpoint $method $path tidak ditemukan.")
    }

    private fun enrichBook(book: Book): Book {
        val cat = db.categories.find { it.idCategory == book.idCategory }
        return book.copy(
            namaKategori = cat?.namaKategori ?: "Umum",
            kodeRak = cat?.kodeRak ?: "-"
        )
    }

    private fun enrichAndRefreshLoan(loan: Loan): Loan {
        val user = db.users.find { it.idUser == loan.idUser }
        val book = db.books.find { it.idBook == loan.idBook }
        val cat = book?.let { b -> db.categories.find { it.idCategory == b.idCategory } }
        val today = todayDate()
        val computedStatus = if (loan.status == LoanStatus.DIKEMBALIKAN) {
            LoanStatus.DIKEMBALIKAN
        } else if (daysBetween(loan.tenggatKembali, today) > 0) {
            LoanStatus.TERLAMBAT
        } else {
            LoanStatus.DIPINJAM
        }
        val liveFine = if (computedStatus == LoanStatus.TERLAMBAT) {
            daysBetween(loan.tenggatKembali, today) * 2000L
        } else {
            loan.denda
        }
        return loan.copy(
            namaPeminjam = user?.namaLengkap ?: "Pengguna #${loan.idUser}",
            nimPeminjam = user?.nimNidn ?: "-",
            judulBuku = book?.judul ?: "Buku #${loan.idBook}",
            isbnBuku = book?.isbn ?: "-",
            kodeRak = cat?.kodeRak ?: "-",
            status = computedStatus,
            denda = liveFine
        )
    }

    private fun issueAuthResponse(user: User): AuthResponse {
        val accessPayload = Base64.encodeToString(
            "${user.idUser}:${user.role.name}:${System.currentTimeMillis() + 3600_000}".toByteArray(),
            Base64.NO_WRAP or Base64.URL_SAFE
        )
        val accessToken = "eyJhbGciOiJIUzI1NiJ9.$accessPayload.sig_${UUID.randomUUID().toString().take(8)}"
        val refreshToken = "rt_${user.idUser}_${UUID.randomUUID()}"
        activeRefreshTokens[refreshToken] = user.idUser
        return AuthResponse(
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresIn = 3600L,
            user = sanitizeUser(user)
        )
    }

    private fun authenticateHeader(authHeader: String?): User? {
        val token = authHeader?.removePrefix("Bearer ")?.trim() ?: return null
        val userId = parseUserIdFromToken(token) ?: return null
        return db.users.find { it.idUser == userId && it.isActive }
    }

    private fun parseUserIdFromToken(token: String): Int? {
        if (token.startsWith("rt_")) {
            return token.split("_").getOrNull(1)?.toIntOrNull()
        }
        val parts = token.split(".")
        if (parts.size < 2) return null
        return runCatching {
            val decoded = String(Base64.decode(parts[1], Base64.URL_SAFE), Charsets.UTF_8)
            decoded.split(":").firstOrNull()?.toIntOrNull()
        }.getOrNull()
    }

    private fun sanitizeUser(user: User): User = user.copy(passwordHash = null)

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        return query.split("&").mapNotNull { pair ->
            val eq = pair.indexOf('=')
            if (eq > 0) {
                val k = URLDecoder.decode(pair.substring(0, eq), "UTF-8")
                val v = URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
                k to v
            } else null
        }.toMap()
    }

    private inline fun <reified T> ok(code: Int, data: T): Triple<Int, String, String> {
        val json = moshi.adapter(T::class.java).toJson(data)
        return Triple(code, if (code == 201) "Created" else "OK", json)
    }

    private fun <T> okList(list: List<T>, clazz: Class<T>): Triple<Int, String, String> {
        val type = com.squareup.moshi.Types.newParameterizedType(List::class.java, clazz)
        val json = moshi.adapter<List<T>>(type).toJson(list)
        return Triple(200, "OK", json)
    }

    private fun error(code: Int, message: String): Triple<Int, String, String> {
        val json = moshi.adapter(ErrorResponse::class.java).toJson(
            ErrorResponse(error = message, message = message)
        )
        val status = when (code) {
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            409 -> "Conflict"
            else -> "Error"
        }
        return Triple(code, status, json)
    }

    private fun persistDatabase() {
        runCatching {
            dbFile.writeText(snapshotAdapter.toJson(db))
        }
    }

    private fun loadOrSeedDatabase(): SandboxDatabaseSnapshot {
        if (dbFile.exists()) {
            val loaded = runCatching {
                snapshotAdapter.fromJson(dbFile.readText())
            }.getOrNull()
            if (loaded != null && loaded.users.isNotEmpty()) {
                return loaded
            }
        }
        val seeded = createInitialSeed()
        runCatching { dbFile.writeText(snapshotAdapter.toJson(seeded)) }
        return seeded
    }

    private fun createInitialSeed(): SandboxDatabaseSnapshot {
        val users = mutableListOf(
            User(
                idUser = 1,
                nimNidn = "1988041201",
                namaLengkap = "Dr. Ratna Sari, M.Kom.",
                email = "admin@kampus.ac.id",
                passwordHash = "admin123",
                role = UserRole.ADMIN,
                isActive = true,
                createdAt = "2026-01-10"
            ),
            User(
                idUser = 2,
                nimNidn = "2201501042",
                namaLengkap = "Bagas Pratama",
                email = "mahasiswa@kampus.ac.id",
                passwordHash = "mhs123",
                role = UserRole.USER,
                isActive = true,
                createdAt = "2026-02-14"
            ),
            User(
                idUser = 3,
                nimNidn = "2201501089",
                namaLengkap = "Nadia Putri Lestari",
                email = "nadia.putri@kampus.ac.id",
                passwordHash = "mhs123",
                role = UserRole.USER,
                isActive = true,
                createdAt = "2026-03-02"
            )
        )

        val categories = mutableListOf(
            Category(1, "Ilmu Komputer & AI", "RAK-A01", "Pemrograman, basis data, rekayasa perangkat lunak, dan kecerdasan buatan."),
            Category(2, "Ekonomi & Manajemen", "RAK-B02", "Akuntansi, manajemen strategis, dan ekonomi digital."),
            Category(3, "Sains & Matematika", "RAK-C01", "Kalkulus lanjut, statistika terapan, dan metode numerik."),
            Category(4, "Metodologi Riset", "RAK-D03", "Panduan penulisan ilmiah, tugas akhir, dan sitasi akademik.")
        )

        val books = mutableListOf(
            Book(
                idBook = 1,
                idCategory = 1,
                isbn = "978-602-6232-11-4",
                judul = "Arsitektur Perangkat Lunak Modern & Clean Code",
                penulis = "Prof. Hendra Wijaya",
                penerbit = "Penerbit Informatika Nusantara",
                tahunTerbit = 2024,
                stokTersedia = 6,
                sinopsis = "Membahas prinsip SOLID, pola MVVM, Clean Architecture, serta desain REST API yang skalabel untuk aplikasi mobile dan web."
            ),
            Book(
                idBook = 2,
                idCategory = 1,
                isbn = "978-623-01-1942-8",
                judul = "Basis Data Relasional: MySQL & PostgreSQL Lanjut",
                penulis = "Dr. Andi Kurniawan",
                penerbit = "Andi Publisher Yogyakarta",
                tahunTerbit = 2023,
                stokTersedia = 4,
                sinopsis = "Panduan normalisasi skema, optimasi indeks B-Tree, transaksi ACID, serta integrasi backend REST API."
            ),
            Book(
                idBook = 3,
                idCategory = 2,
                isbn = "978-602-453-812-1",
                judul = "Manajemen Inovasi & Transformasi Digital Kampus",
                penulis = "Dr. Sinta Maharani, M.B.A.",
                penerbit = "Salemba Empat",
                tahunTerbit = 2024,
                stokTersedia = 5,
                sinopsis = "Analisis strategis adopsi sistem informasi modern pada institusi pendidikan tinggi dan bisnis."
            ),
            Book(
                idBook = 4,
                idCategory = 3,
                isbn = "978-979-29-6541-3",
                judul = "Statistika Terapan untuk Riset Sains & Teknik",
                penulis = "Dr. Budi Santoso, M.Si.",
                penerbit = "Erlangga Akademik",
                tahunTerbit = 2022,
                stokTersedia = 3,
                sinopsis = "Pengujian hipotesis, analisis regresi multivariat, dan pemodelan probabilistik untuk penelitian sarjana."
            ),
            Book(
                idBook = 5,
                idCategory = 4,
                isbn = "978-602-217-990-2",
                judul = "Metodologi Penelitian Kualitatif & Kuantitatif",
                penulis = "Prof. Diah Ayuningtyas",
                penerbit = "Rajawali Pers",
                tahunTerbit = 2025,
                stokTersedia = 8,
                sinopsis = "Langkah sistematis menyusun proposal skripsi, tinjauan pustaka, dan validasi instrumen penelitian."
            ),
            Book(
                idBook = 6,
                idCategory = 1,
                isbn = "978-623-7121-44-0",
                judul = "Pengantar Machine Learning dengan Kotlin & Python",
                penulis = "Rizky Ramadhan, M.T.",
                penerbit = "Deepublish",
                tahunTerbit = 2025,
                stokTersedia = 2,
                sinopsis = "Konsep regresi, klasifikasi, neural network dasar, dan penerapan model cerdas pada perangkat mobile."
            )
        )

        val loans = mutableListOf(
            Loan(
                idLoan = 1,
                idUser = 2,
                idBook = 1,
                tanggalPinjam = addDaysToToday(-3),
                tenggatKembali = addDaysToToday(4),
                tanggalKembali = null,
                status = LoanStatus.DIPINJAM,
                denda = 0L
            ),
            Loan(
                idLoan = 2,
                idUser = 2,
                idBook = 4,
                tanggalPinjam = addDaysToToday(-12),
                tenggatKembali = addDaysToToday(-2),
                tanggalKembali = null,
                status = LoanStatus.TERLAMBAT,
                denda = 4000L
            ),
            Loan(
                idLoan = 3,
                idUser = 3,
                idBook = 3,
                tanggalPinjam = addDaysToToday(-14),
                tenggatKembali = addDaysToToday(-7),
                tanggalKembali = addDaysToToday(-8),
                status = LoanStatus.DIKEMBALIKAN,
                denda = 0L
            )
        )

        return SandboxDatabaseSnapshot(
            users = users,
            categories = categories,
            books = books,
            loans = loans,
            nextUserId = 4,
            nextCategoryId = 5,
            nextBookId = 7,
            nextLoanId = 4
        )
    }

    private fun todayDate(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    private fun addDaysToToday(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, days)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(cal.time)
    }

    private fun daysBetween(startStr: String, endStr: String): Long {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val start = runCatching { sdf.parse(startStr) }.getOrNull() ?: return 0L
        val end = runCatching { sdf.parse(endStr) }.getOrNull() ?: return 0L
        val diffMs = end.time - start.time
        return diffMs / (1000L * 60L * 60L * 24L)
    }
}
