package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.AiStudyViewModel
import com.example.ai.GroundedSourceContext
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.BranchSelectionScreen
import com.example.ui.screens.CurriculumSelectionScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.EntryScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.GroupStudyGateScreen
import com.example.ui.screens.IntroScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PdfReaderScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StudentHomeScreen
import com.example.ui.screens.SubjectDetailsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.ITLearnTheme
import com.example.ui.theme.LiquidGlassBackground
import com.example.ui.theme.resolveIsDark
import com.example.viewmodel.MainViewModel

object Routes {
    const val SPLASH = "splash"
    const val INTRO = "intro"
    const val ENTRY = "entry"
    const val BRANCH_SELECT = "branch_select"
    const val CURRICULUM_SELECT = "curriculum_select"
    const val HOME = "home"
    const val SEARCH = "search"
    const val AI_ASSISTANT = "ai_assistant"
    const val DOWNLOADS = "downloads"
    const val GROUP_STUDY = "group_study"
    const val SUBJECT_DETAIL = "subject_detail/{subjectId}"
    const val PDF_READER = "pdf_reader/{contentId}/{page}"
    const val VIDEO_PLAYER = "video_player/{contentId}/{timestampMs}"
    const val NOTIFICATIONS = "notifications"
    const val SETTINGS = "settings"
    const val ADMIN_PORTAL = "admin_portal"

    fun subjectDetail(subjectId: String): String = "subject_detail/${Uri.encode(subjectId)}"
    fun pdfReader(contentId: String, page: Int = 1): String = "pdf_reader/${Uri.encode(contentId)}/$page"
    fun videoPlayer(contentId: String, timestampMs: Long = 0L): String = "video_player/${Uri.encode(contentId)}/$timestampMs"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val STUDENT_TABS = listOf(
    BottomTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    BottomTab(Routes.SEARCH, "Search", Icons.Filled.Search, Icons.Outlined.Search),
    BottomTab(Routes.AI_ASSISTANT, "AI Tutor", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    BottomTab(Routes.DOWNLOADS, "Offline", Icons.Filled.FolderOpen, Icons.Outlined.FolderOpen),
    BottomTab(Routes.GROUP_STUDY, "Group", Icons.Filled.Groups, Icons.Outlined.Groups),
)

@Composable
fun ITLearnApp(
    mainViewModel: MainViewModel = viewModel(),
    onThemeUpdated: (isDark: Boolean) -> Unit = {},
) {
    val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
    val isPrefsLoaded by mainViewModel.isPreferencesLoaded.collectAsStateWithLifecycle()
    val branches by mainViewModel.branches.collectAsStateWithLifecycle()
    val subjects by mainViewModel.allSubjects.collectAsStateWithLifecycle()
    val units by mainViewModel.allUnits.collectAsStateWithLifecycle()
    val cloudMaterials by mainViewModel.cloudMaterials.collectAsStateWithLifecycle()
    val downloads by mainViewModel.downloads.collectAsStateWithLifecycle()
    val notifications by mainViewModel.notifications.collectAsStateWithLifecycle()
    val searchChunks by mainViewModel.searchChunks.collectAsStateWithLifecycle()
    val searchQuery by mainViewModel.searchQuery.collectAsStateWithLifecycle()
    val searchFilters by mainViewModel.searchFilters.collectAsStateWithLifecycle()
    val searchResults by mainViewModel.searchResults.collectAsStateWithLifecycle()
    val syncState by mainViewModel.syncState.collectAsStateWithLifecycle()
    val statusMessage by mainViewModel.statusMessage.collectAsStateWithLifecycle()

    val aiViewModel: AiStudyViewModel = viewModel()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearStatusMessage()
        }
    }

    val showMainNav = currentRoute in STUDENT_TABS.map { it.route }
    val unreadCount = remember(notifications) { notifications.count { !it.isRead } }
    val resolvedIsDark = resolveIsDark(preferences.themeMode)

    SideEffect {
        onThemeUpdated(resolvedIsDark)
    }

    ITLearnTheme(themeMode = preferences.themeMode) {
        LiquidGlassBackground {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 600.dp

                val navBarColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val navRailColors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Scaffold(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    snackbarHost = {
                        SnackbarHost(snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                actionColor = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    bottomBar = {
                        if (showMainNav && !isWideScreen) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                                    .windowInsetsPadding(WindowInsets.navigationBars),
                            ) {
                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets(0, 0, 0, 0),
                                ) {
                                    STUDENT_TABS.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                navController.navigate(tab.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            colors = navBarColors,
                                            icon = {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (showMainNav && isWideScreen) {
                            Row(modifier = Modifier.fillMaxHeight()) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ) {
                                    STUDENT_TABS.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = {
                                                navController.navigate(tab.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            colors = navRailColors,
                                            icon = {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    maxLines = 1,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                }
                                VerticalDivider(
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = Routes.SPLASH,
                            ) {
                                composable(Routes.SPLASH) {
                                    SplashScreen(
                                        isReady = isPrefsLoaded,
                                        onFinished = {
                                            val next = when {
                                                !preferences.hasSeenIntro -> Routes.INTRO
                                                !preferences.selectedBranchCode.isNullOrBlank() &&
                                                    !preferences.selectedCurriculumCode.isNullOrBlank() -> Routes.HOME
                                                else -> Routes.ENTRY
                                            }
                                            navController.navigate(next) {
                                                popUpTo(Routes.SPLASH) { inclusive = true }
                                            }
                                        },
                                    )
                                }

                                composable(Routes.INTRO) {
                                    IntroScreen(
                                        onContinue = {
                                            mainViewModel.markIntroSeen()
                                            navController.navigate(Routes.ENTRY) {
                                                popUpTo(Routes.INTRO) { inclusive = true }
                                            }
                                        }
                                    )
                                }

                                composable(Routes.ENTRY) {
                                    EntryScreen(
                                        onEnterStudent = {
                                            if (!preferences.selectedBranchCode.isNullOrBlank() &&
                                                !preferences.selectedCurriculumCode.isNullOrBlank()
                                            ) {
                                                navController.navigate(Routes.HOME) {
                                                    popUpTo(Routes.ENTRY) { inclusive = true }
                                                }
                                            } else {
                                                navController.navigate(Routes.BRANCH_SELECT)
                                            }
                                        },
                                        onEnterAdmin = {
                                            navController.navigate(Routes.ADMIN_PORTAL)
                                        },
                                    )
                                }

                                composable(Routes.BRANCH_SELECT) {
                                    BranchSelectionScreen(
                                        branches = branches,
                                        selectedBranchCode = preferences.selectedBranchCode,
                                        onSelectBranch = { mainViewModel.selectBranch(it) },
                                        onContinue = { navController.navigate(Routes.CURRICULUM_SELECT) },
                                        onBack = if (navController.previousBackStackEntry != null) {
                                            { navController.popBackStack() }
                                        } else null,
                                    )
                                }

                                composable(Routes.CURRICULUM_SELECT) {
                                    CurriculumSelectionScreen(
                                        selectedCurriculumCode = preferences.selectedCurriculumCode,
                                        onSelectCurriculum = { mainViewModel.selectCurriculum(it) },
                                        onFinishSetup = {
                                            navController.navigate(Routes.HOME) {
                                                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                                            }
                                        },
                                        onBack = if (navController.previousBackStackEntry != null) {
                                            { navController.popBackStack() }
                                        } else null,
                                    )
                                }

                                composable(Routes.HOME) {
                                    StudentHomeScreen(
                                        preferences = preferences,
                                        subjects = subjects,
                                        downloads = downloads,
                                        unreadNotificationCount = unreadCount,
                                        syncState = syncState,
                                        onSelectSemester = { mainViewModel.selectSemester(it) },
                                        onOpenBranchSelector = { navController.navigate(Routes.BRANCH_SELECT) },
                                        onOpenCurriculumSelector = { navController.navigate(Routes.CURRICULUM_SELECT) },
                                        onOpenSubject = { subjId -> navController.navigate(Routes.subjectDetail(subjId)) },
                                        onOpenSearch = { navController.navigate(Routes.SEARCH) },
                                        onOpenAiAssistant = { navController.navigate(Routes.AI_ASSISTANT) },
                                        onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) },
                                        onOpenGroupStudy = { navController.navigate(Routes.GROUP_STUDY) },
                                        onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                        onRefreshCloud = { mainViewModel.refreshFromCloud() },
                                    )
                                }

                                composable(Routes.SEARCH) {
                                    GlobalSearchScreen(
                                        query = searchQuery,
                                        filters = searchFilters,
                                        recentSearches = preferences.recentSearches,
                                        branches = branches,
                                        results = searchResults,
                                        onQueryChange = { mainViewModel.updateSearchQuery(it) },
                                        onCommitQuery = { mainViewModel.commitSearchQuery(it) },
                                        onClearRecent = { mainViewModel.clearRecentSearches() },
                                        onUpdateFilters = { mainViewModel.updateSearchFilters(it) },
                                        onHitClicked = { hit ->
                                            when {
                                                hit.contentId != null && hit.timestampMs >= 0L ->
                                                    navController.navigate(Routes.videoPlayer(hit.contentId, hit.timestampMs))
                                                hit.contentId != null ->
                                                    navController.navigate(Routes.pdfReader(hit.contentId, hit.pageNumber.coerceAtLeast(1)))
                                                hit.subjectId != null ->
                                                    navController.navigate(Routes.subjectDetail(hit.subjectId))
                                            }
                                        },
                                    )
                                }

                                composable(Routes.AI_ASSISTANT) {
                                    AiAssistantScreen(
                                        aiViewModel = aiViewModel,
                                        branchCode = preferences.selectedBranchCode ?: "AI",
                                        curriculumCode = preferences.selectedCurriculumCode ?: "C-23",
                                        semester = preferences.selectedSemester,
                                        indexedChunks = searchChunks,
                                    )
                                }

                                composable(Routes.DOWNLOADS) {
                                    DownloadsScreen(
                                        downloads = downloads,
                                        branchCode = preferences.selectedBranchCode ?: "AI",
                                        curriculumCode = preferences.selectedCurriculumCode ?: "C-23",
                                        semester = preferences.selectedSemester,
                                        onOpenPdf = { contentId, page ->
                                            navController.navigate(Routes.pdfReader(contentId, page))
                                        },
                                        onDeleteDownload = { mainViewModel.deleteDownload(it) },
                                        onImportLocalPdf = { uri, subj, b, c, s, ct ->
                                            mainViewModel.importLocalPdf(uri, subj, b, c, s, ct)
                                        },
                                    )
                                }

                                composable(Routes.GROUP_STUDY) {
                                    GroupStudyGateScreen(
                                        branchCode = preferences.selectedBranchCode ?: "AI",
                                        curriculumCode = preferences.selectedCurriculumCode ?: "C-23",
                                        semester = preferences.selectedSemester,
                                        subjects = subjects,
                                    )
                                }

                                composable(
                                    route = Routes.SUBJECT_DETAIL,
                                    arguments = listOf(navArgument("subjectId") { type = NavType.StringType }),
                                ) { entry ->
                                    val subjId = Uri.decode(entry.arguments?.getString("subjectId").orEmpty())
                                    val subject = subjects.firstOrNull { it.id == subjId }
                                    val subjUnits = units.filter { it.subjectId == subjId }
                                    val subjMaterials = cloudMaterials.filter {
                                        it.subjectId == subjId || (subject != null && it.subjectCode.equals(subject.code, true))
                                    }
                                    SubjectDetailsScreen(
                                        subject = subject,
                                        units = subjUnits,
                                        materials = subjMaterials,
                                        downloads = downloads,
                                        onBack = { navController.popBackStack() },
                                        onOpenPdf = { cid, page -> navController.navigate(Routes.pdfReader(cid, page)) },
                                        onOpenVideo = { cid, ts -> navController.navigate(Routes.videoPlayer(cid, ts)) },
                                        onDownloadMaterial = { mainViewModel.downloadMaterial(it) },
                                        onAskAiForSubject = { subj ->
                                            aiViewModel.attachGroundedSource(
                                                GroundedSourceContext(
                                                    title = subj.name,
                                                    subjectCode = subj.code,
                                                    pageOrTimestamp = "${subj.curriculumCode} Sem ${subj.semester}",
                                                    excerpt = "Subject: ${subj.code} - ${subj.name} (${subj.branchCode}, ${subj.curriculumCode}, Semester ${subj.semester})",
                                                )
                                            )
                                            navController.navigate(Routes.AI_ASSISTANT)
                                        },
                                        onOpenDownloadsImport = { navController.navigate(Routes.DOWNLOADS) },
                                    )
                                }

                                composable(
                                    route = Routes.PDF_READER,
                                    arguments = listOf(
                                        navArgument("contentId") { type = NavType.StringType },
                                        navArgument("page") { type = NavType.IntType },
                                    ),
                                ) { entry ->
                                    val contentId = Uri.decode(entry.arguments?.getString("contentId").orEmpty())
                                    val page = entry.arguments?.getInt("page") ?: 1
                                    val mat = cloudMaterials.firstOrNull { it.id == contentId }
                                    PdfReaderScreen(
                                        contentId = contentId,
                                        initialPage = page,
                                        cloudMaterial = mat,
                                        academicRepository = mainViewModel.academicRepository,
                                        onBack = { navController.popBackStack() },
                                        onAskAiWithSource = { source ->
                                            aiViewModel.attachGroundedSource(source)
                                            navController.navigate(Routes.AI_ASSISTANT)
                                        },
                                    )
                                }

                                composable(
                                    route = Routes.VIDEO_PLAYER,
                                    arguments = listOf(
                                        navArgument("contentId") { type = NavType.StringType },
                                        navArgument("timestampMs") { type = NavType.LongType },
                                    ),
                                ) { entry ->
                                    val contentId = Uri.decode(entry.arguments?.getString("contentId").orEmpty())
                                    val ts = entry.arguments?.getLong("timestampMs") ?: 0L
                                    val mat = cloudMaterials.firstOrNull { it.id == contentId }
                                    VideoPlayerScreen(
                                        material = mat,
                                        initialTimestampMs = ts,
                                        onBack = { navController.popBackStack() },
                                    )
                                }

                                composable(Routes.NOTIFICATIONS) {
                                    NotificationsScreen(
                                        notifications = notifications,
                                        onBack = { navController.popBackStack() },
                                        onMarkRead = { mainViewModel.markNotificationRead(it) },
                                        onMarkAllRead = { mainViewModel.markAllNotificationsRead() },
                                    )
                                }

                                composable(Routes.SETTINGS) {
                                    SettingsScreen(
                                        preferences = preferences,
                                        onBack = { navController.popBackStack() },
                                        onSetThemeMode = { mainViewModel.setThemeMode(it) },
                                        onChangeBranch = { navController.navigate(Routes.BRANCH_SELECT) },
                                        onChangeCurriculum = { navController.navigate(Routes.CURRICULUM_SELECT) },
                                        onSaveBackendConfig = { u, k -> mainViewModel.saveBackendConfig(u, k) },
                                        onOpenAdminPortal = { navController.navigate(Routes.ADMIN_PORTAL) },
                                    )
                                }

                                composable(Routes.ADMIN_PORTAL) {
                                    AdminPortalScreen(
                                        branches = branches,
                                        subjects = subjects,
                                        onBack = { navController.popBackStack() },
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
