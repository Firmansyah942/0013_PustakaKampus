package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Loan
import com.example.data.model.LoanStatus
import com.example.data.model.UiState
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.LoanStatusBadge
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer

@Composable
fun LoansScreen(
    currentUser: User?,
    loansState: UiState<List<Loan>>,
    searchQuery: String,
    statusFilter: String,
    isBusy: Boolean,
    onSearchChanged: (String) -> Unit,
    onStatusSelected: (String) -> Unit,
    onRefresh: () -> Unit,
    onSaveReceiptPdf: (Loan) -> Unit,
    onReturnLoan: (Int) -> Unit,
    onDeleteLoan: (Int) -> Unit
) {
    var pendingDeleteLoan by remember { mutableStateOf<Loan?>(null) }

    pendingDeleteLoan?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLoan = null },
            title = { Text("Batalkan / Hapus Peminjaman?") },
            text = {
                Text("Transaksi #${target.idLoan} untuk buku \"${target.judulBuku}\" akan dihapus dan stok buku dipulihkan jika masih aktif.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteLoan(target.idLoan)
                        pendingDeleteLoan = null
                    },
                    modifier = Modifier.testTag("confirm_delete_loan_button")
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLoan = null }) {
                    Text("Tutup")
                }
            }
        )
    }

    val statuses = listOf("SEMUA", "DIPINJAM", "TERLAMBAT", "DIKEMBALIKAN")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (currentUser?.role == UserRole.ADMIN) {
                            "Sirkulasi Peminjaman"
                        } else {
                            "Peminjaman Saya"
                        },
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Pantau tenggat kembali, denda, & cetak bukti PDF",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("loans_refresh_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Muat ulang peminjaman")
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChanged,
                placeholder = { Text("Cari nama peminjam, judul buku, atau status...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChanged("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Bersihkan pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedContainerColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loans_search_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(statuses) { status ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = { onStatusSelected(status) },
                        label = { Text(status) },
                        modifier = Modifier.testTag("loan_status_chip_$status")
                    )
                }
            }
        }

        when (loansState) {
            is UiState.Loading -> LoadingStateView("Memuat riwayat transaksi peminjaman...")
            is UiState.Error -> ErrorStateView(
                message = loansState.message,
                onRetry = onRefresh
            )
            is UiState.Success -> {
                val loans = loansState.data
                if (loans.isEmpty()) {
                    EmptyStateView(
                        title = "Belum Ada Transaksi Peminjaman",
                        subtitle = "Pilih buku di tab Katalog untuk mengajukan peminjaman pertama Anda."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(loans, key = { it.idLoan }) { loan ->
                            LoanTransactionCard(
                                loan = loan,
                                isAdmin = currentUser?.role == UserRole.ADMIN,
                                isBusy = isBusy,
                                onSavePdf = { onSaveReceiptPdf(loan) },
                                onReturn = { onReturnLoan(loan.idLoan) },
                                onDelete = { pendingDeleteLoan = loan }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoanTransactionCard(
    loan: Loan,
    isAdmin: Boolean,
    isBusy: Boolean,
    onSavePdf: () -> Unit,
    onReturn: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("loan_card_${loan.idLoan}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#LOAN-${loan.idLoan.toString().padStart(4, '0')} • Rak ${loan.kodeRak}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LoanStatusBadge(status = loan.status)
            }

            Text(
                text = loan.judulBuku,
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = "Peminjam: ${loan.namaPeminjam} (${loan.nimPeminjam})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Medium
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Tgl Pinjam",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = loan.tanggalPinjam,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column {
                        Text(
                            text = "Tenggat",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = loan.tenggatKembali,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column {
                        Text(
                            text = "Dikembalikan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = loan.tanggalKembali ?: "-",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (loan.denda > 0L) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CrimsonContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Denda Keterlambatan: ${formatRupiah(loan.denda)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = CrimsonAlert,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSavePdf,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_loan_pdf_${loan.idLoan}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan PDF", maxLines = 1)
                }

                if (isAdmin && loan.status != LoanStatus.DIKEMBALIKAN) {
                    Button(
                        onClick = onReturn,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("return_loan_button_${loan.idLoan}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AssignmentTurnedIn,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kembalikan", maxLines = 1)
                    }
                }

                if (isAdmin || loan.status == LoanStatus.DIPINJAM) {
                    IconButton(
                        onClick = onDelete,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("delete_loan_button_${loan.idLoan}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Batalkan atau hapus peminjaman",
                            tint = CrimsonAlert
                        )
                    }
                }
            }
        }
    }
}
