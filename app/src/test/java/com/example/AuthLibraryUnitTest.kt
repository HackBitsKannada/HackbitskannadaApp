package com.example

import com.example.data.local.AuthSessionStore
import com.example.data.local.PersistedAuthSession
import com.example.data.remote.AdminResourcePublishPatchDto
import com.example.data.remote.AdminResourceWriteDto
import com.example.data.remote.AuthRefreshRequestDto
import com.example.data.remote.AuthSessionResponseDto
import com.example.data.remote.AuthSignInRequestDto
import com.example.data.remote.AuthSignUpRequestDto
import com.example.data.remote.AuthUserDto
import com.example.data.remote.BookmarkDto
import com.example.data.remote.BookmarkInsertDto
import com.example.data.remote.CategoryDto
import com.example.data.remote.NetworkStatusProvider
import com.example.data.remote.ProfileDto
import com.example.data.remote.ProfileUpsertDto
import com.example.data.remote.ResourceDto
import com.example.data.remote.SupabaseAuthApi
import com.example.data.remote.SupabaseClientBundle
import com.example.data.remote.SupabaseConfig
import com.example.data.remote.SupabasePostgrestApi
import com.example.data.repositories.SupabaseAuthRepositoryImpl
import com.example.data.repositories.SupabaseBookmarkRepositoryImpl
import com.example.data.repositories.SupabaseProfileRepositoryImpl
import com.example.data.repositories.SupabaseResourceRepositoryImpl
import com.example.domain.models.AppLanguage
import com.example.domain.models.BackendFailure
import com.example.domain.models.LibrarySection
import com.example.domain.models.LibraryState
import com.example.domain.models.ResourceLoadState
import com.example.domain.models.ThemePreference
import com.example.domain.models.UserPreferences
import com.example.domain.repositories.LibraryRepository
import com.example.domain.repositories.UserPreferencesRepository
import com.example.presentation.viewmodels.AuthFormError
import com.example.presentation.viewmodels.LibraryViewModel
import com.example.presentation.viewmodels.ProfileEvent
import com.example.presentation.viewmodels.ProfileViewModel
import com.example.presentation.viewmodels.UiFeedbackEvent
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class AuthLibraryUnitTest {

    private val dispatcher = StandardTestDispatcher()
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `auth repository handles signup confirmation, validation, and friendly server error mapping`() = runTest(dispatcher) {
        val store = InMemorySessionStore()
        val fakeAuth = ControllableAuthApi()
        val bundle = SupabaseClientBundle(
            config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo"),
            authApi = fakeAuth,
            postgrestApi = null,
            storageApi = null,
            moshi = moshi,
        )
        val repo = SupabaseAuthRepositoryImpl(bundle, store, MutableNetwork(true)) { 1000L }

        // Client-side validation rejects malformed email and short password without API call
        val badEmail = repo.signUpWithEmail("invalid-email", "secret123", "Asha")
        assertTrue(badEmail.isFailure)
        assertTrue(badEmail.exceptionOrNull() is BackendFailure.Validation)
        assertEquals(0, fakeAuth.signUpCalls)

        val shortPwd = repo.signInWithEmail("asha@example.com", "123")
        assertTrue(shortPwd.isFailure)
        assertTrue(shortPwd.exceptionOrNull() is BackendFailure.Validation)
        assertEquals(0, fakeAuth.signInCalls)

        // Sign up when email confirmation is required -> returns notice, does not persist session
        fakeAuth.requireEmailConfirmation = true
        val confirmRes = repo.signUpWithEmail("asha@example.com", "secret123", "Asha")
        assertTrue(confirmRes.isSuccess)
        assertTrue(confirmRes.getOrThrow().emailConfirmationRequired)
        assertFalse(repo.observeSession().first().isAuthenticated)

        // Friendly error mapping for invalid credentials
        fakeAuth.signInErrorBody = """{"error_description":"Invalid login credentials"}"""
        val badCreds = repo.signInWithEmail("asha@example.com", "wrongpass")
        assertTrue(badCreds.isFailure)
        assertEquals("Incorrect email or password. Please try again.", badCreds.exceptionOrNull()?.message)
    }

    @Test
    fun `persistent session restores on app restart, refreshes expired token, and clears on revoked token`() = runTest(dispatcher) {
        val network = MutableNetwork(true)
        var nowSec = 1_000L

        // 1. Valid persisted session on cold start -> reused without hitting refresh endpoint
        val validStore = InMemorySessionStore(
            PersistedAuthSession(
                accessToken = "persisted_valid_token",
                refreshToken = "refresh_valid",
                userId = "user_a",
                email = "asha@example.com",
                expiresAtEpochSec = 5_000L,
            ),
        )
        val authApi = ControllableAuthApi()
        val bundle = SupabaseClientBundle(
            config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo"),
            authApi = authApi,
            postgrestApi = null,
            storageApi = null,
            moshi = moshi,
        )
        val repo1 = SupabaseAuthRepositoryImpl(bundle, validStore, network) { nowSec }
        val restored = repo1.refreshSessionIfNeeded()
        assertTrue(restored.isSuccess)
        assertEquals("user_a", restored.getOrNull()?.userId)
        assertEquals(0, authApi.refreshCalls)

        // 2. Expired persisted session while offline -> fails Offline without deleting persisted tokens
        nowSec = 5_100L
        network.online = false
        val offlineRefresh = repo1.refreshSessionIfNeeded()
        assertEquals(BackendFailure.Offline, offlineRefresh.exceptionOrNull())
        assertTrue(repo1.observeSession().first().isAuthenticated)

        // 3. Back online -> refreshes and persists updated tokens
        network.online = true
        val onlineRefresh = repo1.refreshSessionIfNeeded()
        assertTrue(onlineRefresh.isSuccess)
        assertEquals(1, authApi.refreshCalls)
        assertEquals("token_refreshed", validStore.authSessionFlow.first()?.accessToken)

        // 4. Revoked refresh token (HTTP 401) -> clears persisted session cleanly
        val revokedStore = InMemorySessionStore(
            PersistedAuthSession("old_token", "revoked_refresh", "user_a", "asha@example.com", 10L),
        )
        authApi.failRefreshWithUnauthorized = true
        val repo2 = SupabaseAuthRepositoryImpl(bundle, revokedStore, network) { nowSec }
        val revokedRes = repo2.refreshSessionIfNeeded()
        assertTrue(revokedRes.isFailure)
        assertFalse(repo2.observeSession().first().isAuthenticated)
    }

    @Test
    fun `profile viewmodel validates forms, loads editable profile, updates owned profile, and clears on logout`() = runTest(dispatcher) {
        val store = InMemorySessionStore()
        val network = MutableNetwork(true)
        val authApi = ControllableAuthApi()
        val postgrestApi = ScopedFakePostgrestApi()
        val bundle = SupabaseClientBundle(
            config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo"),
            authApi = authApi,
            postgrestApi = postgrestApi,
            storageApi = null,
            moshi = moshi,
        )
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val authRepo = SupabaseAuthRepositoryImpl(bundle, store, network) { 1000L }
        val profileRepo = SupabaseProfileRepositoryImpl(bundle, authRepo, network, scope)
        val bookmarkRepo = SupabaseBookmarkRepositoryImpl(bundle, authRepo, network, scope)

        val vm = ProfileViewModel(
            isSupabaseConfigured = true,
            authRepository = authRepo,
            profileRepository = profileRepo,
            userPreferencesRepository = InMemoryPrefsRepo(),
            libraryRepository = FakeLibraryRepo(),
            bookmarkRepository = bookmarkRepo,
        )

        val collectJob = launch { vm.uiState.collect {} }
        val events = mutableListOf<ProfileEvent>()
        val eventJob = launch { vm.events.collect { events.add(it) } }
        advanceUntilIdle()

        // Validation catches blank fullName during signup without hitting API
        vm.signUp("asha@example.com", "secret123", "   ")
        advanceUntilIdle()
        assertEquals(AuthFormError.EmptyFullName, vm.uiState.value.authFormError)
        assertEquals(0, authApi.signUpCalls)

        // Valid login loads user_a profile and hides missing optional fields without inventing boilerplate
        vm.signIn("asha@example.com", "secret123")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.session.isAuthenticated)
        assertEquals("Asha Rao", vm.uiState.value.profile?.displayName)
        assertEquals("", vm.uiState.value.profile?.bioEn)
        assertEquals("", vm.uiState.value.profile?.roleLabelEn)
        assertTrue(events.contains(ProfileEvent.SignedIn))

        // Invalid handle with space is rejected
        vm.updateProfile("Asha Rao", "asha rao", "Systems learner", "")
        advanceUntilIdle()
        assertEquals(AuthFormError.HandleContainsSpaces, vm.uiState.value.authFormError)

        // Valid update writes to PostgREST profiles for user_a only
        vm.updateProfile("Asha K.", "ashak", "Kotlin engineer", "Kotlin ಇಂಜಿನಿಯರ್")
        advanceUntilIdle()
        assertNull(vm.uiState.value.authFormError)
        assertEquals("Asha K.", vm.uiState.value.profile?.displayName)
        assertEquals("@ashak", vm.uiState.value.profile?.handle)
        assertEquals("Kotlin engineer", vm.uiState.value.profile?.bioEn)
        assertTrue(events.contains(ProfileEvent.ProfileSaved))

        // Logout clears session, profile, and bookmarks
        vm.signOut()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.session.isAuthenticated)
        assertNull(vm.uiState.value.profile)
        assertEquals(0, vm.uiState.value.bookmarksCount)
        assertTrue(events.contains(ProfileEvent.SignedOut))

        collectJob.cancel()
        eventJob.cancel()
        scope.cancel()
    }

    @Test
    fun `bookmarks are strictly user-scoped and cleared on logout`() = runTest(dispatcher) {
        val store = InMemorySessionStore()
        val network = MutableNetwork(true)
        val authApi = ControllableAuthApi()
        val postgrestApi = ScopedFakePostgrestApi()
        val bundle = SupabaseClientBundle(
            config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo"),
            authApi = authApi,
            postgrestApi = postgrestApi,
            storageApi = null,
            moshi = moshi,
        )
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val authRepo = SupabaseAuthRepositoryImpl(bundle, store, network) { 1000L }
        val bookmarkRepo = SupabaseBookmarkRepositoryImpl(bundle, authRepo, network, scope)

        // Unauthenticated attempt returns AuthRequired
        val guestAttempt = bookmarkRepo.toggleBookmark("uuid-res-1")
        assertTrue(guestAttempt.isFailure)
        assertEquals(BackendFailure.AuthRequired, guestAttempt.exceptionOrNull())

        // User A signs in -> only sees User A bookmarks
        authApi.nextUserId = "user_a"
        authRepo.signInWithEmail("usera@example.com", "secret123")
        advanceUntilIdle()
        assertEquals(setOf("uuid-res-1"), bookmarkRepo.observeBookmarkedIds().first())

        // User A bookmarks uuid-res-2
        val addRes = bookmarkRepo.toggleBookmark("uuid-res-2")
        assertTrue(addRes.isSuccess)
        assertEquals(setOf("uuid-res-1", "uuid-res-2"), bookmarkRepo.observeBookmarkedIds().first())

        // Logout clears bookmarks
        authRepo.signOut()
        advanceUntilIdle()
        assertTrue(bookmarkRepo.observeBookmarkedIds().first().isEmpty())

        // User B signs in -> only sees User B's bookmarks (not User A's)
        authApi.nextUserId = "user_b"
        authRepo.signInWithEmail("userb@example.com", "secret123")
        advanceUntilIdle()
        assertEquals(setOf("uuid-res-3"), bookmarkRepo.observeBookmarkedIds().first())

        scope.cancel()
    }

    @Test
    fun `library viewmodel exposes unauthenticated, error retry, offline, populated localized bookmarks, and auth redirect event`() = runTest(dispatcher) {
        val store = InMemorySessionStore()
        val network = MutableNetwork(true)
        val authApi = ControllableAuthApi()
        val postgrestApi = ScopedFakePostgrestApi()
        val bundle = SupabaseClientBundle(
            config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo"),
            authApi = authApi,
            postgrestApi = postgrestApi,
            storageApi = null,
            moshi = moshi,
        )
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val authRepo = SupabaseAuthRepositoryImpl(bundle, store, network) { 1000L }
        val resRepo = SupabaseResourceRepositoryImpl(bundle, authRepo, network)
        val bookmarkRepo = SupabaseBookmarkRepositoryImpl(bundle, authRepo, network, scope)
        val libraryRepo = FakeLibraryRepo()

        val vm = LibraryViewModel(
            initialSection = LibrarySection.BOOKMARKS,
            contentRepository = resRepo,
            libraryRepository = libraryRepo,
            bookmarkRepository = bookmarkRepo,
            authRepository = authRepo,
        )

        val collectJob = launch { vm.uiState.collect {} }
        val feedbackEvents = mutableListOf<UiFeedbackEvent>()
        val eventJob = launch { vm.events.collect { feedbackEvents.add(it) } }
        advanceUntilIdle()

        // 1. Unauthenticated -> defaults to BOOKMARKS and prompts login on bookmark attempt
        assertEquals(LibrarySection.BOOKMARKS, vm.uiState.value.selectedSection)
        assertFalse(vm.uiState.value.isAuthenticated)
        vm.toggleBookmark("uuid-res-1")
        advanceUntilIdle()
        assertTrue(feedbackEvents.contains(UiFeedbackEvent.AuthRequiredForBookmarks))

        // 2. Authenticated + bookmark API error -> exposes bookmarkError, Retry recovers
        postgrestApi.failBookmarks = true
        authApi.nextUserId = "user_a"
        authRepo.signInWithEmail("usera@example.com", "secret123")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isAuthenticated)
        assertTrue(vm.uiState.value.bookmarkError != null)
        assertTrue(vm.uiState.value.bookmarks.isEmpty())

        postgrestApi.failBookmarks = false
        vm.refresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.bookmarkError)
        assertEquals(1, vm.uiState.value.bookmarks.size)
        val bookmarkedItem = vm.uiState.value.bookmarks.first()
        assertEquals("Kotlin Coroutines Field Guide", bookmarkedItem.localizedTitle(isKannada = false))
        assertEquals("Kotlin ಕೋರುಟೀನ್‌ಗಳ ಕೈಪಿಡಿ", bookmarkedItem.localizedTitle(isKannada = true))
        assertEquals("https://cdn.example.com/coroutines.jpg", bookmarkedItem.thumbnailUrl)

        // 3. Offline with cached bookmarks -> preserves cached bookmarks and flags offline
        network.online = false
        vm.refresh()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.bookmarks.size)
        assertTrue(vm.uiState.value.loadState is ResourceLoadState.Offline)

        // 4. Online removing bookmark updates Library list immediately
        network.online = true
        vm.toggleBookmark("uuid-res-1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.bookmarks.isEmpty())
        assertTrue(feedbackEvents.contains(UiFeedbackEvent.Unbookmarked))

        collectJob.cancel()
        eventJob.cancel()
        scope.cancel()
    }

    private class MutableNetwork(var online: Boolean) : NetworkStatusProvider {
        override fun isOnline(): Boolean = online
    }

    private class InMemorySessionStore(initial: PersistedAuthSession? = null) : AuthSessionStore {
        private val flow = MutableStateFlow(initial)
        override val authSessionFlow: Flow<PersistedAuthSession?> = flow
        override suspend fun saveAuthSession(session: PersistedAuthSession) {
            flow.value = session
        }

        override suspend fun clearAuthSession() {
            flow.value = null
        }
    }

    private class InMemoryPrefsRepo : UserPreferencesRepository {
        private val flow = MutableStateFlow(UserPreferences())
        private val profileFlow = MutableStateFlow(
            com.example.domain.models.UserProfile(
                id = "",
                displayName = "",
                handle = "",
                email = "",
                roleLabelEn = "",
                roleLabelKn = "",
                bioEn = "",
                bioKn = "",
            ),
        )
        override fun observePreferences(): Flow<UserPreferences> = flow
        override fun observeUserProfile(): Flow<com.example.domain.models.UserProfile> = profileFlow
        override suspend fun setLanguage(language: AppLanguage) {
            flow.update { it.copy(language = language) }
        }

        override suspend fun setTheme(theme: ThemePreference) {
            flow.update { it.copy(theme = theme) }
        }

        override suspend fun setNotifyNewReleases(enabled: Boolean) = Unit
        override suspend fun setNotifySecurityAdvisories(enabled: Boolean) = Unit
        override suspend fun setWifiOnlyDownloads(enabled: Boolean) = Unit
    }

    private class FakeLibraryRepo : LibraryRepository {
        private val state = MutableStateFlow(LibraryState())
        override fun observeLibraryState(): Flow<LibraryState> = state
        override suspend fun toggleBookmark(contentId: String): Boolean = false
        override suspend fun toggleSaved(contentId: String): Boolean = false
        override suspend fun markDownloaded(contentId: String) = Unit
        override suspend fun addToLibrary(contentId: String) = Unit
        override suspend fun recordHistory(contentId: String, progressPercent: Int) = Unit
        override suspend fun clearHistory() = Unit
    }

    private class ControllableAuthApi : SupabaseAuthApi {
        var nextUserId: String = "user_a"
        var requireEmailConfirmation: Boolean = false
        var signInErrorBody: String? = null
        var failRefreshWithUnauthorized: Boolean = false
        var signUpCalls: Int = 0
        var signInCalls: Int = 0
        var refreshCalls: Int = 0

        override suspend fun signUp(body: AuthSignUpRequestDto): Response<AuthSessionResponseDto> {
            signUpCalls++
            return if (requireEmailConfirmation) {
                Response.success(
                    AuthSessionResponseDto(
                        accessToken = null,
                        refreshToken = null,
                        user = AuthUserDto(id = nextUserId, email = body.email),
                    ),
                )
            } else {
                Response.success(
                    AuthSessionResponseDto(
                        accessToken = "token_${nextUserId}",
                        refreshToken = "refresh_${nextUserId}",
                        expiresAt = 4000L,
                        user = AuthUserDto(id = nextUserId, email = body.email),
                    ),
                )
            }
        }

        override suspend fun signInWithPassword(body: AuthSignInRequestDto): Response<AuthSessionResponseDto> {
            signInCalls++
            signInErrorBody?.let { err ->
                return Response.error(400, err.toResponseBody("application/json".toMediaType()))
            }
            return Response.success(
                AuthSessionResponseDto(
                    accessToken = "token_${nextUserId}",
                    refreshToken = "refresh_${nextUserId}",
                    expiresAt = 4000L,
                    user = AuthUserDto(id = nextUserId, email = body.email),
                ),
            )
        }

        override suspend fun refreshSession(body: AuthRefreshRequestDto): Response<AuthSessionResponseDto> {
            refreshCalls++
            if (failRefreshWithUnauthorized) {
                return Response.error(401, """{"message":"Invalid Refresh Token"}""".toResponseBody("application/json".toMediaType()))
            }
            return Response.success(
                AuthSessionResponseDto(
                    accessToken = "token_refreshed",
                    refreshToken = "refresh_2",
                    expiresAt = 9000L,
                    user = AuthUserDto(id = nextUserId, email = "${nextUserId}@example.com"),
                ),
            )
        }

        override suspend fun signOut(bearer: String): Response<Unit> = Response.success(Unit)
        override suspend fun getUser(bearer: String): Response<AuthUserDto> =
            Response.success(AuthUserDto(id = nextUserId, email = "${nextUserId}@example.com"))
        override suspend fun recoverPassword(
            redirectTo: String,
            body: com.example.data.remote.AuthRecoverRequestDto,
        ): Response<Unit> = Response.success(Unit)
    }

    private class ScopedFakePostgrestApi : SupabasePostgrestApi {
        var failBookmarks: Boolean = false

        private val profiles = mutableMapOf(
            "user_a" to ProfileDto(
                id = "user_a",
                displayName = "Asha Rao",
                handle = "",
                email = "asha@example.com",
            ),
            "user_b" to ProfileDto(
                id = "user_b",
                displayName = "Bharath",
                handle = "@bharath",
                email = "bharath@example.com",
            ),
        )

        private val bookmarks = mutableListOf(
            BookmarkDto("bm_a1", "user_a", "uuid-res-1"),
            BookmarkDto("bm_b1", "user_b", "uuid-res-3"),
        )

        private val resources = listOf(
            ResourceDto(
                id = "uuid-res-1",
                categoryId = 4L,
                contentType = "ebook",
                title = "Kotlin Coroutines Field Guide",
                titleEn = "Kotlin Coroutines Field Guide",
                titleKn = "Kotlin ಕೋರುಟೀನ್‌ಗಳ ಕೈಪಿಡಿ",
                thumbnailUrl = "https://cdn.example.com/coroutines.jpg",
                priceInr = 0.0,
                isPublished = true,
                createdAt = "2026-12-06T08:00:00Z",
            ),
            ResourceDto(
                id = "uuid-res-2",
                categoryId = 2L,
                contentType = "video",
                title = "Compose Modifiers",
                titleEn = "Compose Modifiers",
                titleKn = "Compose ಮಾರ್ಪಾಡುಗಳು",
                priceInr = 0.0,
                isPublished = true,
                createdAt = "2026-12-05T08:00:00Z",
            ),
            ResourceDto(
                id = "uuid-res-3",
                categoryId = 3L,
                contentType = "tool",
                title = "NetProbe CLI",
                titleEn = "NetProbe CLI",
                titleKn = "NetProbe CLI",
                priceInr = 0.0,
                isPublished = true,
                createdAt = "2026-12-04T08:00:00Z",
            ),
        )

        override suspend fun getPublishedCategories(
            select: String,
            isPublished: String,
            order: String,
        ): Response<List<CategoryDto>> = Response.success(emptyList())

        override suspend fun getPublishedResources(
            select: String,
            isPublished: String,
            order: String,
        ): Response<List<ResourceDto>> = Response.success(resources)

        override suspend fun getPublishedResourceById(
            select: String,
            idFilter: String,
            isPublished: String,
            limit: Int,
        ): Response<List<ResourceDto>> {
            val id = idFilter.removePrefix("eq.")
            return Response.success(resources.filter { it.id == id })
        }

        override suspend fun getProfile(
            bearer: String,
            select: String,
            idFilter: String,
            limit: Int,
        ): Response<List<ProfileDto>> {
            val expectedUid = bearer.removePrefix("Bearer token_")
            val queriedUid = idFilter.removePrefix("eq.")
            if (expectedUid != queriedUid) {
                return Response.success(emptyList())
            }
            return Response.success(listOfNotNull(profiles[queriedUid]))
        }

        override suspend fun upsertProfile(
            bearer: String,
            body: ProfileUpsertDto,
        ): Response<List<ProfileDto>> {
            val expectedUid = bearer.removePrefix("Bearer token_")
            if (expectedUid != body.id) {
                return Response.error(403, """{"message":"RLS policy violation"}""".toResponseBody("application/json".toMediaType()))
            }
            val saved = ProfileDto(
                id = body.id,
                displayName = body.displayName,
                handle = body.handle,
                email = body.email,
                bioEn = body.bioEn,
                bioKn = body.bioKn,
            )
            profiles[body.id] = saved
            return Response.success(listOf(saved))
        }

        override suspend fun getBookmarks(
            bearer: String,
            select: String,
            userIdFilter: String,
            order: String,
        ): Response<List<BookmarkDto>> {
            if (failBookmarks) {
                return Response.error(500, """{"message":"Bookmarks query failed"}""".toResponseBody("application/json".toMediaType()))
            }
            val expectedUid = bearer.removePrefix("Bearer token_")
            val queriedUid = userIdFilter.removePrefix("eq.")
            if (expectedUid != queriedUid) {
                return Response.success(emptyList())
            }
            return Response.success(bookmarks.filter { it.userId == queriedUid })
        }

        override suspend fun addBookmark(
            bearer: String,
            body: BookmarkInsertDto,
        ): Response<List<BookmarkDto>> {
            val expectedUid = bearer.removePrefix("Bearer token_")
            if (expectedUid != body.userId) {
                return Response.error(403, """{"message":"RLS policy violation"}""".toResponseBody("application/json".toMediaType()))
            }
            val dto = BookmarkDto("bm_${bookmarks.size + 1}", body.userId, body.resourceId)
            bookmarks.add(dto)
            return Response.success(listOf(dto))
        }

        override suspend fun removeBookmark(
            bearer: String,
            userIdFilter: String,
            resourceIdFilter: String,
        ): Response<Unit> {
            val expectedUid = bearer.removePrefix("Bearer token_")
            val uid = userIdFilter.removePrefix("eq.")
            val rid = resourceIdFilter.removePrefix("eq.")
            if (expectedUid != uid) {
                return Response.error(403, """{"message":"RLS policy violation"}""".toResponseBody("application/json".toMediaType()))
            }
            bookmarks.removeAll { it.userId == uid && it.resourceId == rid }
            return Response.success(Unit)
        }

        override suspend fun getAllResourcesForAdmin(
            bearer: String,
            select: String,
            order: String,
        ): Response<List<ResourceDto>> = Response.error(403, """{"message":"Admin only"}""".toResponseBody("application/json".toMediaType()))

        override suspend fun getAllCategoriesForAdmin(
            bearer: String,
            select: String,
            order: String,
        ): Response<List<CategoryDto>> = Response.error(403, """{"message":"Admin only"}""".toResponseBody("application/json".toMediaType()))

        override suspend fun createResource(
            bearer: String,
            body: AdminResourceWriteDto,
        ): Response<List<ResourceDto>> = Response.error(403, """{"message":"Admin only"}""".toResponseBody("application/json".toMediaType()))

        override suspend fun updateResource(
            bearer: String,
            idFilter: String,
            body: AdminResourceWriteDto,
        ): Response<List<ResourceDto>> = Response.error(403, """{"message":"Admin only"}""".toResponseBody("application/json".toMediaType()))

        override suspend fun setResourcePublished(
            bearer: String,
            idFilter: String,
            body: AdminResourcePublishPatchDto,
        ): Response<List<ResourceDto>> = Response.error(403, """{"message":"Admin only"}""".toResponseBody("application/json".toMediaType()))

        override suspend fun deleteResource(
            bearer: String,
            idFilter: String,
        ): Response<Unit> = Response.error(403, """{"message":"Admin only"}""".toResponseBody("application/json".toMediaType()))
    }
}
