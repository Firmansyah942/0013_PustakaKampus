# Perpustakaan Kampus

Aplikasi mobile Android berbasis **Kotlin + Jetpack Compose** untuk mendigitalisasi layanan perpustakaan universitas (katalog buku, kategori rak, sirkulasi peminjaman/pengembalian, manajemen anggota, dan arsip dokumen PDF lokal).

## Progres Mingguan (Minggu 1 - Minggu 7)

### Minggu 1 (6 Nov 2026): Inisialisasi Proyek & Arsitektur Dasar
* Inisialisasi struktur proyek Android, konfigurasi Gradle, .gitignore, dan tema Material Design 3 (Color.kt, Theme.kt, Type.kt, tipografi lokal Lora & Plus Jakarta Sans).
* Penambahan aset font, drawable, dan ikon aplikasi.
* Penyusunan arsitektur **MVVM + Navigation Compose** (ui, iewmodel, data/model, data/remote, data/local, 
avigation, di).
* Pembuatan model data utama dan state UI (LibraryModels.kt, UiState.kt).

### Minggu 2 (13 Nov 2026): Manajemen Sesi & Integrasi REST API
* Implementasi manajemen sesi & token (SessionManager.kt).
* Konfigurasi klien jaringan Retrofit dan JWT Refresh Token (ApiClientProvider.kt, AuthInterceptor.kt, TokenAuthenticator.kt, LibraryApiService.kt).
* Pembuatan LocalSandboxHttpServer.kt untuk simulasi REST API lokal.
* Penyusunan LibraryRepository.kt dan dependency injection di AppContainer.kt.

### Minggu 3 (20 Nov 2026): Autentikasi & Navigasi Multi-Page
* Implementasi alur autentikasi & pengecekan sesi (SplashScreen.kt, AuthViewModel.kt).
* Pembuatan halaman LoginScreen.kt dan RegisterScreen.kt dengan validasi form.
* Pembuatan komponen UI bersama dan dialog form buku di ui/components/.
* Pengaturan navigasi multi-halaman dengan Navigation Compose (AppNavGraph.kt, MainActivity.kt).

### Minggu 4 (27 Nov 2026): Katalog Buku & Detail Buku
* Implementasi logika katalog buku dan pencarian real-time (CatalogViewModel.kt).
* Pembuatan halaman CatalogScreen.kt dengan filter kategori.
* Pembuatan halaman BookDetailScreen.kt untuk informasi buku dan alur peminjaman awal.

### Minggu 5 (4 Des 2026): Sirkulasi Peminjaman & Panel Admin (RBAC)
* Implementasi logika peminjaman, pengembalian, dan hitung denda (LoansViewModel.kt).
* Pembuatan halaman LoansScreen.kt untuk riwayat dan cetak bukti peminjaman.
* Implementasi manajemen buku, rak, peminjaman, dan anggota untuk peran admin (AdminViewModel.kt).
* Pembuatan AdminPanelScreen.kt dengan pembatasan akses berbasis peran (USER & ADMIN).

### Minggu 6 (11 Des 2026): File Storage PDF Lokal & Profil
* Implementasi penyimpanan dan pembacaan file PDF lokal tanpa Room (LocalArchiveManager.kt).
* Implementasi manajemen arsip lokal dan profil pengguna (ArchiveViewModel.kt).
* Pembuatan halaman ProfileArchiveScreen.kt dengan reader PDF native dan konfigurasi server.

### Minggu 7 (18 - 21 Des 2026): Pengujian & Finalisasi
* Penambahan unit test dan Robolectric end-to-end API (pp/src/test/).
* Penambahan instrumented test dasar Android (pp/src/androidTest/).
* Audit akhir kesesuaian arsitektur MVVM, Jetpack Compose, dan pembaruan dokumentasi README.md.
