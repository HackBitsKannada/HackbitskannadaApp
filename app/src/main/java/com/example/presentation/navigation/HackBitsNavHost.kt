package com.example.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.AppContainer
import com.example.domain.models.AppLanguage
import com.example.domain.models.ContentType
import com.example.domain.models.LibrarySection
import com.example.presentation.ui.components.HackBitsBottomBar
import com.example.presentation.ui.components.HackBitsNavigationRail
import com.example.presentation.ui.components.NotificationsBottomSheet
import com.example.presentation.ui.components.TopNavDestination
import com.example.presentation.ui.screens.CategoryListingScreen
import com.example.presentation.ui.screens.ContentDetailScreen
import com.example.presentation.ui.screens.ExploreScreen
import com.example.presentation.ui.screens.HomeScreen
import com.example.presentation.ui.screens.LibraryScreen
import com.example.presentation.ui.screens.ProfileScreen
import com.example.presentation.ui.screens.SettingsScreen
import com.example.presentation.viewmodels.AppSettingsViewModel
import com.example.presentation.viewmodels.CategoryViewModel
import com.example.presentation.viewmodels.DetailViewModel
import com.example.presentation.viewmodels.ExploreViewModel
import com.example.presentation.viewmodels.HomeViewModel
import com.example.presentation.viewmodels.LibraryViewModel
import com.example.presentation.viewmodels.ProfileViewModel
import kotlinx.coroutines.launch

@Composable
fun HackBitsNavHost(
    container: AppContainer,
    settingsViewModel: AppSettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val notifications by settingsViewModel.notifications.collectAsStateWithLifecycle()
    val unreadCount by settingsViewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val isKannada = preferences.language == AppLanguage.KANNADA

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showNotificationsSheet by remember { mutableStateOf(false) }
    val signInActionLabel = stringResource(R.string.auth_action_signin)

    LaunchedEffect(container) {
        container.authRepository.refreshSessionIfNeeded()
    }

    val showTopLevelChrome = currentRoute == AppRoutes.HOME ||
        currentRoute == AppRoutes.EXPLORE ||
        currentRoute == AppRoutes.PROFILE ||
        (currentRoute?.startsWith(AppRoutes.LIBRARY_BASE) == true)

    fun navigateTopLevel(destination: TopNavDestination) {
        val target = if (destination == TopNavDestination.LIBRARY) {
            AppRoutes.library(LibrarySection.BOOKMARKS)
        } else {
            destination.route
        }
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun showMessage(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun showAuthRequiredMessage(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = signInActionLabel,
            )
            if (result == SnackbarResult.ActionPerformed) {
                navigateTopLevel(TopNavDestination.PROFILE)
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showTopLevelChrome && !useNavigationRail) {
                    HackBitsBottomBar(
                        currentRoute = currentRoute,
                        onNavigate = ::navigateTopLevel,
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showTopLevelChrome && useNavigationRail) {
                    HackBitsNavigationRail(
                        currentRoute = currentRoute,
                        onNavigate = ::navigateTopLevel,
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.HOME,
                    ) {
                        composable(AppRoutes.HOME) {
                            val homeViewModel: HomeViewModel = viewModel(
                                factory = HomeViewModel.Factory(
                                    contentRepository = container.contentRepository,
                                    categoryRepository = container.categoryRepository,
                                    bookmarkRepository = container.bookmarkRepository,
                                    profileRepository = container.profileRepository,
                                    authRepository = container.authRepository,
                                ),
                            )
                            HomeScreen(
                                viewModel = homeViewModel,
                                isKannada = isKannada,
                                unreadNotificationCount = unreadCount,
                                onOpenNotifications = { showNotificationsSheet = true },
                                onOpenContent = { id -> navController.navigate(AppRoutes.detail(id)) },
                                onOpenCategory = { type -> navController.navigate(AppRoutes.category(type)) },
                                onShowMessage = ::showMessage,
                                onShowAuthRequired = ::showAuthRequiredMessage,
                            )
                        }

                        composable(AppRoutes.EXPLORE) {
                            val exploreViewModel: ExploreViewModel = viewModel(
                                factory = ExploreViewModel.Factory(
                                    contentRepository = container.contentRepository,
                                    categoryRepository = container.categoryRepository,
                                    libraryRepository = container.libraryRepository,
                                    bookmarkRepository = container.bookmarkRepository,
                                ),
                            )
                            ExploreScreen(
                                viewModel = exploreViewModel,
                                isKannada = isKannada,
                                onOpenCategory = { type -> navController.navigate(AppRoutes.category(type)) },
                                onOpenContent = { id -> navController.navigate(AppRoutes.detail(id)) },
                                onShowMessage = ::showMessage,
                                onShowAuthRequired = ::showAuthRequiredMessage,
                            )
                        }

                        composable(
                            route = AppRoutes.LIBRARY,
                            arguments = listOf(
                                navArgument("section") {
                                    type = NavType.StringType
                                    defaultValue = LibrarySection.BOOKMARKS.name
                                },
                            ),
                        ) { backStackEntry ->
                            val sectionArg = backStackEntry.arguments?.getString("section")
                            val initialSection = LibrarySection.entries.firstOrNull { it.name == sectionArg }
                                ?: LibrarySection.BOOKMARKS
                            val libraryViewModel: LibraryViewModel = viewModel(
                                factory = LibraryViewModel.Factory(
                                    initialSection = initialSection,
                                    contentRepository = container.contentRepository,
                                    libraryRepository = container.libraryRepository,
                                    bookmarkRepository = container.bookmarkRepository,
                                    authRepository = container.authRepository,
                                ),
                            )
                            LaunchedEffect(initialSection) {
                                libraryViewModel.selectSection(initialSection)
                            }
                            LibraryScreen(
                                viewModel = libraryViewModel,
                                isKannada = isKannada,
                                onOpenContent = { id -> navController.navigate(AppRoutes.detail(id)) },
                                onNavigateExplore = { navigateTopLevel(TopNavDestination.EXPLORE) },
                                onNavigateProfile = { navigateTopLevel(TopNavDestination.PROFILE) },
                                onShowMessage = ::showMessage,
                                onShowAuthRequired = ::showAuthRequiredMessage,
                            )
                        }

                        composable(AppRoutes.PROFILE) {
                            val profileViewModel: ProfileViewModel = viewModel(
                                factory = ProfileViewModel.Factory(
                                    isSupabaseConfigured = container.supabaseConfig.isConfigured,
                                    authRepository = container.authRepository,
                                    profileRepository = container.profileRepository,
                                    userPreferencesRepository = container.userPreferencesRepository,
                                    libraryRepository = container.libraryRepository,
                                    bookmarkRepository = container.bookmarkRepository,
                                ),
                            )
                            ProfileScreen(
                                viewModel = profileViewModel,
                                isKannada = isKannada,
                                onSelectLanguage = settingsViewModel::setLanguage,
                                onSelectTheme = settingsViewModel::setTheme,
                                onOpenBookmarks = {
                                    navController.navigate(AppRoutes.library(LibrarySection.BOOKMARKS)) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                    }
                                },
                                onOpenNotifications = { showNotificationsSheet = true },
                                onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                                onShowMessage = ::showMessage,
                            )
                        }

                        composable(
                            route = AppRoutes.CATEGORY,
                            arguments = listOf(
                                navArgument("type") { type = NavType.StringType },
                            ),
                        ) { backStackEntry ->
                            val typeArg = backStackEntry.arguments?.getString("type")
                            val contentType = ContentType.entries.firstOrNull { it.name == typeArg }
                                ?: ContentType.VIDEO
                            val categoryViewModel: CategoryViewModel = viewModel(
                                factory = CategoryViewModel.Factory(
                                    category = contentType,
                                    contentRepository = container.contentRepository,
                                    libraryRepository = container.libraryRepository,
                                    bookmarkRepository = container.bookmarkRepository,
                                ),
                            )
                            CategoryListingScreen(
                                viewModel = categoryViewModel,
                                isKannada = isKannada,
                                onBack = { navController.popBackStack() },
                                onOpenContent = { id -> navController.navigate(AppRoutes.detail(id)) },
                                onShowMessage = ::showMessage,
                                onShowAuthRequired = ::showAuthRequiredMessage,
                            )
                        }

                        composable(
                            route = AppRoutes.DETAIL,
                            arguments = listOf(
                                navArgument(AppRoutes.DETAIL_CONTENT_ID_ARG) { type = NavType.StringType },
                            ),
                        ) { backStackEntry ->
                            val contentId = backStackEntry.arguments?.getString(AppRoutes.DETAIL_CONTENT_ID_ARG).orEmpty()
                            val detailViewModel: DetailViewModel = viewModel(
                                factory = DetailViewModel.Factory(
                                    contentId = contentId,
                                    contentRepository = container.contentRepository,
                                    libraryRepository = container.libraryRepository,
                                    bookmarkRepository = container.bookmarkRepository,
                                    categoryRepository = container.categoryRepository,
                                ),
                            )
                            ContentDetailScreen(
                                viewModel = detailViewModel,
                                isKannada = isKannada,
                                onBack = { navController.popBackStack() },
                                onShowMessage = ::showMessage,
                                onShowAuthRequired = ::showAuthRequiredMessage,
                            )
                        }

                        composable(AppRoutes.SETTINGS) {
                            SettingsScreen(
                                viewModel = settingsViewModel,
                                isSupabaseConfigured = container.supabaseConfig.isConfigured,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        NotificationsBottomSheet(
            notifications = notifications,
            isKannada = isKannada,
            onMarkAllRead = settingsViewModel::markAllNotificationsRead,
            onOpenNotification = { notif ->
                showNotificationsSheet = false
                notif.targetContentId?.let { id ->
                    navController.navigate(AppRoutes.detail(id))
                }
            },
            onDismiss = { showNotificationsSheet = false },
        )
    }
}
