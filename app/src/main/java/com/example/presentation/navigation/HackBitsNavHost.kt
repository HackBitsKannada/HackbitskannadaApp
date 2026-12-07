package com.example.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.domain.repositories.AuthSessionState
import com.example.presentation.ui.components.HackBitsBottomBar
import com.example.presentation.ui.components.HackBitsNavigationRail
import com.example.presentation.ui.components.NotificationsBottomSheet
import com.example.presentation.ui.components.TopNavDestination
import com.example.presentation.ui.screens.AdminDashboardScreen
import com.example.presentation.ui.screens.AdminResourceEditorScreen
import com.example.presentation.ui.screens.CategoryListingScreen
import com.example.presentation.ui.screens.ContentDetailScreen
import com.example.presentation.ui.screens.ExploreScreen
import com.example.presentation.ui.screens.ForgotPasswordScreen
import com.example.presentation.ui.screens.HomeScreen
import com.example.presentation.ui.screens.LibraryScreen
import com.example.presentation.ui.screens.LoginScreen
import com.example.presentation.ui.screens.ProfileScreen
import com.example.presentation.ui.screens.RegisterScreen
import com.example.presentation.ui.screens.SettingsScreen
import com.example.presentation.viewmodels.AdminDashboardViewModel
import com.example.presentation.viewmodels.AdminResourceEditorViewModel
import com.example.presentation.viewmodels.AppSettingsViewModel
import com.example.presentation.viewmodels.AuthViewModel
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
    val authSession by container.authRepository.observeSession()
        .collectAsStateWithLifecycle(initialValue = AuthSessionState(isAuthenticated = false))
    val isKannada = preferences.language == AppLanguage.KANNADA

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var hasPlayedAuthIntro by rememberSaveable { mutableStateOf(false) }
    val signInActionLabel = stringResource(R.string.auth_action_signin)
    val msgSignedIn = stringResource(R.string.auth_msg_signed_in)
    val msgLearnerNotice = stringResource(R.string.auth_admin_role_learner_notice)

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
                navController.navigate(AppRoutes.login()) {
                    launchSingleTop = true
                }
            }
        }
    }

    fun handleAuthCompleted(isAdmin: Boolean, redirectToAdmin: Boolean) {
        val hasLoginInBackStack = runCatching {
            navController.getBackStackEntry(AppRoutes.LOGIN)
        }.isSuccess
        val authRootRoute = if (hasLoginInBackStack) AppRoutes.LOGIN else AppRoutes.REGISTER

        if (isAdmin) {
            showMessage(msgSignedIn)
            navController.navigate(AppRoutes.ADMIN_DASHBOARD) {
                popUpTo(authRootRoute) { inclusive = true }
                launchSingleTop = true
            }
        } else {
            if (redirectToAdmin) {
                showMessage(msgLearnerNotice)
            } else {
                showMessage(msgSignedIn)
            }
            navController.navigate(AppRoutes.HOME) {
                popUpTo(navController.graph.findStartDestination().id) {
                    inclusive = false
                }
                launchSingleTop = true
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
                        composable(
                            route = AppRoutes.HOME,
                            enterTransition = {
                                fadeIn(tween(260)) + scaleIn(initialScale = 0.98f, animationSpec = tween(260))
                            },
                            exitTransition = { fadeOut(tween(180)) },
                        ) {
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
                                onNavigateProfile = {
                                    navController.navigate(AppRoutes.login()) {
                                        launchSingleTop = true
                                    }
                                },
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
                                onOpenLogin = {
                                    navController.navigate(AppRoutes.login()) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenRegister = {
                                    navController.navigate(AppRoutes.register()) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenForgotPassword = {
                                    navController.navigate(AppRoutes.FORGOT_PASSWORD) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenAdminDashboard = {
                                    if (authSession.isAuthenticated) {
                                        navController.navigate(AppRoutes.ADMIN_DASHBOARD)
                                    } else {
                                        navController.navigate(AppRoutes.login(AppRoutes.ADMIN_REDIRECT)) {
                                            launchSingleTop = true
                                        }
                                    }
                                },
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

                        composable(
                            route = AppRoutes.LOGIN,
                            arguments = listOf(
                                navArgument(AppRoutes.LOGIN_REDIRECT_ARG) {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                            enterTransition = {
                                if (initialState.destination.route?.startsWith(AppRoutes.REGISTER_BASE) == true) {
                                    slideIntoContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Right,
                                        tween(320),
                                    ) + fadeIn(tween(280))
                                } else {
                                    fadeIn(tween(280)) + scaleIn(initialScale = 0.97f, animationSpec = tween(280))
                                }
                            },
                            exitTransition = {
                                if (targetState.destination.route?.startsWith(AppRoutes.REGISTER_BASE) == true ||
                                    targetState.destination.route == AppRoutes.FORGOT_PASSWORD
                                ) {
                                    slideOutOfContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Left,
                                        tween(300),
                                    ) + fadeOut(tween(220))
                                } else {
                                    fadeOut(tween(220))
                                }
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(320),
                                ) + fadeIn(tween(260))
                            },
                            popExitTransition = {
                                fadeOut(tween(220))
                            },
                        ) { backStackEntry ->
                            val redirectTo = backStackEntry.arguments?.getString(AppRoutes.LOGIN_REDIRECT_ARG)
                            val authViewModel: AuthViewModel = viewModel(
                                factory = AuthViewModel.Factory(
                                    isSupabaseConfigured = container.supabaseConfig.isConfigured,
                                    redirectToAdmin = redirectTo == AppRoutes.ADMIN_REDIRECT,
                                    authRepository = container.authRepository,
                                    profileRepository = container.profileRepository,
                                    bookmarkRepository = container.bookmarkRepository,
                                ),
                            )
                            LoginScreen(
                                viewModel = authViewModel,
                                isKannada = isKannada,
                                showIntro = !hasPlayedAuthIntro,
                                onIntroFinished = { hasPlayedAuthIntro = true },
                                onSelectLanguage = settingsViewModel::setLanguage,
                                onBack = { navController.popBackStack() },
                                onSignedIn = ::handleAuthCompleted,
                                onNavigateRegister = {
                                    hasPlayedAuthIntro = true
                                    navController.navigate(AppRoutes.register(redirectTo)) {
                                        launchSingleTop = true
                                    }
                                },
                                onNavigateForgotPassword = {
                                    hasPlayedAuthIntro = true
                                    navController.navigate(AppRoutes.FORGOT_PASSWORD) {
                                        launchSingleTop = true
                                    }
                                },
                                onShowMessage = ::showMessage,
                            )
                        }

                        composable(
                            route = AppRoutes.REGISTER,
                            arguments = listOf(
                                navArgument(AppRoutes.LOGIN_REDIRECT_ARG) {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(320),
                                ) + fadeIn(tween(280))
                            },
                            exitTransition = {
                                fadeOut(tween(220))
                            },
                            popEnterTransition = {
                                fadeIn(tween(240))
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(320),
                                ) + fadeOut(tween(240))
                            },
                        ) { backStackEntry ->
                            val redirectTo = backStackEntry.arguments?.getString(AppRoutes.LOGIN_REDIRECT_ARG)
                            val authViewModel: AuthViewModel = viewModel(
                                factory = AuthViewModel.Factory(
                                    isSupabaseConfigured = container.supabaseConfig.isConfigured,
                                    redirectToAdmin = redirectTo == AppRoutes.ADMIN_REDIRECT,
                                    authRepository = container.authRepository,
                                    profileRepository = container.profileRepository,
                                    bookmarkRepository = container.bookmarkRepository,
                                ),
                            )
                            RegisterScreen(
                                viewModel = authViewModel,
                                onBack = { navController.popBackStack() },
                                onSignedIn = ::handleAuthCompleted,
                                onNavigateLogin = {
                                    val popped = navController.popBackStack(AppRoutes.LOGIN, inclusive = false)
                                    if (!popped) {
                                        navController.navigate(AppRoutes.login(redirectTo)) {
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onShowMessage = ::showMessage,
                            )
                        }

                        composable(
                            route = AppRoutes.FORGOT_PASSWORD,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300),
                                ) + fadeIn(tween(260))
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300),
                                ) + fadeOut(tween(220))
                            },
                        ) {
                            val authViewModel: AuthViewModel = viewModel(
                                factory = AuthViewModel.Factory(
                                    isSupabaseConfigured = container.supabaseConfig.isConfigured,
                                    redirectToAdmin = false,
                                    authRepository = container.authRepository,
                                    profileRepository = container.profileRepository,
                                    bookmarkRepository = container.bookmarkRepository,
                                ),
                            )
                            ForgotPasswordScreen(
                                viewModel = authViewModel,
                                onBack = { navController.popBackStack() },
                                onShowMessage = ::showMessage,
                            )
                        }

                        composable(
                            route = AppRoutes.ADMIN_DASHBOARD,
                            enterTransition = {
                                fadeIn(tween(280)) + scaleIn(initialScale = 0.97f, animationSpec = tween(280))
                            },
                            exitTransition = { fadeOut(tween(200)) },
                        ) {
                            LaunchedEffect(authSession.isAuthenticated) {
                                if (!authSession.isAuthenticated) {
                                    navController.navigate(AppRoutes.login(AppRoutes.ADMIN_REDIRECT)) {
                                        popUpTo(AppRoutes.ADMIN_DASHBOARD) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            }
                            if (authSession.isAuthenticated) {
                                val adminDashboardViewModel: AdminDashboardViewModel = viewModel(
                                    factory = AdminDashboardViewModel.Factory(
                                        authRepository = container.authRepository,
                                        profileRepository = container.profileRepository,
                                        adminResourceRepository = container.adminResourceRepository,
                                        categoryRepository = container.categoryRepository,
                                    ),
                                )
                                AdminDashboardScreen(
                                    viewModel = adminDashboardViewModel,
                                    isKannada = isKannada,
                                    onBack = { navController.popBackStack() },
                                    onCreateResource = { navController.navigate(AppRoutes.adminEditor()) },
                                    onEditResource = { resourceId ->
                                        navController.navigate(AppRoutes.adminEditor(resourceId))
                                    },
                                    onShowMessage = ::showMessage,
                                )
                            }
                        }

                        composable(
                            route = AppRoutes.ADMIN_EDITOR,
                            arguments = listOf(
                                navArgument(AppRoutes.ADMIN_EDITOR_ARG) {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                        ) { backStackEntry ->
                            val resourceId = backStackEntry.arguments?.getString(AppRoutes.ADMIN_EDITOR_ARG)
                            val editorViewModel: AdminResourceEditorViewModel = viewModel(
                                factory = AdminResourceEditorViewModel.Factory(
                                    resourceId = resourceId,
                                    authRepository = container.authRepository,
                                    profileRepository = container.profileRepository,
                                    adminResourceRepository = container.adminResourceRepository,
                                    categoryRepository = container.categoryRepository,
                                ),
                            )
                            AdminResourceEditorScreen(
                                viewModel = editorViewModel,
                                isKannada = isKannada,
                                onBack = { navController.popBackStack() },
                                onSaved = { navController.popBackStack() },
                                onShowMessage = ::showMessage,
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
