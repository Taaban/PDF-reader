package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AppContainer
import com.example.data.local.AppThemeMode
import com.example.ui.components.StudyPlanSheet
import com.example.ui.screens.BookDetailScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.ReaderViewModel
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.FolioTheme
import com.example.ui.viewmodel.FolioMainViewModel

private object Routes {
    const val TODAY = "today"
    const val LIBRARY = "library"
    const val PROGRESS = "progress"
    const val SETTINGS = "settings"
    const val BOOK_DETAIL = "book/{bookId}"
    const val READER = "reader/{bookId}/{startPage}?sessionId={sessionId}"

    fun bookDetail(bookId: Long) = "book/$bookId"
    fun reader(bookId: Long, startPage: Int, sessionId: Long = -1L) =
        "reader/$bookId/$startPage?sessionId=$sessionId"
}

private data class TopDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topDestinations = listOf(
    TopDestination(Routes.TODAY, "Today", Icons.Filled.Today, Icons.Outlined.Today),
    TopDestination(Routes.LIBRARY, "Library", Icons.Filled.LibraryBooks, Icons.Outlined.LibraryBooks),
    TopDestination(Routes.PROGRESS, "Progress", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    TopDestination(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun FolioApp(container: AppContainer) {
    val mainViewModel: FolioMainViewModel = viewModel(
        factory = FolioMainViewModel.provideFactory(
            repository = container.repository,
            preferencesRepository = container.preferencesRepository
        )
    )
    val state by mainViewModel.uiState.collectAsStateWithLifecycle()
    val pendingImport by mainViewModel.pendingImport.collectAsStateWithLifecycle()
    val lastCreatedBookId by mainViewModel.lastCreatedBookId.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showChrome = currentRoute in topDestinations.map { it.route }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            mainViewModel.importPdfFromUri(context, uri)
        }
    }

    LaunchedEffect(state.errorMessage) {
        val msg = state.errorMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearError()
        }
    }

    LaunchedEffect(lastCreatedBookId) {
        val newId = lastCreatedBookId
        if (newId != null) {
            mainViewModel.consumeCreatedBookId()
            navController.navigate(Routes.bookDetail(newId))
        }
    }

    FolioTheme(themeMode = state.preferences.themeMode) {
        val isDark = FolioTheme.extendedColors.isDark
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showChrome && !useRail) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.96f),
                                shadowElevation = if (isDark) 2.dp else 10.dp,
                                border = BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline),
                                modifier = Modifier
                                    .widthIn(max = 460.dp)
                                    .fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    topDestinations.forEach { dest ->
                                        val selected = currentRoute == dest.route
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(
                                                    if (selected) MaterialTheme.colorScheme.primary
                                                    else Color.Transparent
                                                )
                                                .clickable {
                                                    if (currentRoute != dest.route) {
                                                        navController.navigate(dest.route) {
                                                            popUpTo(Routes.TODAY) { saveState = true }
                                                            launchSingleTop = true
                                                            restoreState = true
                                                        }
                                                    }
                                                }
                                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                                .testTag("nav_${dest.route}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label,
                                                    modifier = Modifier.size(20.dp),
                                                    tint = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = dest.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (showChrome) innerPadding else androidx.compose.foundation.layout.PaddingValues(0.dp))
                ) {
                    if (showChrome && useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Spacer(modifier = Modifier.weight(0.2f))
                            topDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (currentRoute != dest.route) {
                                            navController.navigate(dest.route) {
                                                popUpTo(Routes.TODAY) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.TODAY,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(Routes.TODAY) {
                            TodayScreen(
                                state = state,
                                onImportPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                onLoadSample = { mainViewModel.loadSampleStudyGuide(context) },
                                onOpenReader = { bookId, startPage, sessionId ->
                                    navController.navigate(Routes.reader(bookId, startPage, sessionId))
                                },
                                onOpenBookDetail = { bookId ->
                                    navController.navigate(Routes.bookDetail(bookId))
                                },
                                onToggleSessionDone = { item ->
                                    mainViewModel.toggleSessionDone(item.session)
                                },
                                onQuickToggleTheme = {
                                    val next = when (state.preferences.themeMode) {
                                        AppThemeMode.LIGHT -> AppThemeMode.DARK
                                        AppThemeMode.DARK -> AppThemeMode.LIGHT
                                        AppThemeMode.MONO_LIGHT -> AppThemeMode.MONO_DARK
                                        AppThemeMode.MONO_DARK -> AppThemeMode.MONO_LIGHT
                                        AppThemeMode.SYSTEM -> if (isDark) AppThemeMode.MONO_LIGHT else AppThemeMode.MONO_DARK
                                    }
                                    mainViewModel.setThemeMode(next)
                                }
                            )
                        }

                        composable(Routes.LIBRARY) {
                            LibraryScreen(
                                state = state,
                                onImportPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                onLoadSample = { mainViewModel.loadSampleStudyGuide(context) },
                                onOpenBookDetail = { bookId ->
                                    navController.navigate(Routes.bookDetail(bookId))
                                },
                                onOpenReader = { bookId, page ->
                                    navController.navigate(Routes.reader(bookId, page))
                                }
                            )
                        }

                        composable(Routes.PROGRESS) {
                            ProgressScreen(
                                state = state,
                                onOpenBookDetail = { bookId ->
                                    navController.navigate(Routes.bookDetail(bookId))
                                }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                state = state,
                                onThemeModeChanged = mainViewModel::setThemeMode,
                                onDefaultReaderModeChanged = mainViewModel::setDefaultReaderMode,
                                onColorFilterChanged = mainViewModel::setPageColorFilter,
                                onVerticalScrollChanged = mainViewModel::setContinuousVertical,
                                onDailyGoalChanged = mainViewModel::setDailyPageGoal,
                                onReflowFontChanged = mainViewModel::setReflowFont,
                                onReflowFontSizeChanged = mainViewModel::setReflowFontSize,
                                onReflowLineHeightChanged = mainViewModel::setReflowLineHeight,
                                onReflowMarginChanged = mainViewModel::setReflowMarginWidth
                            )
                        }

                        composable(
                            route = Routes.BOOK_DETAIL,
                            arguments = listOf(navArgument("bookId") { type = NavType.LongType })
                        ) { entry ->
                            val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                            BookDetailScreen(
                                bookId = bookId,
                                viewModel = mainViewModel,
                                onBack = { navController.popBackStack() },
                                onOpenReader = { id, startPage, sessionId ->
                                    navController.navigate(Routes.reader(id, startPage, sessionId))
                                }
                            )
                        }

                        composable(
                            route = Routes.READER,
                            arguments = listOf(
                                navArgument("bookId") { type = NavType.LongType },
                                navArgument("startPage") { type = NavType.IntType },
                                navArgument("sessionId") {
                                    type = NavType.LongType
                                    defaultValue = -1L
                                }
                            )
                        ) { entry ->
                            val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                            val startPage = entry.arguments?.getInt("startPage") ?: 1
                            val sessionId = entry.arguments?.getLong("sessionId") ?: -1L
                            val readerViewModel: ReaderViewModel = viewModel(
                                key = "reader_${bookId}_${startPage}_$sessionId",
                                factory = ReaderViewModel.provideFactory(
                                    bookId = bookId,
                                    startPageOverride = startPage,
                                    sessionIdOverride = sessionId,
                                    repository = container.repository,
                                    preferencesRepository = container.preferencesRepository
                                )
                            )
                            ReaderScreen(
                                viewModel = readerViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }

            // Study Plan Setup Sheet when importing a PDF or loading sample study guide
            pendingImport?.let { pending ->
                StudyPlanSheet(
                    initialTitle = pending.title,
                    totalPages = pending.totalPages,
                    startPage = 1,
                    heading = "Plan daily sessions",
                    confirmLabel = "Create study plan",
                    onDismiss = mainViewModel::dismissPendingImport,
                    onConfirm = mainViewModel::confirmPendingImport
                )
            }
        }
    }
}
