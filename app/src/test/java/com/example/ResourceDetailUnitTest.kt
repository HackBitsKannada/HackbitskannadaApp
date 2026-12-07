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
import com.example.data.remote.toDomain
import com.example.data.repositories.SupabaseAuthRepositoryImpl
import com.example.data.repositories.SupabaseBookmarkRepositoryImpl
import com.example.data.repositories.SupabaseCategoryRepositoryImpl
import com.example.data.repositories.SupabaseResourceRepositoryImpl
import com.example.domain.models.ContentLanguage
import com.example.domain.models.ContentType
import com.example.domain.models.DifficultyLevel
import com.example.domain.models.LibraryState
import com.example.domain.repositories.LibraryRepository
import com.example.presentation.navigation.AppRoutes
import com.example.presentation.viewmodels.DetailViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
class ResourceDetailUnitTest {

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
    fun `appRoutes builds and parses resource UUID detail navigation routes`() {
        val uuid = "6754f3e2-5831-4ab5-870d-4de957916ac9"
        val route = AppRoutes.detail("  $uuid  ")

        assertEquals("detail/{contentId}", AppRoutes.DETAIL)
        assertEquals("detail/$uuid", route)
        assertEquals(uuid, AppRoutes.extractDetailContentId(route))
        assertNull(AppRoutes.extractDetailContentId(AppRoutes.DETAIL))
        assertNull(AppRoutes.extractDetailContentId(AppRoutes.HOME))
        assertNull(AppRoutes.extractDetailContentId("detail/   "))
    }

    @Test
    fun `resource dto hides missing optional fields instead of inventing metadata`() {
        val config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo")
        val minimalDto = ResourceDto(
            id = "6754f3e2-5831-4ab5-870d-4de957916ac9",
            categoryId = 2L,
            contentType = "video",
            title = "Android Development Basics",
            titleEn = "Android Development Basics",
            titleKn = "ಆಂಡ್ರಾಯ್ಡ್ ಅಭಿವೃದ್ಧಿಯ ಮೂಲಭೂತಗಳು",
            priceInr = 0.0,
            thumbnailUrl = null,
            isPublished = true,
            createdAt = "2026-12-06T06:07:47.881157+00:00",
        )

        val item = minimalDto.toDomain(config)
        assertEquals("6754f3e2-5831-4ab5-870d-4de957916ac9", item.id)
        assertEquals(ContentType.VIDEO, item.type)
        assertTrue(item.isFree)
        assertNull(item.track)
        assertNull(item.level)
        assertNull(item.language)
        assertNull(item.thumbnailUrl)
        assertEquals("", item.author)
        assertEquals("", item.subtitleEn)
        assertEquals("", item.subtitleKn)
        assertEquals("", item.summaryEn)
        assertEquals("", item.descriptionEn)
        assertEquals("", item.externalUrl)
        assertEquals("", item.metricLabel)
        assertEquals("", item.formatLabel)
        assertTrue(item.highlightsEn.isEmpty())
        assertTrue(item.highlightsKn.isEmpty())
        assertTrue(item.tags.isEmpty())
        assertEquals("06 Dec 2026", item.publishedDate)
    }

    @Test
    fun `detail viewmodel loads supabase resource by uuid, matches category, and localizes fields`() = runTest(dispatcher) {
        val uuid = "6754f3e2-5831-4ab5-870d-4de957916ac9"
        val config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo")
        val api = DetailFakePostgrestApi(
            resourcesById = mapOf(
                uuid to ResourceDto(
                    id = uuid,
                    categoryId = 2L,
                    contentType = "video",
                    techTrack = "ANDROID",
                    difficultyLevel = "BEGINNER",
                    contentLanguage = "BILINGUAL",
                    title = "Android Development Basics",
                    titleEn = "Android Development Basics",
                    titleKn = "ಆಂಡ್ರಾಯ್ಡ್ ಅಭಿವೃದ್ಧಿಯ ಮೂಲಭೂತಗಳು",
                    subtitleEn = "Foundations in Kotlin & Compose",
                    subtitleKn = "Kotlin ಮತ್ತು Compose ಮೂಲಭೂತಗಳು",
                    summaryEn = "Learn layouts, state, and navigation in Jetpack Compose.",
                    summaryKn = "Jetpack Compose ನಲ್ಲಿ ಲೇಔಟ್ ಮತ್ತು ನ್ಯಾವಿಗೇಷನ್ ಕಲಿಯಿರಿ.",
                    descriptionEn = "Detailed step-by-step walkthrough for beginners.",
                    descriptionKn = "ಆರಂಭಿಕರಿಗಾಗಿ ಹಂತ-ಹಂತದ ವಿವರವಾದ ಪಾಠ.",
                    highlightsEn = listOf("Compose Layouts", "StateFlow MVVM"),
                    highlightsKn = listOf("Compose ಲೇಔಟ್‌ಗಳು", "StateFlow MVVM"),
                    author = "HackBitsKannada Editorial",
                    publishedDate = "2026-12-06T06:07:47.881157+00:00",
                    priceInr = 0.0,
                    isPublished = true,
                ),
            ),
        )

        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val bundle = SupabaseClientBundle(config, StubAuthApi(), api, null, moshi)
        val network = MutableNetworkStatus(true)
        val authRepo = SupabaseAuthRepositoryImpl(bundle, InMemoryAuthStore(), network) { 1000L }
        val resRepo = SupabaseResourceRepositoryImpl(bundle, authRepo, network)
        val catRepo = SupabaseCategoryRepositoryImpl(bundle, network)
        val bookmarkRepo = SupabaseBookmarkRepositoryImpl(bundle, authRepo, network, scope)
        val libRepo = FakeLibraryRepository()

        val viewModel = DetailViewModel(
            contentId = uuid,
            contentRepository = resRepo,
            libraryRepository = libRepo,
            bookmarkRepository = bookmarkRepo,
            categoryRepository = catRepo,
        )

        val job = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isNotFound)
        assertNull(state.errorMessage)
        assertEquals(uuid, state.item?.id)
        assertTrue(state.item?.isFree == true)
        assertEquals("06 Dec 2026", state.item?.publishedDate)
        assertEquals(DifficultyLevel.BEGINNER, state.item?.level)
        assertEquals(ContentLanguage.BILINGUAL, state.item?.language)
        assertEquals("YouTube Videos", state.category?.localizedTitle(isKannada = false))
        assertEquals("ಯೂಟ್ಯೂಬ್ ವೀಡಿಯೊಗಳು", state.category?.localizedTitle(isKannada = true))
        assertEquals("Android Development Basics", state.item?.localizedTitle(isKannada = false))
        assertEquals("ಆಂಡ್ರಾಯ್ಡ್ ಅಭಿವೃದ್ಧಿಯ ಮೂಲಭೂತಗಳು", state.item?.localizedTitle(isKannada = true))
        assertEquals("Compose Layouts", state.item?.localizedHighlights(isKannada = false)?.first())
        assertEquals("Compose ಲೇಔಟ್‌ಗಳು", state.item?.localizedHighlights(isKannada = true)?.first())
        assertEquals(45, libRepo.recordedProgress[uuid])

        job.cancel()
        scope.cancel()
    }

    @Test
    fun `detail viewmodel handles missing resource, server error with retry, offline, and blank uuid`() = runTest(dispatcher) {
        val targetId = "6754f3e2-5831-4ab5-870d-4de957916ac9"
        val config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo")
        val api = DetailFakePostgrestApi(
            resourcesById = mapOf(
                targetId to ResourceDto(
                    id = targetId,
                    categoryId = 2L,
                    contentType = "video",
                    titleEn = "Recovered Video",
                    priceInr = 0.0,
                    isPublished = true,
                ),
            ),
        )
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val network = MutableNetworkStatus(true)
        val bundle = SupabaseClientBundle(config, StubAuthApi(), api, null, moshi)
        val authRepo = SupabaseAuthRepositoryImpl(bundle, InMemoryAuthStore(), network) { 1000L }
        val resRepo = SupabaseResourceRepositoryImpl(bundle, authRepo, network)
        val catRepo = SupabaseCategoryRepositoryImpl(bundle, network)
        val bookmarkRepo = SupabaseBookmarkRepositoryImpl(bundle, authRepo, network, scope)
        val libRepo = FakeLibraryRepository()

        // 1. Server error -> Retry recovery
        api.failNextResourceLookup = true
        val viewModel = DetailViewModel(targetId, resRepo, libRepo, bookmarkRepo, catRepo)
        val job1 = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.errorMessage != null)
        assertNull(viewModel.uiState.value.item)

        api.failNextResourceLookup = false
        viewModel.refreshDetail()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals("Recovered Video", viewModel.uiState.value.item?.titleEn)
        job1.cancel()

        // 2. Unknown UUID -> NotFound
        val missingVm = DetailViewModel("00000000-0000-0000-0000-000000000000", resRepo, libRepo, bookmarkRepo, catRepo)
        val job2 = launch { missingVm.uiState.collect {} }
        advanceUntilIdle()
        assertFalse(missingVm.uiState.value.isLoading)
        assertTrue(missingVm.uiState.value.isNotFound)
        job2.cancel()

        // 3. Blank UUID -> NotFound immediately
        val blankVm = DetailViewModel("   ", resRepo, libRepo, bookmarkRepo, catRepo)
        val job3 = launch { blankVm.uiState.collect {} }
        advanceUntilIdle()
        assertFalse(blankVm.uiState.value.isLoading)
        assertTrue(blankVm.uiState.value.isNotFound)
        job3.cancel()

        // 4. Offline state when uncached
        network.online = false
        val offlineVm = DetailViewModel("uncached-uuid", resRepo, libRepo, bookmarkRepo, catRepo)
        val job4 = launch { offlineVm.uiState.collect {} }
        advanceUntilIdle()
        assertFalse(offlineVm.uiState.value.isLoading)
        assertTrue(offlineVm.uiState.value.isOffline)
        job4.cancel()

        // 5. NotConfigured state when credentials missing
        val unconfiguredBundle = SupabaseClientBundle(
            config = SupabaseConfig("https://YOUR_PROJECT_ID.supabase.co", "YOUR_SUPABASE_PUBLISHABLE_KEY"),
            authApi = null,
            postgrestApi = null,
            storageApi = null,
            moshi = moshi,
        )
        val unconfiguredAuth = SupabaseAuthRepositoryImpl(unconfiguredBundle, InMemoryAuthStore(), MutableNetworkStatus(true)) { 1000L }
        val unconfiguredRes = SupabaseResourceRepositoryImpl(unconfiguredBundle, unconfiguredAuth, MutableNetworkStatus(true))
        val unconfiguredBm = SupabaseBookmarkRepositoryImpl(unconfiguredBundle, unconfiguredAuth, MutableNetworkStatus(true), scope)
        val unconfiguredVm = DetailViewModel(targetId, unconfiguredRes, libRepo, unconfiguredBm, null)
        val job5 = launch { unconfiguredVm.uiState.collect {} }
        advanceUntilIdle()
        assertFalse(unconfiguredVm.uiState.value.isLoading)
        assertTrue(unconfiguredVm.uiState.value.isNotConfigured)
        job5.cancel()

        scope.cancel()
    }

    private class MutableNetworkStatus(var online: Boolean) : NetworkStatusProvider {
        override fun isOnline(): Boolean = online
    }

    private class InMemoryAuthStore : AuthSessionStore {
        private val flow = MutableStateFlow<PersistedAuthSession?>(null)
        override val authSessionFlow: Flow<PersistedAuthSession?> = flow
        override suspend fun saveAuthSession(session: PersistedAuthSession) {
            flow.value = session
        }

        override suspend fun clearAuthSession() {
            flow.value = null
        }
    }

    private class FakeLibraryRepository : LibraryRepository {
        private val state = MutableStateFlow(LibraryState())
        val recordedProgress = mutableMapOf<String, Int>()
        override fun observeLibraryState(): Flow<LibraryState> = state
        override suspend fun toggleBookmark(contentId: String): Boolean = false
        override suspend fun toggleSaved(contentId: String): Boolean {
            var added = false
            state.update { current ->
                val next = current.savedIds.toMutableSet()
                added = if (next.contains(contentId)) {
                    next.remove(contentId)
                    false
                } else {
                    next.add(contentId)
                    true
                }
                current.copy(savedIds = next)
            }
            return added
        }

        override suspend fun markDownloaded(contentId: String) = Unit
        override suspend fun addToLibrary(contentId: String) = Unit
        override suspend fun recordHistory(contentId: String, progressPercent: Int) {
            recordedProgress[contentId] = progressPercent
        }

        override suspend fun clearHistory() = Unit
    }

    private class StubAuthApi : SupabaseAuthApi {
        override suspend fun signUp(body: AuthSignUpRequestDto): Response<AuthSessionResponseDto> = Response.success(AuthSessionResponseDto())
        override suspend fun signInWithPassword(body: AuthSignInRequestDto): Response<AuthSessionResponseDto> = Response.success(AuthSessionResponseDto())
        override suspend fun refreshSession(body: AuthRefreshRequestDto): Response<AuthSessionResponseDto> = Response.success(AuthSessionResponseDto())
        override suspend fun signOut(bearer: String): Response<Unit> = Response.success(Unit)
        override suspend fun getUser(bearer: String): Response<AuthUserDto> = Response.success(AuthUserDto())
        override suspend fun recoverPassword(
            redirectTo: String,
            body: com.example.data.remote.AuthRecoverRequestDto,
        ): Response<Unit> = Response.success(Unit)
    }

    private class DetailFakePostgrestApi(
        private val resourcesById: Map<String, ResourceDto>,
    ) : SupabasePostgrestApi {
        var failNextResourceLookup: Boolean = false

        override suspend fun getPublishedCategories(
            select: String,
            isPublished: String,
            order: String,
        ): Response<List<CategoryDto>> = Response.success(
            listOf(
                CategoryDto(
                    id = 2L,
                    slug = "youtube-videos",
                    contentType = "video",
                    titleEn = "YouTube Videos",
                    titleKn = "ಯೂಟ್ಯೂಬ್ ವೀಡಿಯೊಗಳು",
                    sortOrder = 1,
                    isPublished = true,
                ),
            ),
        )

        override suspend fun getPublishedResources(
            select: String,
            isPublished: String,
            order: String,
        ): Response<List<ResourceDto>> = Response.success(resourcesById.values.toList())

        override suspend fun getPublishedResourceById(
            select: String,
            idFilter: String,
            isPublished: String,
            limit: Int,
        ): Response<List<ResourceDto>> {
            if (failNextResourceLookup) {
                return Response.error(500, """{"message":"Server error"}""".toResponseBody("application/json".toMediaType()))
            }
            val id = idFilter.removePrefix("eq.")
            val found = resourcesById[id]
            return Response.success(if (found != null) listOf(found) else emptyList())
        }

        override suspend fun getProfile(
            bearer: String,
            select: String,
            idFilter: String,
            limit: Int,
        ): Response<List<ProfileDto>> = Response.success(emptyList())

        override suspend fun upsertProfile(
            bearer: String,
            body: ProfileUpsertDto,
        ): Response<List<ProfileDto>> = Response.success(emptyList())

        override suspend fun getBookmarks(
            bearer: String,
            select: String,
            userIdFilter: String,
            order: String,
        ): Response<List<BookmarkDto>> = Response.success(emptyList())

        override suspend fun addBookmark(
            bearer: String,
            body: BookmarkInsertDto,
        ): Response<List<BookmarkDto>> = Response.success(emptyList())

        override suspend fun removeBookmark(
            bearer: String,
            userIdFilter: String,
            resourceIdFilter: String,
        ): Response<Unit> = Response.success(Unit)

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
