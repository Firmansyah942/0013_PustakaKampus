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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.Book
import com.example.data.model.BookWriteRequest
import com.example.data.model.Category
import com.example.data.model.CategoryWriteRequest
import com.example.data.model.Loan
import com.example.data.model.LoanStatus
import com.example.data.model.UiState
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.UserWriteRequest
import com.example.ui.components.BookCoverImage
import com.example.ui.components.BookFormDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.LoanStatusBadge
import com.example.ui.components.StockBadge
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldAvailable
import com.example.ui.theme.EmeraldContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    booksState: UiState<List<Book>>,
    categoriesState: UiState<List<Category>>,
    loansState: UiState<List<Loan>>,
    usersState: UiState<List<User>>,
    bookSearch: String,
    categorySearch: String,
    loanSearch: String,
    userSearch: String,
    isBusy: Boolean,
    onBookSearch: (String) -> Unit,
    onCategorySearch: (String) -> Unit,
    onLoanSearch: (String) -> Unit,
    onUserSearch: (String) -> Unit,
    onRefreshAll: () -> Unit,
    onSaveBook: (Int?, BookWriteRequest, () -> Unit) -> Unit,
    onDeleteBook: (Int) -> Unit,
    onSaveCategory: (Int?, CategoryWriteRequest, () -> Unit) -> Unit,
    onDeleteCategory: (Int) -> Unit,
    onReturnLoan: (Int) -> Unit,
    onDeleteLoan: (Int) -> Unit,
    onSaveUser: (Int?, UserWriteRequest, () -> Unit) -> Unit,
    onDeleteUser: (Int) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Buku", "Kategori & Rak", "Pengembalian", "Anggota")

    var editingBook by remember { mutableStateOf<Book?>(null) }
    var showBookDialog by remember { mutableStateOf(false) }

    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }

    var editingUser by remember { mutableStateOf<User?>(null) }
    var showUserDialog by remember { mutableStateOf(false) }

    val categories = (categoriesState as? UiState.Success)?.data ?: emptyList()

    if (showBookDialog) {
        BookFormDialog(
            editingBook = editingBook,
            categories = categories,
            isBusy = isBusy,
            onDismiss = { showBookDialog = false },
            onSubmit = { req ->
                onSaveBook(editingBook?.idBook, req) { showBookDialog = false }
            }
        )
    }

    if (showCategoryDialog) {
        CategoryFormDialog(
            editing = editingCategory,
            isBusy = isBusy,
            onDismiss = { showCategoryDialog = false },
            onSubmit = { req ->
                onSaveCategory(editingCategory?.idCategory, req) { showCategoryDialog = false }
            }
        )
    }

    if (showUserDialog) {
        UserFormDialog(
            editing = editingUser,
            isBusy = isBusy,
            onDismiss = { showUserDialog = false },
            onSubmit = { req ->
                onSaveUser(editingUser?.idUser, req) { showUserDialog = false }
            }
        )
    }

    val totalBooks = (booksState as? UiState.Success)?.data?.size ?: 0
    val totalCategories = categories.size
    val activeLoans = (loansState as? UiState.Success)?.data?.count { it.status != LoanStatus.DIKEMBALIKAN } ?: 0
    val totalUsers = (usersState as? UiState.Success)?.data?.size ?: 0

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
                Column {
                    Text(
                        text = "Panel Pustakawan",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Kelola master data buku, rak, anggota & pengembalian",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefreshAll,
                    modifier = Modifier.testTag("admin_refresh_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Muat ulang semua data")
                }
            }

            // Summary KPI Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricChip(
                    label = "Buku",
                    value = totalBooks.toString(),
                    modifier = Modifier.weight(1f)
                )
                MetricChip(
                    label = "Kategori",
                    value = totalCategories.toString(),
                    modifier = Modifier.weight(1f)
                )
                MetricChip(
                    label = "Dipinjam",
                    value = activeLoans.toString(),
                    modifier = Modifier.weight(1f)
                )
                MetricChip(
                    label = "Anggota",
                    value = totalUsers.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title) },
                    modifier = Modifier.testTag("admin_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> AdminBooksTab(
                state = booksState,
                searchQuery = bookSearch,
                onSearchChanged = onBookSearch,
                onAdd = { editingBook = null; showBookDialog = true },
                onEdit = { editingBook = it; showBookDialog = true },
                onDelete = onDeleteBook,
                onRetry = onRefreshAll
            )

            1 -> AdminCategoriesTab(
                state = categoriesState,
                searchQuery = categorySearch,
                onSearchChanged = onCategorySearch,
                onAdd = { editingCategory = null; showCategoryDialog = true },
                onEdit = { editingCategory = it; showCategoryDialog = true },
                onDelete = onDeleteCategory,
                onRetry = onRefreshAll
            )

            2 -> AdminLoansTab(
                state = loansState,
                searchQuery = loanSearch,
                isBusy = isBusy,
                onSearchChanged = onLoanSearch,
                onReturn = onReturnLoan,
                onDelete = onDeleteLoan,
                onRetry = onRefreshAll
            )

            3 -> AdminUsersTab(
                state = usersState,
                searchQuery = userSearch,
                onSearchChanged = onUserSearch,
                onAdd = { editingUser = null; showUserDialog = true },
                onEdit = { editingUser = it; showUserDialog = true },
                onDelete = onDeleteUser,
                onRetry = onRefreshAll
            )
        }
    }
}

@Composable
private fun MetricChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun AdminSearchAndAddBar(
    query: String,
    placeholder: String,
    addButtonLabel: String?,
    onQueryChange: (String) -> Unit,
    onAddClick: () -> Unit,
    searchTag: String,
    addTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(placeholder) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .weight(1f)
                .testTag(searchTag)
        )
        if (addButtonLabel != null) {
            Button(
                onClick = onAddClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(54.dp)
                    .testTag(addTag)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = addButtonLabel)
                Spacer(modifier = Modifier.width(4.dp))
                Text(addButtonLabel)
            }
        }
    }
}

@Composable
private fun AdminBooksTab(
    state: UiState<List<Book>>,
    searchQuery: String,
    onSearchChanged: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Book) -> Unit,
    onDelete: (Int) -> Unit,
    onRetry: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf<Book?>(null) }
    confirmDelete?.let { b ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Hapus Buku?") },
            text = { Text("Yakin ingin menghapus \"${b.judul}\" dari database?") },
            confirmButton = {
                Button(onClick = { onDelete(b.idBook); confirmDelete = null }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Batal") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AdminSearchAndAddBar(
            query = searchQuery,
            placeholder = "Cari judul, penulis, ISBN...",
            addButtonLabel = "Tambah",
            onQueryChange = onSearchChanged,
            onAddClick = onAdd,
            searchTag = "admin_book_search",
            addTag = "admin_add_book_button"
        )
        when (state) {
            is UiState.Loading -> LoadingStateView()
            is UiState.Error -> ErrorStateView(state.message, onRetry)
            is UiState.Success -> {
                val list = state.data
                if (list.isEmpty()) {
                    EmptyStateView("Belum Ada Buku", "Tambahkan buku baru menggunakan tombol Tambah.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.idBook }) { book ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    BookCoverImage(
                                        coverUrl = book.coverUrl,
                                        title = book.judul,
                                        modifier = Modifier.size(width = 48.dp, height = 68.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(book.judul, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                        Text(
                                            "${book.penulis} • ${book.kodeRak}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        StockBadge(stock = book.stokTersedia)
                                    }
                                    IconButton(onClick = { onEdit(book) }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit buku")
                                    }
                                    IconButton(onClick = { confirmDelete = book }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus buku", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCategoriesTab(
    state: UiState<List<Category>>,
    searchQuery: String,
    onSearchChanged: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Category) -> Unit,
    onDelete: (Int) -> Unit,
    onRetry: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf<Category?>(null) }
    confirmDelete?.let { cat ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Hapus Kategori?") },
            text = { Text("Kategori \"${cat.namaKategori}\" (${cat.kodeRak}) akan dihapus.") },
            confirmButton = {
                Button(onClick = { onDelete(cat.idCategory); confirmDelete = null }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Batal") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AdminSearchAndAddBar(
            query = searchQuery,
            placeholder = "Cari kategori atau kode rak...",
            addButtonLabel = "Tambah",
            onQueryChange = onSearchChanged,
            onAddClick = onAdd,
            searchTag = "admin_category_search",
            addTag = "admin_add_category_button"
        )
        when (state) {
            is UiState.Loading -> LoadingStateView()
            is UiState.Error -> ErrorStateView(state.message, onRetry)
            is UiState.Success -> {
                val list = state.data
                if (list.isEmpty()) {
                    EmptyStateView("Kategori Kosong", "Tambahkan kategori dan kode rak perpustakaan.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.idCategory }) { cat ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Category,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${cat.namaKategori} • ${cat.kodeRak}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "${cat.jumlahKoleksi} koleksi • ${cat.deskripsi}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                    IconButton(onClick = { onEdit(cat) }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit kategori")
                                    }
                                    IconButton(onClick = { confirmDelete = cat }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus kategori", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminLoansTab(
    state: UiState<List<Loan>>,
    searchQuery: String,
    isBusy: Boolean,
    onSearchChanged: (String) -> Unit,
    onReturn: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onRetry: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        AdminSearchAndAddBar(
            query = searchQuery,
            placeholder = "Cari peminjam, buku, atau status...",
            addButtonLabel = null,
            onQueryChange = onSearchChanged,
            onAddClick = {},
            searchTag = "admin_loan_search",
            addTag = "admin_add_loan_unused"
        )
        when (state) {
            is UiState.Loading -> LoadingStateView()
            is UiState.Error -> ErrorStateView(state.message, onRetry)
            is UiState.Success -> {
                val list = state.data
                if (list.isEmpty()) {
                    EmptyStateView("Tidak Ada Peminjaman", "Belum ada transaksi sirkulasi yang sesuai.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.idLoan }) { loan ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${loan.namaPeminjam} (${loan.nimPeminjam})",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        LoanStatusBadge(status = loan.status)
                                    }
                                    Text(
                                        text = loan.judulBuku,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "Pinjam: ${loan.tanggalPinjam} • Tenggat: ${loan.tenggatKembali}" +
                                            if (loan.denda > 0) " • Denda: ${formatRupiah(loan.denda)}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (loan.status != LoanStatus.DIKEMBALIKAN) {
                                            Button(
                                                onClick = { onReturn(loan.idLoan) },
                                                enabled = !isBusy,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("admin_validate_return_${loan.idLoan}")
                                            ) {
                                                Icon(
                                                    Icons.Outlined.AssignmentTurnedIn,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Validasi Kembali")
                                            }
                                        }
                                        IconButton(onClick = { onDelete(loan.idLoan) }) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Hapus transaksi",
                                                tint = CrimsonAlert
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    state: UiState<List<User>>,
    searchQuery: String,
    onSearchChanged: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (User) -> Unit,
    onDelete: (Int) -> Unit,
    onRetry: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf<User?>(null) }
    confirmDelete?.let { u ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Hapus Anggota?") },
            text = { Text("Akun ${u.namaLengkap} (${u.nimNidn}) akan dihapus dari sistem.") },
            confirmButton = {
                Button(onClick = { onDelete(u.idUser); confirmDelete = null }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Batal") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AdminSearchAndAddBar(
            query = searchQuery,
            placeholder = "Cari NIM/NIDN atau nama...",
            addButtonLabel = "Tambah",
            onQueryChange = onSearchChanged,
            onAddClick = onAdd,
            searchTag = "admin_user_search",
            addTag = "admin_add_user_button"
        )
        when (state) {
            is UiState.Loading -> LoadingStateView()
            is UiState.Error -> ErrorStateView(state.message, onRetry)
            is UiState.Success -> {
                val list = state.data
                if (list.isEmpty()) {
                    EmptyStateView("Anggota Tidak Ditemukan", "Tambahkan anggota atau sesuaikan pencarian.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.idUser }) { user ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Group,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(user.namaLengkap, style = MaterialTheme.typography.titleSmall)
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (user.isActive) EmeraldContainer else MaterialTheme.colorScheme.surfaceVariant
                                            ) {
                                                Text(
                                                    text = "${user.role.name} • ${if (user.isActive) "Aktif" else "Nonaktif"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (user.isActive) EmeraldAvailable else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${user.nimNidn} • ${user.email}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onEdit(user) }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit anggota")
                                    }
                                    IconButton(onClick = { confirmDelete = user }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus anggota", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFormDialog(
    editing: Category?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (CategoryWriteRequest) -> Unit
) {
    var nama by remember(editing) { mutableStateOf(editing?.namaKategori ?: "") }
    var kodeRak by remember(editing) { mutableStateOf(editing?.kodeRak ?: "") }
    var deskripsi by remember(editing) { mutableStateOf(editing?.deskripsi ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(if (editing == null) "Tambah Kategori & Rak" else "Edit Kategori") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it; error = null },
                    label = { Text("Nama Kategori *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("category_name_input")
                )
                OutlinedTextField(
                    value = kodeRak,
                    onValueChange = { kodeRak = it; error = null },
                    label = { Text("Kode Lokasi Rak * (mis. RAK-E01)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("category_rack_input")
                )
                OutlinedTextField(
                    value = deskripsi,
                    onValueChange = { deskripsi = it },
                    label = { Text("Deskripsi Kategori") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    if (nama.isBlank() || kodeRak.isBlank()) {
                        error = "Nama kategori dan kode rak wajib diisi."
                    } else {
                        onSubmit(CategoryWriteRequest(nama.trim(), kodeRak.trim(), deskripsi.trim()))
                    }
                },
                modifier = Modifier.testTag("save_category_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(enabled = !isBusy, onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun UserFormDialog(
    editing: User?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (UserWriteRequest) -> Unit
) {
    var nim by remember(editing) { mutableStateOf(editing?.nimNidn ?: "") }
    var nama by remember(editing) { mutableStateOf(editing?.namaLengkap ?: "") }
    var email by remember(editing) { mutableStateOf(editing?.email ?: "") }
    var password by remember(editing) { mutableStateOf("") }
    var role by remember(editing) { mutableStateOf(editing?.role ?: UserRole.USER) }
    var isActive by remember(editing) { mutableStateOf(editing?.isActive ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(if (editing == null) "Tambah Anggota Baru" else "Edit Data Anggota") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nim,
                    onValueChange = { nim = it; error = null },
                    label = { Text("NIM / NIDN *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it; error = null },
                    label = { Text("Nama Lengkap *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; error = null },
                    label = { Text("Email Kampus *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (editing == null) "Kata Sandi Awal *" else "Kata Sandi Baru (opsional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = role == UserRole.USER,
                        onClick = { role = UserRole.USER },
                        label = { Text("USER") }
                    )
                    FilterChip(
                        selected = role == UserRole.ADMIN,
                        onClick = { role = UserRole.ADMIN },
                        label = { Text("ADMIN") }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Status Akun Aktif", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    if (nim.isBlank() || nama.isBlank() || email.isBlank()) {
                        error = "NIM/NIDN, nama lengkap, dan email wajib diisi."
                    } else if (editing == null && password.length < 6) {
                        error = "Kata sandi awal minimal 6 karakter."
                    } else {
                        onSubmit(
                            UserWriteRequest(
                                nimNidn = nim.trim(),
                                namaLengkap = nama.trim(),
                                email = email.trim(),
                                password = password.takeIf { it.isNotBlank() },
                                role = role,
                                isActive = isActive
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_user_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(enabled = !isBusy, onClick = onDismiss) { Text("Batal") }
        }
    )
}
