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
import com.example.data.remote.StorageSignRequestDto
import com.example.data.remote.StorageSignedUrlResponseDto
import com.example.data.remote.SupabaseAuthApi
import com.example.data.remote.SupabaseClientBundle
import com.example.data.remote.SupabaseConfig
import com.example.data.remote.SupabasePostgrestApi
import com.example.data.remote.SupabaseStorageApi
import com.example.data.repositories.SupabaseAuthRepositoryImpl
import com.example.data.repositories.SupabaseBookmarkRepositoryImpl
import com.example.data.repositories.SupabaseCategoryRepositoryImpl
import com.example.data.repositories.SupabaseProfileRepositoryImpl
import com.example.data.repositories.SupabaseResourceRepositoryImpl
import com.example.data.remote.toDomain
import com.example.domain.models.BackendFailure
import com.example.domain.models.ContentType
import com.example.domain.models.ResourceLoadState
import com.example.presentation.viewmodels.HomeViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
class SupabaseUnitTest {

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
    fun `supabase config rejects placeholders, http, and secret keys`() {
        assertEquals(
            "https://oqiehalwjmrvlgedqmuw.supabase.co/",
            SupabaseConfig.fromClientConfig().normalizedBaseUrl,
        )
        assertFalse(
            SupabaseConfig("https://oqiehalwjmrvlgedqmuw.supabase.co", "YOUR_SUPABASE_PUBLISHABLE_KEY").isConfigured,
        )
        assertFalse(
            SupabaseConfig("https://YOUR_PROJECT_ID.supabase.co", "YOUR_SUPABASE_PUBLISHABLE_KEY").isConfigured,
        )
        assertFalse(
            SupabaseConfig("http://abc.supabase.co", "sb_publishable_valid").isConfigured,
        )
        assertFalse(
            SupabaseConfig("https://abc.supabase.co", "service_role_secret_key").isConfigured,
        )
        assertFalse(
            SupabaseConfig("https://abc.supabase.co", "sb_secret_not_allowed_in_client").isConfigured,
        )
        val valid = SupabaseConfig("https://abc.supabase.co/", "sb_publishable_example_key")
        assertTrue(valid.isConfigured)
        assertEquals("https://abc.supabase.co/", valid.normalizedBaseUrl)
        assertEquals("sb_publishable_example_key", valid.publishableKey)
        assertEquals(
            "https://abc.supabase.co/storage/v1/object/public/ebooks/kotlin.pdf",
            valid.resolveStoragePublicUrl("ebooks", "kotlin.pdf"),
        )
        assertNull(valid.resolveStoragePublicUrl("ebooks", "../secret.txt"))
    }

    @Test
    fun `auth repository persists session on login, refreshes expired token, and clears on logout`() = runTest(dispatcher) {
        val store = InMemorySessionStore()
        var nowSec = 1000L
        val fakeAuth = FakeSupabaseAuthApi()
        val bundle = SupabaseClientBundle(
            config = SupabaseConfig("https://demo.supabase.co", "anon_key_123"),
            authApi = fakeAuth,
            postgrestApi = null,
            storageApi = null,
            moshi = moshi,
        )
        val repo = SupabaseAuthRepositoryImpl(bundle, store, OnlineStatus(true)) { nowSec }

        val login = repo.signInWithEmail("dev@hackbitskannada.in", "secret123")
        assertTrue(login.isSuccess)
        assertTrue(repo.observeSession().first().isAuthenticated)
        assertEquals("token_1", repo.currentAccessToken())

        nowSec = 5000L // past expiry -> should refresh cleanly
        val refreshedToken = repo.currentAccessToken()
        assertEquals("token_refreshed", refreshedToken)

        repo.signOut()
        assertFalse(repo.observeSession().first().isAuthenticated)
        assertNull(repo.currentAccessToken())
    }

    @Test
    fun `auth repository refuses operations cleanly when offline without faking login`() = runTest(dispatcher) {
        val store = InMemorySessionStore()
        val bundle = SupabaseClientBundle(
            config = SupabaseConfig("https://demo.supabase.co", "anon_key_123"),
            authApi = FakeSupabaseAuthApi(),
            postgrestApi = null,
            storageApi = null,
            moshi = moshi,
        )
        val repo = SupabaseAuthRepositoryImpl(bundle, store, OnlineStatus(false))
        val res = repo.signInWithEmail("dev@hackbitskannada.in", "secret123")
        assertTrue(res.isFailure)
        assertEquals(BackendFailure.Offline, res.exceptionOrNull())
        assertFalse(repo.observeSession().first().isAuthenticated)
    }

    @Test
    fun `categories and resources fetch published database rows and resolve storage urls`() = runTest(dispatcher) {
        val store = InMemorySessionStore(
            PersistedAuthSession("token_1", "refresh_1", "user_1", "dev@hb.in", 9999999999L),
        )
        val config = SupabaseConfig("https://demo.supabase.co", "anon_key_123")
        val fakePostgrest = FakePostgrestApi()
        val fakeStorage = FakeStorageApi()
        val bundle = SupabaseClientBundle(config, FakeSupabaseAuthApi(), fakePostgrest, fakeStorage, moshi)
        val authRepo = SupabaseAuthRepositoryImpl(bundle, store, OnlineStatus(true)) { 1000L }

        val catRepo = SupabaseCategoryRepositoryImpl(bundle, OnlineStatus(true))
        val catResult = catRepo.refreshPublishedCategories()
        assertTrue(catResult.isSuccess)
        assertEquals(1, catRepo.observeCategories().first().size)
        assertEquals(1L, catRepo.observeCategories().first().first().id)
        assertEquals(ResourceLoadState.Ready, catRepo.observeLoadState().first())

        val resRepo = SupabaseResourceRepositoryImpl(bundle, authRepo, OnlineStatus(true))
        val resResult = resRepo.refreshCatalog()
        assertTrue(resResult.isSuccess)
        val items = resRepo.observeAllContent().first()
        assertEquals(1, items.size)
        assertEquals(1L, items.first().categoryId)
        assertEquals(199.50, items.first().priceInr, 0.001)
        assertEquals("199.50", items.first().formatInrAmount())
        assertEquals(ContentType.EBOOK, items.first().type)
        assertEquals(
            "https://demo.supabase.co/storage/v1/object/public/thumbs/hero.jpg",
            items.first().thumbnailUrl,
        )

        val signedUrl = resRepo.resolveDownloadUrl(items.first())
        assertTrue(signedUrl.isSuccess)
        assertEquals(
            "https://demo.supabase.co/storage/v1/object/sign/downloads/manual.pdf?token=abc",
            signedUrl.getOrNull(),
        )
    }

    @Test
    fun `moshi deserializes postgresql bigint category ids and numeric price_inr json records`() {
        val categoriesJson = """
            [
              {
                "id": 1,
                "slug": "ebooks",
                "content_type": "EBOOK",
                "title_en": "eBooks",
                "title_kn": "ಇ-ಪುಸ್ತಕಗಳು",
                "description_en": "Deep-dive handbooks",
                "description_kn": "ಆಳವಾದ ಕೈಪಿಡಿಗಳು",
                "sort_order": 1,
                "is_published": true
              }
            ]
        """.trimIndent()

        val resourcesJson = """
            [
              {
                "id": "550e8400-e29b-41d4-a716-446655440000",
                "category_id": 1,
                "content_type": "EBOOK",
                "tech_track": "ANDROID",
                "difficulty_level": "INTERMEDIATE",
                "content_language": "BILINGUAL",
                "title_en": "Jetpack Compose Pro Guide",
                "title_kn": "Jetpack Compose ಪ್ರೊ ಮಾರ್ಗದರ್ಶಿ",
                "subtitle_en": "Edition 2026",
                "subtitle_kn": "ಆವೃತ್ತಿ 2026",
                "summary_en": "Complete Compose handbook",
                "summary_kn": "ಸಂಪೂರ್ಣ Compose ಕೈಪಿಡಿ",
                "description_en": "Detailed engineering monograph.",
                "description_kn": "ವಿವರವಾದ ಎಂಜಿನಿಯರಿಂಗ್ ಕೈಪಿಡಿ.",
                "highlights_en": ["StateFlow", "Moshi"],
                "highlights_kn": ["StateFlow", "Moshi"],
                "author": "HackBitsKannada",
                "published_date": "2026-12-01T00:00:00Z",
                "metric_label": "120 pages",
                "format_label": "EPUB • PDF",
                "price_inr": 199.50,
                "is_featured_editorial": true,
                "is_popular": true,
                "thumbnail_art": "EBOOK_EDITION",
                "thumbnail_url": "thumbs/compose.jpg",
                "storage_bucket": "ebooks",
                "storage_path": "compose-guide.pdf",
                "external_url": "https://hackbitskannada.in/ebooks/compose",
                "tags": ["Kotlin", "Compose"],
                "is_published": true
              },
              {
                "id": "550e8400-e29b-41d4-a716-446655440001",
                "category_id": 1,
                "title_en": "Free Starter Notes",
                "price_inr": 0,
                "is_published": true
              }
            ]
        """.trimIndent()

        val categoryListType = Types.newParameterizedType(List::class.java, CategoryDto::class.java)
        val resourceListType = Types.newParameterizedType(List::class.java, ResourceDto::class.java)

        val categoryDtos = moshi.adapter<List<CategoryDto>>(categoryListType).fromJson(categoriesJson)
        val resourceDtos = moshi.adapter<List<ResourceDto>>(resourceListType).fromJson(resourcesJson)

        assertEquals(1, categoryDtos?.size)
        val categoryDomain = categoryDtos!!.first().toDomain()
        assertEquals(1L, categoryDomain.id)
        assertEquals(ContentType.EBOOK, categoryDomain.contentType)

        assertEquals(2, resourceDtos?.size)
        val config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo")
        val paidItem = resourceDtos!![0].toDomain(config)
        assertEquals(1L, paidItem.categoryId)
        assertEquals(199.50, paidItem.priceInr, 0.001)
        assertFalse(paidItem.isFree)
        assertEquals("199.50", paidItem.formatInrAmount())
        assertEquals(
            "https://demo.supabase.co/storage/v1/object/public/thumbs/compose.jpg",
            paidItem.thumbnailUrl,
        )

        val freeItem = resourceDtos[1].toDomain(config)
        assertEquals(1L, freeItem.categoryId)
        assertEquals(0.0, freeItem.priceInr, 0.001)
        assertTrue(freeItem.isFree)
        assertEquals("0", freeItem.formatInrAmount())
    }

    @Test
    fun `bookmark repository requires authenticated user and syncs bookmarks via RLS userId`() = runTest(dispatcher) {
        val store = InMemorySessionStore()
        val config = SupabaseConfig("https://demo.supabase.co", "anon_key_123")
        val fakePostgrest = FakePostgrestApi()
        val bundle = SupabaseClientBundle(config, FakeSupabaseAuthApi(), fakePostgrest, null, moshi)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val authRepo = SupabaseAuthRepositoryImpl(bundle, store, OnlineStatus(true)) { 1000L }
        val bookmarkRepo = SupabaseBookmarkRepositoryImpl(bundle, authRepo, OnlineStatus(true), scope)
        val profileRepo = SupabaseProfileRepositoryImpl(bundle, authRepo, OnlineStatus(true), scope)

        // Unauthenticated bookmark toggle must fail with AuthRequired
        val unauthToggle = bookmarkRepo.toggleBookmark("res_1")
        assertTrue(unauthToggle.isFailure)
        assertEquals(BackendFailure.AuthRequired, unauthToggle.exceptionOrNull())

        // Sign in -> triggers profile & bookmark sync
        authRepo.signInWithEmail("dev@hackbitskannada.in", "secret123")
        advanceUntilIdle()

        assertTrue(bookmarkRepo.observeBookmarkedIds().first().contains("res_1"))
        assertEquals("Raghavendra", profileRepo.observeProfile().first()?.displayName)

        // Toggle bookmark removes res_1 from Supabase
        val removeRes = bookmarkRepo.toggleBookmark("res_1")
        assertTrue(removeRes.isSuccess)
        assertFalse(removeRes.getOrThrow())
        assertFalse(bookmarkRepo.observeBookmarkedIds().first().contains("res_1"))

        scope.cancel()
    }

    @Test
    fun `category repository filters published rows, sorts by sort_order ascending, localizes titles, and exposes states`() = runTest(dispatcher) {
        val config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo")
        var failCategories = false
        var emptyCategories = false

        val api = object : SupabasePostgrestApi by FakePostgrestApi() {
            override suspend fun getPublishedCategories(
                select: String,
                isPublished: String,
                order: String,
            ): Response<List<CategoryDto>> {
                assertEquals("eq.true", isPublished)
                assertEquals("sort_order.asc", order)
                if (failCategories) {
                    return Response.error(500, """{"message":"DB error"}""".toResponseBody("application/json".toMediaType()))
                }
                if (emptyCategories) {
                    return Response.success(emptyList())
                }
                return Response.success(
                    listOf(
                        CategoryDto(id = 5L, slug = "applications", contentType = "application", titleEn = "Applications", titleKn = "ಅಪ್ಲಿಕೇಶನ್‌ಗಳು", sortOrder = 4, isPublished = true),
                        CategoryDto(id = 3L, slug = "tools", contentType = "tool", titleEn = "Tools", titleKn = "ಟೂಲ್ಸ್", sortOrder = 2, isPublished = true),
                        CategoryDto(id = 99L, slug = "draft", contentType = "ebook", titleEn = "Draft Hidden", titleKn = "ಡ್ರಾಫ್ಟ್", sortOrder = 0, isPublished = false),
                        CategoryDto(id = 2L, slug = "youtube-videos", contentType = "video", titleEn = "YouTube Videos", titleKn = "ಯೂಟ್ಯೂಬ್ ವೀಡಿಯೊಗಳು", sortOrder = 1, isPublished = true),
                        CategoryDto(id = 4L, slug = "ebooks", contentType = "ebook", titleEn = "eBooks", titleKn = "ಇ-ಪುಸ್ತಕಗಳು", sortOrder = 3, isPublished = true),
                    ),
                )
            }
        }

        val network = OnlineStatus(true)
        val bundle = SupabaseClientBundle(config, FakeSupabaseAuthApi(), api, null, moshi)
        val catRepo = SupabaseCategoryRepositoryImpl(bundle, network)

        // Error state
        failCategories = true
        val errRes = catRepo.refreshPublishedCategories()
        assertTrue(errRes.isFailure)
        assertTrue(catRepo.observeLoadState().first() is ResourceLoadState.Error)

        // Empty state
        failCategories = false
        emptyCategories = true
        val emptyRes = catRepo.refreshPublishedCategories()
        assertTrue(emptyRes.isSuccess)
        assertEquals(ResourceLoadState.Ready, catRepo.observeLoadState().first())
        assertTrue(catRepo.observeCategories().first().isEmpty())

        // Ready state with 4 published categories sorted by sort_order ascending
        emptyCategories = false
        val okRes = catRepo.refreshPublishedCategories()
        assertTrue(okRes.isSuccess)
        assertEquals(ResourceLoadState.Ready, catRepo.observeLoadState().first())

        val categories = catRepo.observeCategories().first()
        assertEquals(4, categories.size)
        assertEquals(listOf(2L, 3L, 4L, 5L), categories.map { it.id })
        assertEquals(listOf(1, 2, 3, 4), categories.map { it.sortOrder })
        assertEquals(listOf("YouTube Videos", "Tools", "eBooks", "Applications"), categories.map { it.localizedTitle(isKannada = false) })
        assertEquals(listOf("ಯೂಟ್ಯೂಬ್ ವೀಡಿಯೊಗಳು", "ಟೂಲ್ಸ್", "ಇ-ಪುಸ್ತಕಗಳು", "ಅಪ್ಲಿಕೇಶನ್‌ಗಳು"), categories.map { it.localizedTitle(isKannada = true) })

        // Offline state preserves cached categories
        network.online = false
        val offlineRes = catRepo.refreshPublishedCategories()
        assertTrue(offlineRes.isFailure)
        assertEquals(ResourceLoadState.Offline(hasCachedData = true), catRepo.observeLoadState().first())
    }

    @Test
    fun `home viewmodel displays four published categories and category load states`() = runTest(dispatcher) {
        val config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo")
        val api = object : SupabasePostgrestApi by FakePostgrestApi() {
            override suspend fun getPublishedCategories(
                select: String,
                isPublished: String,
                order: String,
            ): Response<List<CategoryDto>> = Response.success(
                listOf(
                    CategoryDto(id = 4L, slug = "ebooks", contentType = "ebook", titleEn = "eBooks", titleKn = "ಇ-ಪುಸ್ತಕಗಳು", sortOrder = 3, isPublished = true),
                    CategoryDto(id = 2L, slug = "youtube-videos", contentType = "video", titleEn = "YouTube Videos", titleKn = "ಯೂಟ್ಯೂಬ್ ವೀಡಿಯೊಗಳು", sortOrder = 1, isPublished = true),
                    CategoryDto(id = 5L, slug = "applications", contentType = "application", titleEn = "Applications", titleKn = "ಅಪ್ಲಿಕೇಶನ್‌ಗಳು", sortOrder = 4, isPublished = true),
                    CategoryDto(id = 3L, slug = "tools", contentType = "tool", titleEn = "Tools", titleKn = "ಟೂಲ್ಸ್", sortOrder = 2, isPublished = true),
                ),
            )

            override suspend fun getPublishedResources(
                select: String,
                isPublished: String,
                order: String,
            ): Response<List<ResourceDto>> = Response.success(emptyList())
        }

        val bundle = SupabaseClientBundle(config, FakeSupabaseAuthApi(), api, null, moshi)
        val store = InMemorySessionStore()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val authRepo = SupabaseAuthRepositoryImpl(bundle, store, OnlineStatus(true)) { 1000L }
        val catRepo = SupabaseCategoryRepositoryImpl(bundle, OnlineStatus(true))
        val resRepo = SupabaseResourceRepositoryImpl(bundle, authRepo, OnlineStatus(true))
        val profileRepo = SupabaseProfileRepositoryImpl(bundle, authRepo, OnlineStatus(true), scope)
        val bookmarkRepo = SupabaseBookmarkRepositoryImpl(bundle, authRepo, OnlineStatus(true), scope)

        val homeViewModel = HomeViewModel(
            contentRepository = resRepo,
            categoryRepository = catRepo,
            bookmarkRepository = bookmarkRepo,
            profileRepository = profileRepo,
            authRepository = authRepo,
        )

        val job = launch { homeViewModel.uiState.collect {} }
        advanceUntilIdle()

        val state = homeViewModel.uiState.value
        assertEquals(ResourceLoadState.Ready, state.categoryLoadState)
        assertEquals(4, state.categories.size)
        assertEquals(listOf("YouTube Videos", "Tools", "eBooks", "Applications"), state.categories.map { it.localizedTitle(false) })
        assertEquals(listOf("ಯೂಟ್ಯೂಬ್ ವೀಡಿಯೊಗಳು", "ಟೂಲ್ಸ್", "ಇ-ಪುಸ್ತಕಗಳು", "ಅಪ್ಲಿಕೇಶನ್‌ಗಳು"), state.categories.map { it.localizedTitle(true) })

        job.cancel()
        scope.cancel()
    }

    @Test
    fun `resource repository filters published, sorts by created_at desc, falls back to title, and handles empty offline error`() = runTest(dispatcher) {
        val config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo")
        var failResources = false
        var emptyResources = false

        val api = object : SupabasePostgrestApi by FakePostgrestApi() {
            override suspend fun getPublishedResources(
                select: String,
                isPublished: String,
                order: String,
            ): Response<List<ResourceDto>> {
                assertEquals("eq.true", isPublished)
                assertEquals("created_at.desc", order)
                if (failResources) {
                    return Response.error(500, """{"message":"Query failed"}""".toResponseBody("application/json".toMediaType()))
                }
                if (emptyResources) {
                    return Response.success(emptyList())
                }
                return Response.success(
                    listOf(
                        ResourceDto(
                            id = "res_old",
                            categoryId = 3L,
                            contentType = "tool",
                            title = "Older Fallback Title",
                            titleEn = null,
                            titleKn = null,
                            priceInr = 149.0,
                            thumbnailUrl = "https://cdn.example.com/tool.png",
                            isPublished = true,
                            createdAt = "2026-12-01T10:00:00Z",
                        ),
                        ResourceDto(
                            id = "res_draft",
                            categoryId = 2L,
                            contentType = "video",
                            title = "Unpublished Draft",
                            isPublished = false,
                            createdAt = "2026-12-07T10:00:00Z",
                        ),
                        ResourceDto(
                            id = "res_null_pub",
                            categoryId = 2L,
                            contentType = "video",
                            title = "Null Published Flag",
                            isPublished = null,
                            createdAt = "2026-12-07T09:00:00Z",
                        ),
                        ResourceDto(
                            id = "res_new",
                            categoryId = 2L,
                            contentType = "video",
                            title = "Android Development Basics",
                            titleEn = "Android Development Basics",
                            titleKn = "ಆಂಡ್ರಾಯ್ಡ್ ಅಭಿವೃದ್ಧಿಯ ಮೂಲಭೂತಗಳು",
                            priceInr = 0.0,
                            thumbnailUrl = null,
                            isPublished = true,
                            createdAt = "2026-12-06T06:07:47.881157+00:00",
                        ),
                    ),
                )
            }
        }

        val network = OnlineStatus(true)
        val bundle = SupabaseClientBundle(config, FakeSupabaseAuthApi(), api, null, moshi)
        val store = InMemorySessionStore()
        val authRepo = SupabaseAuthRepositoryImpl(bundle, store, network) { 1000L }
        val resRepo = SupabaseResourceRepositoryImpl(bundle, authRepo, network)

        // Error state
        failResources = true
        val errRes = resRepo.refreshCatalog()
        assertTrue(errRes.isFailure)
        assertTrue(resRepo.observeLoadState().first() is ResourceLoadState.Error)

        // Empty state
        failResources = false
        emptyResources = true
        val emptyRes = resRepo.refreshCatalog()
        assertTrue(emptyRes.isSuccess)
        assertEquals(ResourceLoadState.Ready, resRepo.observeLoadState().first())
        assertTrue(resRepo.observeAllContent().first().isEmpty())

        // Ready state: only is_published == true, sorted by created_at descending
        emptyResources = false
        val okRes = resRepo.refreshCatalog()
        assertTrue(okRes.isSuccess)
        assertEquals(ResourceLoadState.Ready, resRepo.observeLoadState().first())

        val items = resRepo.observeAllContent().first()
        assertEquals(listOf("res_new", "res_old"), items.map { it.id })

        val newest = items[0]
        assertEquals(2L, newest.categoryId)
        assertEquals(ContentType.VIDEO, newest.type)
        assertEquals("Android Development Basics", newest.localizedTitle(isKannada = false))
        assertEquals("ಆಂಡ್ರಾಯ್ಡ್ ಅಭಿವೃದ್ಧಿಯ ಮೂಲಭೂತಗಳು", newest.localizedTitle(isKannada = true))
        assertTrue(newest.isFree)
        assertNull(newest.thumbnailUrl)

        val older = items[1]
        assertEquals(3L, older.categoryId)
        assertEquals(ContentType.TOOL, older.type)
        assertEquals("Older Fallback Title", older.localizedTitle(isKannada = false))
        assertEquals("Older Fallback Title", older.localizedTitle(isKannada = true))
        assertFalse(older.isFree)
        assertEquals("149", older.formatInrAmount())
        assertEquals("https://cdn.example.com/tool.png", older.thumbnailUrl)

        // Offline state preserves cached resources
        network.online = false
        val offlineRes = resRepo.refreshCatalog()
        assertTrue(offlineRes.isFailure)
        assertEquals(ResourceLoadState.Offline(hasCachedData = true), resRepo.observeLoadState().first())
    }

    @Test
    fun `home viewmodel populates latestResources sorted desc alongside categories and supports retry`() = runTest(dispatcher) {
        val config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo")
        var failInitial = true

        val api = object : SupabasePostgrestApi by FakePostgrestApi() {
            override suspend fun getPublishedCategories(
                select: String,
                isPublished: String,
                order: String,
            ): Response<List<CategoryDto>> = Response.success(
                listOf(
                    CategoryDto(id = 2L, slug = "youtube-videos", contentType = "video", titleEn = "YouTube Videos", titleKn = "ಯೂಟ್ಯೂಬ್ ವೀಡಿಯೊಗಳು", sortOrder = 1, isPublished = true),
                    CategoryDto(id = 3L, slug = "tools", contentType = "tool", titleEn = "Tools", titleKn = "ಟೂಲ್ಸ್", sortOrder = 2, isPublished = true),
                ),
            )

            override suspend fun getPublishedResources(
                select: String,
                isPublished: String,
                order: String,
            ): Response<List<ResourceDto>> = if (failInitial) {
                Response.error(503, """{"message":"Service unavailable"}""".toResponseBody("application/json".toMediaType()))
            } else {
                Response.success(
                    listOf(
                        ResourceDto(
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
                        ),
                    ),
                )
            }
        }

        val bundle = SupabaseClientBundle(config, FakeSupabaseAuthApi(), api, null, moshi)
        val store = InMemorySessionStore()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val authRepo = SupabaseAuthRepositoryImpl(bundle, store, OnlineStatus(true)) { 1000L }
        val catRepo = SupabaseCategoryRepositoryImpl(bundle, OnlineStatus(true))
        val resRepo = SupabaseResourceRepositoryImpl(bundle, authRepo, OnlineStatus(true))
        val profileRepo = SupabaseProfileRepositoryImpl(bundle, authRepo, OnlineStatus(true), scope)
        val bookmarkRepo = SupabaseBookmarkRepositoryImpl(bundle, authRepo, OnlineStatus(true), scope)

        val homeViewModel = HomeViewModel(
            contentRepository = resRepo,
            categoryRepository = catRepo,
            bookmarkRepository = bookmarkRepo,
            profileRepository = profileRepo,
            authRepository = authRepo,
        )

        val job = launch { homeViewModel.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(homeViewModel.uiState.value.loadState is ResourceLoadState.Error)
        assertTrue(homeViewModel.uiState.value.latestResources.isEmpty())

        // Retry recovers and loads latestResources
        failInitial = false
        homeViewModel.refresh()
        advanceUntilIdle()

        val state = homeViewModel.uiState.value
        assertEquals(ResourceLoadState.Ready, state.loadState)
        assertEquals(1, state.latestResources.size)
        assertEquals("Android Development Basics", state.latestResources.first().localizedTitle(false))
        assertEquals("ಆಂಡ್ರಾಯ್ಡ್ ಅಭಿವೃದ್ಧಿಯ ಮೂಲಭೂತಗಳು", state.latestResources.first().localizedTitle(true))
        assertTrue(state.latestResources.first().isFree)

        job.cancel()
        scope.cancel()
    }

    private class OnlineStatus(var online: Boolean) : NetworkStatusProvider {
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

    private class FakeSupabaseAuthApi : SupabaseAuthApi {
        override suspend fun signUp(body: AuthSignUpRequestDto): Response<AuthSessionResponseDto> =
            Response.success(
                AuthSessionResponseDto(
                    accessToken = "token_signup",
                    refreshToken = "refresh_signup",
                    expiresAt = 4000L,
                    user = AuthUserDto(id = "user_1", email = body.email),
                ),
            )

        override suspend fun signInWithPassword(body: AuthSignInRequestDto): Response<AuthSessionResponseDto> =
            Response.success(
                AuthSessionResponseDto(
                    accessToken = "token_1",
                    refreshToken = "refresh_1",
                    expiresAt = 4000L,
                    user = AuthUserDto(id = "user_1", email = body.email),
                ),
            )

        override suspend fun refreshSession(body: AuthRefreshRequestDto): Response<AuthSessionResponseDto> =
            Response.success(
                AuthSessionResponseDto(
                    accessToken = "token_refreshed",
                    refreshToken = "refresh_2",
                    expiresAt = 9000L,
                    user = AuthUserDto(id = "user_1", email = "dev@hackbitskannada.in"),
                ),
            )

        override suspend fun signOut(bearer: String): Response<Unit> = Response.success(Unit)

        override suspend fun getUser(bearer: String): Response<AuthUserDto> =
            Response.success(AuthUserDto(id = "user_1", email = "dev@hackbitskannada.in"))

        override suspend fun recoverPassword(
            redirectTo: String,
            body: com.example.data.remote.AuthRecoverRequestDto,
        ): Response<Unit> = Response.success(Unit)
    }

    private class FakePostgrestApi : SupabasePostgrestApi {
        private val bookmarks = mutableListOf(BookmarkDto("bm_1", "user_1", "res_1"))

        override suspend fun getPublishedCategories(
            select: String,
            isPublished: String,
            order: String,
        ): Response<List<CategoryDto>> = Response.success(
            listOf(
                CategoryDto(
                    id = 1L,
                    slug = "ebooks",
                    contentType = "EBOOK",
                    titleEn = "eBooks",
                    titleKn = "eBooks",
                    descriptionEn = "Handbooks",
                    descriptionKn = "ಕೈಪಿಡಿಗಳು",
                    sortOrder = 1,
                    isPublished = true,
                ),
            ),
        )

        override suspend fun getPublishedResources(
            select: String,
            isPublished: String,
            order: String,
        ): Response<List<ResourceDto>> = Response.success(listOf(sampleResourceDto()))

        override suspend fun getPublishedResourceById(
            select: String,
            idFilter: String,
            isPublished: String,
            limit: Int,
        ): Response<List<ResourceDto>> {
            val id = idFilter.removePrefix("eq.")
            return if (id == "res_1") {
                Response.success(listOf(sampleResourceDto()))
            } else {
                Response.success(emptyList())
            }
        }

        override suspend fun getProfile(
            bearer: String,
            select: String,
            idFilter: String,
            limit: Int,
        ): Response<List<ProfileDto>> = Response.success(
            listOf(
                ProfileDto(
                    id = "user_1",
                    displayName = "Raghavendra",
                    handle = "@raghav",
                    email = "dev@hackbitskannada.in",
                ),
            ),
        )

        override suspend fun upsertProfile(
            bearer: String,
            body: ProfileUpsertDto,
        ): Response<List<ProfileDto>> = Response.success(
            listOf(
                ProfileDto(
                    id = body.id,
                    displayName = body.displayName,
                    handle = body.handle,
                    email = body.email,
                    bioEn = body.bioEn,
                    bioKn = body.bioKn,
                ),
            ),
        )

        override suspend fun getBookmarks(
            bearer: String,
            select: String,
            userIdFilter: String,
            order: String,
        ): Response<List<BookmarkDto>> {
            if (!bearer.startsWith("Bearer ")) {
                return Response.error(401, "{}".toResponseBody("application/json".toMediaType()))
            }
            val uid = userIdFilter.removePrefix("eq.")
            return Response.success(bookmarks.filter { it.userId == uid })
        }

        override suspend fun addBookmark(
            bearer: String,
            body: BookmarkInsertDto,
        ): Response<List<BookmarkDto>> {
            val added = BookmarkDto("bm_new", body.userId, body.resourceId)
            bookmarks.add(added)
            return Response.success(listOf(added))
        }

        override suspend fun removeBookmark(
            bearer: String,
            userIdFilter: String,
            resourceIdFilter: String,
        ): Response<Unit> {
            val uid = userIdFilter.removePrefix("eq.")
            val rid = resourceIdFilter.removePrefix("eq.")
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

        private fun sampleResourceDto() = ResourceDto(
            id = "res_1",
            categoryId = 1L,
            contentType = "EBOOK",
            techTrack = "ANDROID",
            difficultyLevel = "INTERMEDIATE",
            contentLanguage = "BILINGUAL",
            titleEn = "Kotlin & Compose Handbook",
            titleKn = "Kotlin ಮತ್ತು Compose ಕೈಪಿಡಿ",
            summaryEn = "Guide",
            summaryKn = "ಮಾರ್ಗದರ್ಶಿ",
            priceInr = 199.50,
            thumbnailUrl = "thumbs/hero.jpg",
            storageBucket = "downloads",
            storagePath = "manual.pdf",
            isPublished = true,
        )
    }

    private class FakeStorageApi : SupabaseStorageApi {
        override suspend fun createSignedUrl(
            bearer: String?,
            bucket: String,
            path: String,
            body: StorageSignRequestDto,
        ): Response<StorageSignedUrlResponseDto> = Response.success(
            StorageSignedUrlResponseDto("/object/sign/$bucket/$path?token=abc"),
        )
    }
}
