package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ArchiveFileType
import com.example.data.model.LocalArchiveItem
import com.example.data.model.ServerMode
import com.example.data.model.UiState
import com.example.data.model.User
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.ServerConfigDialog
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer

@Composable
fun ProfileArchiveScreen(
    currentUser: User?,
    serverMode: ServerMode,
    customBaseUrl: String,
    archivesState: UiState<List<LocalArchiveItem>>,
    searchQuery: String,
    viewerItem: LocalArchiveItem?,
    pdfPagesState: UiState<List<Bitmap>>,
    onSearchChanged: (String) -> Unit,
    onRefreshArchives: () -> Unit,
    onOpenArchive: (LocalArchiveItem) -> Unit,
    onCloseViewer: () -> Unit,
    onUpdateArchive: (String, String, String, () -> Unit) -> Unit,
    onDeleteArchive: (String) -> Unit,
    onGetShareUri: (LocalArchiveItem) -> android.net.Uri,
    onUpdateSelfProfile: (User, String, String, () -> Unit) -> Unit,
    onSaveServerConfig: (ServerMode, String) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var showServerDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var editingArchive by remember { mutableStateOf<LocalArchiveItem?>(null) }
    var deletingArchive by remember { mutableStateOf<LocalArchiveItem?>(null) }

    if (showServerDialog) {
        ServerConfigDialog(
            currentMode = serverMode,
            currentCustomUrl = customBaseUrl,
            onDismiss = { showServerDialog = false },
            onSave = onSaveServerConfig
        )
    }

    if (showEditProfileDialog && currentUser != null) {
        EditSelfProfileDialog(
            user = currentUser,
            onDismiss = { showEditProfileDialog = false },
            onSubmit = { name, email ->
                onUpdateSelfProfile(currentUser, name, email) {
                    showEditProfileDialog = false
                }
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Keluar dari Akun?") },
            text = { Text("Token akses JWT akan dihapus dari perangkat dan Anda akan diarahkan ke layar login.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    modifier = Modifier.testTag("confirm_logout_button")
                ) {
                    Text("Keluar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Batal") }
            }
        )
    }

    editingArchive?.let { item ->
        EditArchiveDialog(
            item = item,
            onDismiss = { editingArchive = null },
            onSubmit = { newName, newNotes ->
                onUpdateArchive(item.id, newName, newNotes) {
                    editingArchive = null
                }
            }
        )
    }

    deletingArchive?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingArchive = null },
            title = { Text("Hapus File Lokal?") },
            text = { Text("Dokumen \"${item.fileName}\" akan dihapus permanen dari penyimpanan perangkat.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteArchive(item.id)
                        deletingArchive = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    modifier = Modifier.testTag("confirm_delete_archive_button")
                ) {
                    Text("Hapus File")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingArchive = null }) { Text("Batal") }
            }
        )
    }

    if (viewerItem != null) {
        PdfViewerDialog(
            item = viewerItem,
            pagesState = pdfPagesState,
            onDismiss = onCloseViewer,
            onShare = {
                val uri = onGetShareUri(viewerItem)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = viewerItem.mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Bagikan Dokumen PDF"))
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                val initials = currentUser?.namaLengkap
                                    ?.split(" ")
                                    ?.take(2)
                                    ?.mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                    ?.joinToString("") ?: "PK"
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentUser?.namaLengkap ?: "Pengguna",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${currentUser?.nimNidn ?: "-"} • ${currentUser?.email ?: "-"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "ROLE: ${currentUser?.role?.name ?: "USER"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { showEditProfileDialog = true },
                            modifier = Modifier.testTag("edit_self_profile_button")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit Profil")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showServerDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_server_config_button")
                        ) {
                            Icon(
                                Icons.Outlined.Dns,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (serverMode == ServerMode.SANDBOX) "Server Sandbox" else "Server Kustom",
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = { showLogoutConfirm = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrimsonContainer,
                                contentColor = CrimsonAlert
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("logout_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Keluar")
                        }
                    }
                }
            }
        }

        // Local File Storage Header & Search
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Arsip & Dokumen Lokal",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Bukti peminjaman PDF & cuplikan e-book tersimpan di perangkat",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefreshArchives,
                        modifier = Modifier.testTag("archives_refresh_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Muat ulang arsip lokal")
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChanged,
                    placeholder = { Text("Cari nama dokumen atau tanggal unduh...") },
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
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("archives_search_input")
                )
            }
        }

        when (archivesState) {
            is UiState.Loading -> {
                item { LoadingStateView("Membaca arsip file lokal...") }
            }

            is UiState.Error -> {
                item {
                    ErrorStateView(
                        message = archivesState.message,
                        onRetry = onRefreshArchives
                    )
                }
            }

            is UiState.Success -> {
                val items = archivesState.data
                if (items.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = "Belum Ada Dokumen Tersimpan",
                            subtitle = "Simpan bukti PDF dari tab Peminjaman atau unduh preview e-book dari Detail Buku.",
                            useArchiveIllustration = true
                        )
                    }
                } else {
                    items(items, key = { it.id }) { archive ->
                        LocalArchiveCard(
                            item = archive,
                            onOpen = { onOpenArchive(archive) },
                            onEdit = { editingArchive = archive },
                            onShare = {
                                val uri = onGetShareUri(archive)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = archive.mimeType
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(
                                    Intent.createChooser(shareIntent, "Bagikan Dokumen")
                                )
                            },
                            onDelete = { deletingArchive = archive }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalArchiveCard(
    item: LocalArchiveItem,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val sizeKb = (item.sizeBytes / 1024.0).coerceAtLeast(0.1)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("archive_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (item.type == ArchiveFileType.PDF_BUKTI) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (item.type == ArchiveFileType.PDF_BUKTI) {
                                Icons.Outlined.PictureAsPdf
                            } else {
                                Icons.Outlined.MenuBook
                            },
                            contentDescription = null,
                            tint = if (item.type == ArchiveFileType.PDF_BUKTI) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = String.format("%.1f KB • Diunduh %s", sizeKb, item.downloadedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (item.notes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_archive_${item.id}")
                ) {
                    Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buka PDF")
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_archive_${item.id}")
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Ubah nama atau catatan")
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("share_archive_${item.id}")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = "Bagikan file")
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_archive_${item.id}")
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus file", tint = CrimsonAlert)
                }
            }
        }
    }
}

@Composable
private fun EditArchiveDialog(
    item: LocalArchiveItem,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var fileName by remember(item) { mutableStateOf(item.fileName.removeSuffix(".pdf")) }
    var notes by remember(item) { mutableStateOf(item.notes) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Nama & Catatan Arsip") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it; error = null },
                    label = { Text("Nama File (tanpa .pdf) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("archive_rename_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Lokal") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("archive_notes_input")
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (fileName.isBlank()) {
                        error = "Nama dokumen tidak boleh kosong."
                    } else {
                        onSubmit(fileName.trim(), notes.trim())
                    }
                },
                modifier = Modifier.testTag("save_archive_edit_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun EditSelfProfileDialog(
    user: User,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var nama by remember(user) { mutableStateOf(user.namaLengkap) }
    var email by remember(user) { mutableStateOf(user.email) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Perbarui Profil Akun") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nama.trim().length < 3 || email.trim().isEmpty()) {
                        error = "Nama minimal 3 karakter dan email wajib diisi."
                    } else {
                        onSubmit(nama.trim(), email.trim())
                    }
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfViewerDialog(
    item: LocalArchiveItem,
    pagesState: UiState<List<Bitmap>>,
    onDismiss: () -> Unit,
    onShare: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                TopAppBar(
                    title = {
                        Text(
                            text = item.fileName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Tutup pembaca PDF")
                        }
                    },
                    actions = {
                        IconButton(onClick = onShare) {
                            Icon(Icons.Outlined.Share, contentDescription = "Bagikan PDF")
                        }
                    }
                )

                when (pagesState) {
                    is UiState.Loading -> LoadingStateView("Merender halaman dokumen PDF...")
                    is UiState.Error -> ErrorStateView(pagesState.message, onRetry = onDismiss)
                    is UiState.Success -> {
                        val pages = pagesState.data
                        if (pages.isEmpty()) {
                            EmptyStateView("Dokumen Kosong", "Tidak ada halaman yang dapat ditampilkan.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(pages.size) { index ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                                    ) {
                                        Image(
                                            bitmap = pages[index].asImageBitmap(),
                                            contentDescription = "Halaman PDF ${index + 1}",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier.fillMaxWidth()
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
