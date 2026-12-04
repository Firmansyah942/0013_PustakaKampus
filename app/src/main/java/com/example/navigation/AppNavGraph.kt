package com.example.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.di.AppContainer
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.BookDetailScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.LoansScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.ProfileArchiveScreen
import com.example.ui.screens.RegisterScreen
import com.example.ui.screens.SplashScreen
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.ArchiveViewModel
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.CatalogViewModel
import com.example.viewmodel.LoansViewModel

object AppRoutes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val MAIN = "main"
    const val BOOK_DETAIL = "book_detail/{bookId}"

    fun bookDetail(bookId: Int) = "book_detail/$bookId"
}

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    CATALOG("Katalog", Icons.Filled.LibraryBooks, Icons.Outlined.LibraryBooks, "nav_tab_catalog"),
    LOANS("Peminjaman", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_tab_loans"),
    ADMIN("Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_tab_admin"),
    PROFILE("Profil", Icons.Filled.FolderCopy, Icons.Outlined.FolderCopy, "nav_tab_profile")
}

@Composable
fun PustakaNavHost(appContainer: AppContainer) {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.Factory(appContainer.repository, appContainer.sessionManager)
    )
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()
    val serverMode by authViewModel.serverMode.collectAsStateWithLifecycle()
    val customBaseUrl by authViewModel.customBaseUrl.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = AppRoutes.SPLASH
    ) {
        composable(AppRoutes.SPLASH) {
            SplashScreen(
                destination = authUiState.splashDestination,
                onNavigateToLogin = {
                    navController.navigate(AppRoutes.LOGIN) {
                        popUpTo(AppRoutes.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToHome = {
                    navController.navigate(AppRoutes.MAIN) {
                        popUpTo(AppRoutes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(AppRoutes.LOGIN) {
            LoginScreen(
                uiState = authUiState,
                serverMode = serverMode,
                customBaseUrl = customBaseUrl,
                onLogin = { identifier, password ->
                    authViewModel.login(identifier, password) {
                        navController.navigate(AppRoutes.MAIN) {
                            popUpTo(AppRoutes.LOGIN) { inclusive = true }
                        }
                    }
                },
                onNavigateToRegister = {
                    authViewModel.clearErrors()
                    navController.navigate(AppRoutes.REGISTER)
                },
                onSaveServerConfig = { mode, url ->
                    authViewModel.updateServerConfig(mode, url)
                }
            )
        }

        composable(AppRoutes.REGISTER) {
            RegisterScreen(
                uiState = authUiState,
                onRegister = { nim, nama, email, pass, confirm, role ->
                    authViewModel.register(nim, nama, email, pass, confirm, role) {
                        navController.navigate(AppRoutes.MAIN) {
                            popUpTo(AppRoutes.LOGIN) { inclusive = true }
                        }
                    }
                },
                onBack = {
                    authViewModel.clearErrors()
                    navController.popBackStack()
                }
            )
        }

        composable(AppRoutes.MAIN) {
            val catalogViewModel: CatalogViewModel = viewModel(
                factory = CatalogViewModel.Factory(appContainer.repository, appContainer.archiveManager)
            )
            val loansViewModel: LoansViewModel = viewModel(
                factory = LoansViewModel.Factory(appContainer.repository, appContainer.archiveManager)
            )
            val adminViewModel: AdminViewModel = viewModel(
                factory = AdminViewModel.Factory(appContainer.repository)
            )
            val archiveViewModel: ArchiveViewModel = viewModel(
                factory = ArchiveViewModel.Factory(appContainer.archiveManager, appContainer.repository)
            )

            MainShellScreen(
                authViewModel = authViewModel,
                catalogViewModel = catalogViewModel,
                loansViewModel = loansViewModel,
                adminViewModel = adminViewModel,
                archiveViewModel = archiveViewModel,
                onOpenBookDetail = { bookId ->
                    navController.navigate(AppRoutes.bookDetail(bookId))
                },
                onLogoutNavigate = {
                    navController.navigate(AppRoutes.LOGIN) {
                        popUpTo(AppRoutes.MAIN) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = AppRoutes.BOOK_DETAIL,
            arguments = listOf(navArgument("bookId") { type = NavType.IntType })
        ) { backStackEntry ->
            val bookId = backStackEntry.arguments?.getInt("bookId") ?: return@composable
            val catalogViewModel: CatalogViewModel = viewModel(
                factory = CatalogViewModel.Factory(appContainer.repository, appContainer.archiveManager)
            )
            val bookDetailState by catalogViewModel.bookDetailState.collectAsStateWithLifecycle()
            val categoriesState by catalogViewModel.categoriesState.collectAsStateWithLifecycle()
            val isBusy by catalogViewModel.isBusy.collectAsStateWithLifecycle()
            val actionMessage by catalogViewModel.actionMessage.collectAsStateWithLifecycle()

            BookDetailScreen(
                bookId = bookId,
                currentUser = currentUser,
                bookDetailState = bookDetailState,
                categories = (categoriesState as? UiState.Success)?.data ?: emptyList(),
                isBusy = isBusy,
                actionMessage = actionMessage,
                onLoadBook = { catalogViewModel.loadBookDetail(it) },
                onBorrowBook = { id, durasi -> catalogViewModel.borrowBook(id, durasi) },
                onDownloadPreview = { catalogViewModel.downloadEbookPreview(it) },
                onUpdateBook = { id, req, done -> catalogViewModel.saveBook(id, req, done) },
                onDeleteBook = { id, done -> catalogViewModel.deleteBook(id, done) },
                onClearMessage = { catalogViewModel.clearMessage() },
                onBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun MainShellScreen(
    authViewModel: AuthViewModel,
    catalogViewModel: CatalogViewModel,
    loansViewModel: LoansViewModel,
    adminViewModel: AdminViewModel,
    archiveViewModel: ArchiveViewModel,
    onOpenBookDetail: (Int) -> Unit,
    onLogoutNavigate: () -> Unit
) {
    val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()
    val serverMode by authViewModel.serverMode.collectAsStateWithLifecycle()
    val customBaseUrl by authViewModel.customBaseUrl.collectAsStateWithLifecycle()

    val isAdmin = currentUser?.role == UserRole.ADMIN
    val visibleTabs = remember(isAdmin) {
        if (isAdmin) {
            listOf(MainTab.CATALOG, MainTab.LOANS, MainTab.ADMIN, MainTab.PROFILE)
        } else {
            listOf(MainTab.CATALOG, MainTab.LOANS, MainTab.PROFILE)
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.CATALOG) }
    if (!isAdmin && selectedTab == MainTab.ADMIN) {
        selectedTab = MainTab.CATALOG
    }

    val snackbarHostState = remember { SnackbarHostState() }

    val catalogMessage by catalogViewModel.actionMessage.collectAsStateWithLifecycle()
    val loansMessage by loansViewModel.actionMessage.collectAsStateWithLifecycle()
    val adminMessage by adminViewModel.actionMessage.collectAsStateWithLifecycle()
    val archiveMessage by archiveViewModel.actionMessage.collectAsStateWithLifecycle()

    LaunchedEffect(catalogMessage) {
        catalogMessage?.let {
            snackbarHostState.showSnackbar(it)
            catalogViewModel.clearMessage()
            archiveViewModel.loadArchives()
        }
    }
    LaunchedEffect(loansMessage) {
        loansMessage?.let {
            snackbarHostState.showSnackbar(it)
            loansViewModel.clearMessage()
            archiveViewModel.loadArchives()
            catalogViewModel.refreshCatalog()
        }
    }
    LaunchedEffect(adminMessage) {
        adminMessage?.let {
            snackbarHostState.showSnackbar(it)
            adminViewModel.clearMessage()
            catalogViewModel.refreshCatalog()
            loansViewModel.loadLoans()
        }
    }
    LaunchedEffect(archiveMessage) {
        archiveMessage?.let {
            snackbarHostState.showSnackbar(it)
            archiveViewModel.clearMessage()
        }
    }

    // Refresh relevant tab when navigated back from detail or switched
    LaunchedEffect(selectedTab) {
        when (selectedTab) {
            MainTab.CATALOG -> catalogViewModel.refreshCatalog()
            MainTab.LOANS -> loansViewModel.loadLoans()
            MainTab.ADMIN -> adminViewModel.refreshAll()
            MainTab.PROFILE -> archiveViewModel.loadArchives()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                when (selectedTab) {
                    MainTab.CATALOG -> {
                        val booksState by catalogViewModel.booksState.collectAsStateWithLifecycle()
                        val categoriesState by catalogViewModel.categoriesState.collectAsStateWithLifecycle()
                        val searchQuery by catalogViewModel.searchQuery.collectAsStateWithLifecycle()
                        val selectedCategoryId by catalogViewModel.selectedCategoryId.collectAsStateWithLifecycle()
                        val isBusy by catalogViewModel.isBusy.collectAsStateWithLifecycle()

                        CatalogScreen(
                            currentUser = currentUser,
                            booksState = booksState,
                            categoriesState = categoriesState,
                            searchQuery = searchQuery,
                            selectedCategoryId = selectedCategoryId,
                            isBusy = isBusy,
                            onSearchChanged = catalogViewModel::onSearchQueryChanged,
                            onCategorySelected = catalogViewModel::onCategorySelected,
                            onBookClick = onOpenBookDetail,
                            onRefresh = catalogViewModel::refreshCatalog,
                            onCreateBook = { req, done ->
                                catalogViewModel.saveBook(null, req, done)
                            }
                        )
                    }

                    MainTab.LOANS -> {
                        val loansState by loansViewModel.loansState.collectAsStateWithLifecycle()
                        val searchQuery by loansViewModel.searchQuery.collectAsStateWithLifecycle()
                        val statusFilter by loansViewModel.statusFilter.collectAsStateWithLifecycle()
                        val isBusy by loansViewModel.isBusy.collectAsStateWithLifecycle()

                        LoansScreen(
                            currentUser = currentUser,
                            loansState = loansState,
                            searchQuery = searchQuery,
                            statusFilter = statusFilter,
                            isBusy = isBusy,
                            onSearchChanged = loansViewModel::onSearchQueryChanged,
                            onStatusSelected = loansViewModel::onStatusFilterSelected,
                            onRefresh = loansViewModel::loadLoans,
                            onSaveReceiptPdf = { loan ->
                                loansViewModel.saveLoanReceiptPdf(loan, currentUser)
                            },
                            onReturnLoan = loansViewModel::returnLoan,
                            onDeleteLoan = loansViewModel::deleteLoan
                        )
                    }

                    MainTab.ADMIN -> {
                        val booksState by adminViewModel.booksState.collectAsStateWithLifecycle()
                        val categoriesState by adminViewModel.categoriesState.collectAsStateWithLifecycle()
                        val loansState by adminViewModel.loansState.collectAsStateWithLifecycle()
                        val usersState by adminViewModel.usersState.collectAsStateWithLifecycle()
                        val bookSearch by adminViewModel.bookSearch.collectAsStateWithLifecycle()
                        val categorySearch by adminViewModel.categorySearch.collectAsStateWithLifecycle()
                        val loanSearch by adminViewModel.loanSearch.collectAsStateWithLifecycle()
                        val userSearch by adminViewModel.userSearch.collectAsStateWithLifecycle()
                        val isBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()

                        AdminPanelScreen(
                            booksState = booksState,
                            categoriesState = categoriesState,
                            loansState = loansState,
                            usersState = usersState,
                            bookSearch = bookSearch,
                            categorySearch = categorySearch,
                            loanSearch = loanSearch,
                            userSearch = userSearch,
                            isBusy = isBusy,
                            onBookSearch = adminViewModel::onBookSearch,
                            onCategorySearch = adminViewModel::onCategorySearch,
                            onLoanSearch = adminViewModel::onLoanSearch,
                            onUserSearch = adminViewModel::onUserSearch,
                            onRefreshAll = adminViewModel::refreshAll,
                            onSaveBook = adminViewModel::saveBook,
                            onDeleteBook = adminViewModel::deleteBook,
                            onSaveCategory = adminViewModel::saveCategory,
                            onDeleteCategory = adminViewModel::deleteCategory,
                            onReturnLoan = adminViewModel::returnLoan,
                            onDeleteLoan = adminViewModel::deleteLoan,
                            onSaveUser = adminViewModel::saveUser,
                            onDeleteUser = adminViewModel::deleteUser
                        )
                    }

                    MainTab.PROFILE -> {
                        val archivesState by archiveViewModel.archivesState.collectAsStateWithLifecycle()
                        val searchQuery by archiveViewModel.searchQuery.collectAsStateWithLifecycle()
                        val viewerItem by archiveViewModel.viewerItem.collectAsStateWithLifecycle()
                        val pdfPagesState by archiveViewModel.pdfPagesState.collectAsStateWithLifecycle()

                        ProfileArchiveScreen(
                            currentUser = currentUser,
                            serverMode = serverMode,
                            customBaseUrl = customBaseUrl,
                            archivesState = archivesState,
                            searchQuery = searchQuery,
                            viewerItem = viewerItem,
                            pdfPagesState = pdfPagesState,
                            onSearchChanged = archiveViewModel::onSearchQueryChanged,
                            onRefreshArchives = archiveViewModel::loadArchives,
                            onOpenArchive = archiveViewModel::openArchive,
                            onCloseViewer = archiveViewModel::closeViewer,
                            onUpdateArchive = archiveViewModel::updateArchive,
                            onDeleteArchive = archiveViewModel::deleteArchive,
                            onGetShareUri = archiveViewModel::getShareUri,
                            onUpdateSelfProfile = archiveViewModel::updateSelfProfile,
                            onSaveServerConfig = authViewModel::updateServerConfig,
                            onLogout = { authViewModel.logout(onLogoutNavigate) }
                        )
                    }
                }
            }
        }
    }
}
