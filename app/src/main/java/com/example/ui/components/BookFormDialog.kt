package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Book
import com.example.data.model.BookWriteRequest
import com.example.data.model.Category

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookFormDialog(
    editingBook: Book?,
    categories: List<Category>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (BookWriteRequest) -> Unit
) {
    var judul by remember(editingBook) { mutableStateOf(editingBook?.judul ?: "") }
    var penulis by remember(editingBook) { mutableStateOf(editingBook?.penulis ?: "") }
    var isbn by remember(editingBook) { mutableStateOf(editingBook?.isbn ?: "") }
    var penerbit by remember(editingBook) { mutableStateOf(editingBook?.penerbit ?: "") }
    var tahun by remember(editingBook) { mutableStateOf(editingBook?.tahunTerbit?.toString() ?: "2025") }
    var stok by remember(editingBook) { mutableStateOf(editingBook?.stokTersedia?.toString() ?: "5") }
    var coverUrl by remember(editingBook) { mutableStateOf(editingBook?.coverUrl ?: "") }
    var sinopsis by remember(editingBook) { mutableStateOf(editingBook?.sinopsis ?: "") }

    val defaultCatId = editingBook?.idCategory ?: categories.firstOrNull()?.idCategory ?: 1
    var selectedCatId by remember(editingBook, categories) { mutableIntStateOf(defaultCatId) }
    var catExpanded by remember { mutableStateOf(false) }

    var validationError by remember { mutableStateOf<String?>(null) }

    // Compliant Android Photo Picker (zero storage permission needed)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coverUrl = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text(
                text = if (editingBook == null) "Tambah Buku Baru" else "Edit Informasi Buku",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BookCoverImage(
                        coverUrl = coverUrl.takeIf { it.isNotBlank() },
                        title = judul.ifBlank { "Sampul" },
                        modifier = Modifier.size(width = 64.dp, height = 88.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_book_cover_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pilih Sampul")
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (coverUrl.isBlank()) "Default sampul editorial" else "Sampul dipilih",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = catExpanded,
                    onExpandedChange = { catExpanded = !catExpanded }
                ) {
                    val selectedCatName = categories.find { it.idCategory == selectedCatId }
                        ?.let { "${it.namaKategori} (${it.kodeRak})" } ?: "Pilih Kategori"
                    OutlinedTextField(
                        value = selectedCatName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kategori & Lokasi Rak") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = catExpanded,
                        onDismissRequest = { catExpanded = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text("${cat.namaKategori} (${cat.kodeRak})") },
                                onClick = {
                                    selectedCatId = cat.idCategory
                                    catExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = judul,
                    onValueChange = { judul = it; validationError = null },
                    label = { Text("Judul Buku *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("book_title_input")
                )

                OutlinedTextField(
                    value = penulis,
                    onValueChange = { penulis = it; validationError = null },
                    label = { Text("Penulis *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("book_author_input")
                )

                OutlinedTextField(
                    value = isbn,
                    onValueChange = { isbn = it; validationError = null },
                    label = { Text("ISBN *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("book_isbn_input")
                )

                OutlinedTextField(
                    value = penerbit,
                    onValueChange = { penerbit = it; validationError = null },
                    label = { Text("Penerbit *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("book_publisher_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = tahun,
                        onValueChange = { tahun = it.filter { ch -> ch.isDigit() }; validationError = null },
                        label = { Text("Tahun") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("book_year_input")
                    )
                    OutlinedTextField(
                        value = stok,
                        onValueChange = { stok = it.filter { ch -> ch.isDigit() }; validationError = null },
                        label = { Text("Stok *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("book_stock_input")
                    )
                }

                OutlinedTextField(
                    value = sinopsis,
                    onValueChange = { sinopsis = it },
                    label = { Text("Sinopsis Singkat") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                validationError?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val tahunNum = tahun.toIntOrNull()
                    val stokNum = stok.toIntOrNull()
                    when {
                        judul.isBlank() || penulis.isBlank() || isbn.isBlank() || penerbit.isBlank() -> {
                            validationError = "Judul, penulis, ISBN, dan penerbit wajib diisi."
                        }
                        tahunNum == null || tahunNum < 1900 || tahunNum > 2030 -> {
                            validationError = "Tahun terbit harus di antara 1900 hingga 2030."
                        }
                        stokNum == null || stokNum < 0 -> {
                            validationError = "Stok buku tidak boleh negatif."
                        }
                        else -> {
                            onSubmit(
                                BookWriteRequest(
                                    idCategory = selectedCatId,
                                    isbn = isbn.trim(),
                                    judul = judul.trim(),
                                    penulis = penulis.trim(),
                                    penerbit = penerbit.trim(),
                                    tahunTerbit = tahunNum,
                                    stokTersedia = stokNum,
                                    coverUrl = coverUrl.takeIf { it.isNotBlank() },
                                    sinopsis = sinopsis.takeIf { it.isNotBlank() }
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_book_button")
            ) {
                Text(if (isBusy) "Menyimpan..." else "Simpan Buku")
            }
        },
        dismissButton = {
            TextButton(enabled = !isBusy, onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
