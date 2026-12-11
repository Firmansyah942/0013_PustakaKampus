package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalArchiveManager
import com.example.data.model.BookWriteRequest
import com.example.data.model.CategoryWriteRequest
import com.example.data.model.LoanStatus
import com.example.data.model.UserRole
import com.example.di.AppContainer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches PustakaKampus`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("PustakaKampus", appName)
    }

    @Test
    fun `end to end REST API auth borrow return and role enforcement`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(context)
        val repo = container.repository

        // 1. Login as student
        val studentLogin = repo.login("mahasiswa@kampus.ac.id", "mhs123")
        assertTrue(studentLogin.isSuccess)
        assertEquals(UserRole.USER, studentLogin.getOrThrow().user.role)

        // 2. Student cannot create a book (403)
        val forbiddenCreate = repo.createBook(
            BookWriteRequest(
                idCategory = 1,
                isbn = "978-000-111",
                judul = "Uji Coba",
                penulis = "Anon",
                penerbit = "Kampus",
                tahunTerbit = 2025,
                stokTersedia = 2
            )
        )
        assertTrue(forbiddenCreate.isFailure)

        // 3. Verify JWT session check (/auth/me)
        val meResult = repo.verifyOrRefreshSession()
        assertNotNull(meResult.getOrNull())

        // 4. Student borrows book #2 (stock initially 4 -> becomes 3)
        val beforeBook = repo.getBookById(2).getOrThrow()
        val borrowRes = repo.createLoan(2, 7)
        assertTrue(borrowRes.isSuccess)
        val loan = borrowRes.getOrThrow()
        assertEquals(LoanStatus.DIPINJAM, loan.status)

        val afterBorrowBook = repo.getBookById(2).getOrThrow()
        assertEquals(beforeBook.stokTersedia - 1, afterBorrowBook.stokTersedia)

        // 5. Login as Admin and validate return (stock returns to 4)
        val adminLogin = repo.login("admin@kampus.ac.id", "admin123")
        assertTrue(adminLogin.isSuccess)
        assertEquals(UserRole.ADMIN, adminLogin.getOrThrow().user.role)

        val returnRes = repo.returnLoan(loan.idLoan)
        assertTrue(returnRes.isSuccess)
        assertEquals(LoanStatus.DIKEMBALIKAN, returnRes.getOrThrow().status)

        val afterReturnBook = repo.getBookById(2).getOrThrow()
        assertEquals(beforeBook.stokTersedia, afterReturnBook.stokTersedia)

        // 6. Admin Category CRUDS
        val createdCat = repo.createCategory(
            CategoryWriteRequest("Hukum Bisnis", "RAK-F01", "Koleksi hukum & regulasi")
        ).getOrThrow()
        val fetchedCats = repo.getCategories("RAK-F01").getOrThrow()
        assertTrue(fetchedCats.any { it.idCategory == createdCat.idCategory })
        assertTrue(repo.deleteCategory(createdCat.idCategory).isSuccess)
    }

    @Test
    fun `local archive manager CRUDS creates renames searches and deletes PDF files`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(context)
        val repo = container.repository
        val archiveManager = LocalArchiveManager(context)

        val auth = repo.login("mahasiswa@kampus.ac.id", "mhs123").getOrThrow()
        val book = repo.getBookById(1).getOrThrow()

        // Create PDF e-book preview
        val saved = archiveManager.saveEbookPreviewPdf(book)
        assertTrue(File(saved.filePath).exists())

        // Search
        val found = archiveManager.getArchives("Arsitektur")
        assertTrue(found.any { it.id == saved.id })

        // Update (rename + notes)
        val updated = archiveManager.updateArchive(
            saved.id,
            "Ringkasan_Bab1_CleanCode",
            "Catatan ujian tengah semester"
        )
        assertEquals("Ringkasan_Bab1_CleanCode.pdf", updated.fileName)
        assertEquals("Catatan ujian tengah semester", updated.notes)
        assertTrue(File(updated.filePath).exists())

        // Delete
        assertTrue(archiveManager.deleteArchive(updated.id))
        assertFalse(File(updated.filePath).exists())
        assertEquals(0, archiveManager.getArchives("Ringkasan_Bab1_CleanCode").size)
    }
}
