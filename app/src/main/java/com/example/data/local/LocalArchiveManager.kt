package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import com.example.data.model.ArchiveFileType
import com.example.data.model.Book
import com.example.data.model.Loan
import com.example.data.model.LocalArchiveItem
import com.example.data.model.User
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class LocalArchiveManager(private val context: Context) {

    private val archivesDir: File by lazy {
        File(context.filesDir, "elibrary_archives").apply {
            if (!exists()) mkdirs()
        }
    }

    private val indexFile: File by lazy {
        File(archivesDir, "archives_index.json")
    }

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val listType = Types.newParameterizedType(List::class.java, LocalArchiveItem::class.java)
    private val indexAdapter = moshi.adapter<List<LocalArchiveItem>>(listType)

    suspend fun getArchives(query: String = ""): List<LocalArchiveItem> = withContext(Dispatchers.IO) {
        val items = readIndex().filter { File(it.filePath).exists() }
        if (items.size != readIndex().size) {
            writeIndex(items)
        }
        val trimmed = query.trim().lowercase(Locale.getDefault())
        if (trimmed.isEmpty()) {
            items.sortedByDescending { it.downloadedAt }
        } else {
            items.filter { item ->
                item.fileName.lowercase(Locale.getDefault()).contains(trimmed) ||
                    item.downloadedAt.lowercase(Locale.getDefault()).contains(trimmed) ||
                    item.notes.lowercase(Locale.getDefault()).contains(trimmed) ||
                    item.relatedTitle.lowercase(Locale.getDefault()).contains(trimmed)
            }.sortedByDescending { it.downloadedAt }
        }
    }

    suspend fun generateLoanReceiptPdf(loan: Loan, user: User?): LocalArchiveItem = withContext(Dispatchers.IO) {
        val safeTitle = sanitizeFileName(loan.judulBuku).take(24)
        val fileName = "Bukti_Pinjam_${loan.idLoan}_$safeTitle.pdf"
        val targetFile = uniqueTargetFile(fileName)

        val pdfSuccess = runCatching {
            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = pdf.startPage(pageInfo)
            drawLoanReceiptPage(page.canvas, loan, user)
            pdf.finishPage(page)
            FileOutputStream(targetFile).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()
        }.isSuccess

        if (!pdfSuccess) {
            writeFallbackPdf(
                targetFile,
                listOf(
                    "PUSTAKA KAMPUS - BUKTI PEMINJAMAN #${loan.idLoan}",
                    "Peminjam: ${loan.namaPeminjam} (${loan.nimPeminjam})",
                    "Buku: ${loan.judulBuku} (ISBN ${loan.isbnBuku})",
                    "Pinjam: ${loan.tanggalPinjam} | Tenggat: ${loan.tenggatKembali}",
                    "Status: ${loan.status.name} | Denda: Rp ${loan.denda}"
                )
            )
        }

        val item = LocalArchiveItem(
            id = UUID.randomUUID().toString(),
            fileName = targetFile.name,
            filePath = targetFile.absolutePath,
            type = ArchiveFileType.PDF_BUKTI,
            mimeType = "application/pdf",
            sizeBytes = targetFile.length(),
            downloadedAt = nowTimestamp(),
            notes = "Bukti transaksi peminjaman #${loan.idLoan} (${loan.status.name})",
            relatedTitle = loan.judulBuku
        )
        upsertIndexItem(item)
        item
    }

    suspend fun saveEbookPreviewPdf(book: Book): LocalArchiveItem = withContext(Dispatchers.IO) {
        val safeTitle = sanitizeFileName(book.judul).take(26)
        val fileName = "Preview_Ebook_$safeTitle.pdf"
        val targetFile = uniqueTargetFile(fileName)

        val pdfSuccess = runCatching {
            val pdf = PdfDocument()
            val page1Info = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page1 = pdf.startPage(page1Info)
            drawEbookCoverPage(page1.canvas, book)
            pdf.finishPage(page1)

            val page2Info = PdfDocument.PageInfo.Builder(595, 842, 2).create()
            val page2 = pdf.startPage(page2Info)
            drawEbookChapterPage(page2.canvas, book)
            pdf.finishPage(page2)

            FileOutputStream(targetFile).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()
        }.isSuccess

        if (!pdfSuccess) {
            writeFallbackPdf(
                targetFile,
                listOf(
                    "CUPLIKAN E-BOOK - PUSTAKA KAMPUS",
                    "Judul: ${book.judul}",
                    "Penulis: ${book.penulis} | Penerbit: ${book.penerbit} (${book.tahunTerbit})",
                    "ISBN: ${book.isbn} | Rak: ${book.kodeRak}",
                    "Bab I: Pendahuluan dan Kerangka Konseptual"
                )
            )
        }

        val item = LocalArchiveItem(
            id = UUID.randomUUID().toString(),
            fileName = targetFile.name,
            filePath = targetFile.absolutePath,
            type = ArchiveFileType.EBOOK_PREVIEW,
            mimeType = "application/pdf",
            sizeBytes = targetFile.length(),
            downloadedAt = nowTimestamp(),
            notes = "Cuplikan E-Book Bab 1 • Rak ${book.kodeRak} • ISBN ${book.isbn}",
            relatedTitle = book.judul
        )
        upsertIndexItem(item)
        item
    }

    private fun writeFallbackPdf(targetFile: File, lines: List<String>) {
        val escapedLines = lines.mapIndexed { i, text ->
            val clean = text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
            val y = 760 - (i * 24)
            "BT /F1 12 Tf 50 $y Td ($clean) Tj ET"
        }.joinToString("\n")
        val contentStream = "$escapedLines\n"
        val pdfBytes = buildString {
            append("%PDF-1.4\n")
            append("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n")
            append("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n")
            append("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj\n")
            append("4 0 obj << /Length ${contentStream.toByteArray().size} >> stream\n$contentStream\nendstream endobj\n")
            append("5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n")
            append("trailer << /Root 1 0 R >>\n%%EOF\n")
        }.toByteArray(Charsets.UTF_8)
        targetFile.writeBytes(pdfBytes)
    }

    suspend fun updateArchive(id: String, newFileNameInput: String, newNotes: String): LocalArchiveItem =
        withContext(Dispatchers.IO) {
            val list = readIndex().toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            if (idx == -1) throw IllegalArgumentException("Arsip lokal tidak ditemukan")

            val existing = list[idx]
            val oldFile = File(existing.filePath)
            val ext = oldFile.extension.ifEmpty { "pdf" }
            val cleanedBase = sanitizeFileName(newFileNameInput.removeSuffix(".$ext"))
                .ifEmpty { oldFile.nameWithoutExtension }
            val desiredName = "$cleanedBase.$ext"

            var finalFile = oldFile
            if (desiredName != oldFile.name && oldFile.exists()) {
                val candidate = uniqueTargetFile(desiredName)
                if (oldFile.renameTo(candidate)) {
                    finalFile = candidate
                }
            }

            val updated = existing.copy(
                fileName = finalFile.name,
                filePath = finalFile.absolutePath,
                sizeBytes = if (finalFile.exists()) finalFile.length() else existing.sizeBytes,
                notes = newNotes.trim()
            )
            list[idx] = updated
            writeIndex(list)
            updated
        }

    suspend fun deleteArchive(id: String): Boolean = withContext(Dispatchers.IO) {
        val list = readIndex().toMutableList()
        val item = list.find { it.id == id } ?: return@withContext false
        val file = File(item.filePath)
        if (file.exists()) {
            file.delete()
        }
        list.removeAll { it.id == id }
        writeIndex(list)
        true
    }

    suspend fun renderPdfPages(item: LocalArchiveItem): List<Bitmap> = withContext(Dispatchers.IO) {
        val file = File(item.filePath)
        if (!file.exists()) return@withContext emptyList()
        val bitmaps = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val width = (page.width * 2).coerceAtMost(1400)
                        val height = (page.height * 2).coerceAtMost(2000)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps.add(bmp)
                    }
                }
            }
        }
        bitmaps
    }

    fun getShareUri(item: LocalArchiveItem): Uri {
        val file = File(item.filePath)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun getArchiveById(id: String): LocalArchiveItem? = readIndex().find { it.id == id }

    private fun readIndex(): List<LocalArchiveItem> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val json = indexFile.readText()
            indexAdapter.fromJson(json) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun writeIndex(items: List<LocalArchiveItem>) {
        val json = indexAdapter.toJson(items)
        indexFile.writeText(json)
    }

    private fun upsertIndexItem(item: LocalArchiveItem) {
        val list = readIndex().toMutableList()
        list.add(0, item)
        writeIndex(list)
    }

    private fun uniqueTargetFile(preferredName: String): File {
        val base = File(preferredName).nameWithoutExtension
        val ext = File(preferredName).extension.ifEmpty { "pdf" }
        var candidate = File(archivesDir, "$base.$ext")
        var counter = 1
        while (candidate.exists()) {
            candidate = File(archivesDir, "${base}_$counter.$ext")
            counter++
        }
        return candidate
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.trim()
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .ifEmpty { "Dokumen_Pustaka" }
    }

    private fun nowTimestamp(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        return sdf.format(Date())
    }

    private fun drawLoanReceiptPage(canvas: Canvas, loan: Loan, user: User?) {
        val navy = Color.parseColor("#12314D")
        val terracotta = Color.parseColor("#C25E33")
        val parchment = Color.parseColor("#FAF8F4")
        val borderGray = Color.parseColor("#D8D2C5")
        val darkInk = Color.parseColor("#1A1E24")
        val mutedInk = Color.parseColor("#5A6270")

        // Background
        canvas.drawColor(Color.WHITE)

        // Header banner
        val headerPaint = Paint().apply { color = navy }
        canvas.drawRect(0f, 0f, 595f, 130f, headerPaint)

        val accentPaint = Paint().apply { color = terracotta }
        canvas.drawRect(0f, 130f, 595f, 136f, accentPaint)

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 24f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#D6E4F0")
            textSize = 12f
            isAntiAlias = true
        }
        canvas.drawText("PUSTAKA KAMPUS • E-LIBRARY", 40f, 56f, titlePaint)
        canvas.drawText("BUKTI RESMI TRANSAKSI PEMINJAMAN BUKU PERPUSTAKAAN", 40f, 82f, subtitlePaint)
        canvas.drawText("Kode Transaksi: #LOAN-${loan.idLoan.toString().padStart(5, '0')}", 40f, 108f, subtitlePaint)

        // Card container
        val cardPaint = Paint().apply { color = parchment }
        val strokePaint = Paint().apply {
            color = borderGray
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val cardRect = RectF(40f, 165f, 555f, 580f)
        canvas.drawRoundRect(cardRect, 12f, 12f, cardPaint)
        canvas.drawRoundRect(cardRect, 12f, 12f, strokePaint)

        val sectionPaint = Paint().apply {
            color = navy
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = mutedInk
            textSize = 12f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = darkInk
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }

        var y = 200f
        canvas.drawText("IDENTITAS PEMINJAM", 64f, y, sectionPaint)
        y += 26f
        canvas.drawText("Nama Lengkap", 64f, y, labelPaint)
        canvas.drawText(loan.namaPeminjam.ifEmpty { user?.namaLengkap ?: "-" }, 220f, y, valuePaint)
        y += 22f
        canvas.drawText("NIM / NIDN", 64f, y, labelPaint)
        canvas.drawText(loan.nimPeminjam.ifEmpty { user?.nimNidn ?: "-" }, 220f, y, valuePaint)
        y += 22f
        canvas.drawText("Email Kampus", 64f, y, labelPaint)
        canvas.drawText(user?.email ?: "-", 220f, y, valuePaint)

        y += 34f
        canvas.drawLine(64f, y, 531f, y, strokePaint)
        y += 28f

        canvas.drawText("DETAIL LITERATUR", 64f, y, sectionPaint)
        y += 26f
        canvas.drawText("Judul Buku", 64f, y, labelPaint)
        drawWrappedText(canvas, loan.judulBuku, 220f, y, 300f, valuePaint)
        y += 38f
        canvas.drawText("ISBN", 64f, y, labelPaint)
        canvas.drawText(loan.isbnBuku.ifEmpty { "-" }, 220f, y, valuePaint)
        y += 22f
        canvas.drawText("Lokasi Rak", 64f, y, labelPaint)
        canvas.drawText(loan.kodeRak.ifEmpty { "-" }, 220f, y, valuePaint)

        y += 34f
        canvas.drawLine(64f, y, 531f, y, strokePaint)
        y += 28f

        canvas.drawText("RINGKASAN SIRKULASI", 64f, y, sectionPaint)
        y += 26f
        canvas.drawText("Tanggal Pinjam", 64f, y, labelPaint)
        canvas.drawText(loan.tanggalPinjam, 220f, y, valuePaint)
        y += 22f
        canvas.drawText("Tenggat Kembali", 64f, y, labelPaint)
        canvas.drawText(loan.tenggatKembali, 220f, y, valuePaint)
        y += 22f
        canvas.drawText("Tanggal Kembali", 64f, y, labelPaint)
        canvas.drawText(loan.tanggalKembali ?: "Belum Dikembalikan", 220f, y, valuePaint)
        y += 22f
        canvas.drawText("Status", 64f, y, labelPaint)
        val statusColor = when (loan.status.name) {
            "DIKEMBALIKAN" -> Color.parseColor("#1F7A53")
            "TERLAMBAT" -> Color.parseColor("#C62828")
            else -> terracotta
        }
        val statusPaint = Paint(valuePaint).apply { color = statusColor }
        canvas.drawText(loan.status.name, 220f, y, statusPaint)
        y += 22f
        canvas.drawText("Denda Keterlambatan", 64f, y, labelPaint)
        val rupiah = NumberFormat.getCurrencyInstance(Locale("in", "ID")).format(loan.denda)
        canvas.drawText(rupiah, 220f, y, valuePaint)

        // Verification block
        val verifRect = RectF(40f, 610f, 555f, 710f)
        canvas.drawRoundRect(verifRect, 10f, 10f, strokePaint)
        canvas.drawText("CATATAN KEBIJAKAN PERPUSTAKAAN", 64f, 640f, sectionPaint)
        canvas.drawText("1. Harap kembalikan buku sebelum tanggal tenggat untuk menghindari denda Rp 2.000/hari.", 64f, 665f, labelPaint)
        canvas.drawText("2. Tunjukkan dokumen PDF ini kepada petugas pustakawan saat pengembalian di meja sirkulasi.", 64f, 685f, labelPaint)

        val footerPaint = Paint().apply {
            color = mutedInk
            textSize = 10f
            isAntiAlias = true
        }
        canvas.drawText("Dicetak secara digital oleh PustakaKampus Android pada ${nowTimestamp()}", 40f, 795f, footerPaint)
    }

    private fun drawEbookCoverPage(canvas: Canvas, book: Book) {
        val navy = Color.parseColor("#12314D")
        val gold = Color.parseColor("#B58328")
        val ivory = Color.parseColor("#FAF8F4")
        val muted = Color.parseColor("#5A6270")

        canvas.drawColor(ivory)
        val borderPaint = Paint().apply {
            color = navy
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRect(32f, 32f, 563f, 810f, borderPaint)

        val topBar = Paint().apply { color = navy }
        canvas.drawRect(32f, 32f, 563f, 110f, topBar)

        val badgePaint = Paint().apply {
            color = gold
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("CUPLIKAN E-BOOK RESMI • PUSTAKA KAMPUS", 56f, 78f, badgePaint)

        val titlePaint = Paint().apply {
            color = navy
            textSize = 28f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        drawWrappedText(canvas, book.judul, 56f, 220f, 480f, titlePaint, lineHeight = 36f)

        val authorPaint = Paint().apply {
            color = Color.parseColor("#C25E33")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("Oleh: ${book.penulis}", 56f, 340f, authorPaint)

        val metaPaint = Paint().apply {
            color = muted
            textSize = 13f
            isAntiAlias = true
        }
        canvas.drawText("Penerbit: ${book.penerbit} (${book.tahunTerbit})", 56f, 390f, metaPaint)
        canvas.drawText("ISBN: ${book.isbn}", 56f, 415f, metaPaint)
        canvas.drawText("Kategori: ${book.namaKategori} • Rak ${book.kodeRak}", 56f, 440f, metaPaint)

        val synopsisHeader = Paint().apply {
            color = navy
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("SINOPSIS LITERATUR", 56f, 500f, synopsisHeader)
        val synopsisBody = Paint().apply {
            color = Color.parseColor("#2A303A")
            textSize = 13f
            isAntiAlias = true
        }
        val synopsis = book.sinopsis?.takeIf { it.isNotBlank() }
            ?: "Literatur akademik ini menyediakan landasan konseptual, metodologi riset, dan studi kasus terstruktur bagi mahasiswa maupun dosen dalam perkuliahan dan penelitian ilmiah di lingkungan kampus."
        drawWrappedText(canvas, synopsis, 56f, 530f, 480f, synopsisBody, lineHeight = 20f)

        canvas.drawText("Halaman 1 dari 2 • Arsip Offline Perpustakaan Kampus", 56f, 775f, metaPaint)
    }

    private fun drawEbookChapterPage(canvas: Canvas, book: Book) {
        val navy = Color.parseColor("#12314D")
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1A1E24")
            textSize = 13f
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = navy
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val metaPaint = Paint().apply {
            color = Color.parseColor("#5A6270")
            textSize = 11f
            isAntiAlias = true
        }

        canvas.drawColor(Color.WHITE)
        canvas.drawText("${book.judul} — Cuplikan Bab I", 52f, 56f, metaPaint)
        canvas.drawText("BAB I: PENDAHULUAN & KERANGKA KONSEPTUAL", 52f, 106f, headingPaint)

        val paragraphs = listOf(
            "1.1 Latar Belakang Keilmuan",
            "Perkembangan ilmu pengetahuan modern menuntut penguasaan fondasi teoretis sekaligus keterampilan implementasi praktis. Buku \"${book.judul}\" yang disusun oleh ${book.penulis} hadir sebagai rujukan sistematis untuk menjawab kebutuhan civitas akademika dalam memahami topik inti di bidang ${book.namaKategori}.",
            "1.2 Tujuan Pembelajaran",
            "Setelah mempelajari bagian awal literatur ini, pembaca diharapkan mampu merumuskan pendekatan analitis yang tepat, membandingkan metode klasik dan kontemporer, serta menerapkan prinsip keilmuan dalam studi kasus nyata di laboratorium maupun penelitian lapangan.",
            "1.3 Ringkasan Isi Lengkap",
            "Untuk membaca keseluruhan bab dan lampiran latihan secara lengkap, silakan lakukan peminjaman fisik buku di Rak ${book.kodeRak} melalui menu Peminjaman pada aplikasi PustakaKampus."
        )

        var y = 150f
        paragraphs.forEachIndexed { index, text ->
            val paint = if (index % 2 == 0) {
                Paint(bodyPaint).apply {
                    color = navy
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 14f
                }
            } else {
                bodyPaint
            }
            val linesUsed = drawWrappedText(canvas, text, 52f, y, 490f, paint, lineHeight = 20f)
            y += linesUsed * 20f + 16f
        }

        canvas.drawText("Halaman 2 dari 2 • Diunduh pada ${nowTimestamp()}", 52f, 790f, metaPaint)
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float = 18f
    ): Int {
        val words = text.split(" ")
        var line = ""
        var y = startY
        var lines = 0
        for (word in words) {
            val testLine = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(testLine) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line, x, y, paint)
                line = word
                y += lineHeight
                lines++
            } else {
                line = testLine
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line, x, y, paint)
            lines++
        }
        return lines
    }
}
