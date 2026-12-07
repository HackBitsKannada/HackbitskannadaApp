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
import com.example.data.repositories.SupabaseAdminRepositoryImpl
import com.example.data.repositories.SupabaseAuthRepositoryImpl
import com.example.data.repositories.SupabaseCategoryRepositoryImpl
import com.example.data.repositories.SupabaseProfileRepositoryImpl
import com.example.data.repositories.SupabaseResourceRepositoryImpl
import com.example.domain.models.BackendFailure
import com.example.domain.models.ContentType
import com.example.domain.models.ResourceLoadState
import com.example.domain.repositories.AdminResourceDraft
import com.example.presentation.navigation.AppRoutes
import com.example.presentation.viewmodels.AdminDashboardEvent
import com.example.presentation.viewmodels.AdminDashboardViewModel
import com.example.presentation.viewmodels.AdminEditorEvent
import com.example.presentation.viewmodels.AdminEditorFieldError
import com.example.presentation.viewmodels.AdminPublishFilter
import com.example.presentation.viewmodels.AdminResourceEditorViewModel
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
class AdminUnitTest {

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
    fun `profile role mapping and moshi resource content_url serialization remain schema safe`() {
        val nullRoleProfile = ProfileDto(
            id = "u1",
            displayName = "Reader",
            email = "reader@example.com",
            role = null,
        ).toDomain()
        assertFalse(nullRoleProfile.isAdmin)
        assertEquals("learner", nullRoleProfile.role)

        val adminProfile = ProfileDto(
            id = "u2",
            displayName = "Admin",
            email = "admin@example.com",
            role = "admin",
        ).toDomain()
        assertTrue(adminProfile.isAdmin)

        val config = SupabaseConfig("https://demo.supabase.co", "sb_publishable_demo")
        val contentUrlJson = """
            {
              "id": "res-content-url",
              "category_id": 2,
              "content_type": "video",
              "title_en": "Kotlin Flow",
              "content_url": "https://youtube.com/watch?v=abc123",
              "price_inr": 0,
              "is_published": false
            }
        """.trimIndent()
        val parsed = moshi.adapter(ResourceDto::class.java).fromJson(contentUrlJson)!!.toDomain(config)
        assertEquals("https://youtube.com/watch?v=abc123", parsed.externalUrl)
        assertFalse(parsed.isPublished)

        val writeJson = moshi.adapter(AdminResourceWriteDto::class.java).toJson(
            AdminResourceWriteDto(
                categoryId = 3L,
                contentType = "tool",
                title = "ApkGuard",
                titleEn = "ApkGuard",
                titleKn = "ApkGuard",
                description = "Inspector",
                descriptionEn = "Inspector",
                descriptionKn = "ಪರಿಶೀಲಕ",
                thumbnailUrl = "https://cdn.example.com/thumb.png",
                externalUrl = "https://github.com/hb/apkguard",
                contentUrl = "https://github.com/hb/apkguard",
                priceInr = 199.50,
                isPublished = true,
            ),
        )
        assertTrue(writeJson.contains("\"category_id\":3"))
        assertTrue(writeJson.contains("\"price_inr\":199.5"))
        assertTrue(writeJson.contains("\"content_url\":\"https://github.com/hb/apkguard\""))
        assertFalse(writeJson.contains("\"is_free\""))
        assertFalse(writeJson.contains("\"updated_at\""))

        assertEquals("admin/dashboard", AppRoutes.ADMIN_DASHBOARD)
        assertEquals("admin/editor", AppRoutes.adminEditor())
        assertEquals("admin/editor?resourceId=uuid-123", AppRoutes.adminEditor(" uuid-123 "))
    }

    @Test
    fun `non-admin and unauthenticated callers are blocked cleanly from admin operations`() = runTest(dispatcher) {
        val store = InMemorySessionStore()
        val network = MutableNetwork(true)
        val authApi = FakeAdminAuthApi()
        val postgrestApi = AdminFakePostgrestApi()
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
        val contentRepo = SupabaseResourceRepositoryImpl(bundle, authRepo, network)
        val adminRepo = SupabaseAdminRepositoryImpl(bundle, authRepo, profileRepo, contentRepo, network, scope)

        // 1. Unauthenticated -> AuthRequired
        val guestRefresh = adminRepo.refreshAdminCatalog()
        assertTrue(guestRefresh.isFailure)
        assertEquals(BackendFailure.AuthRequired, guestRefresh.exceptionOrNull())

        // 2. Authenticated learner (role = "learner") -> Unauthorized, zero mutations allowed
        authApi.nextUserId = "learner_user"
        authRepo.signInWithEmail("learner@example.com", "secret123")
        advanceUntilIdle()

        val learnerRefresh = adminRepo.refreshAdminCatalog()
        assertTrue(learnerRefresh.isFailure)
        assertTrue(learnerRefresh.exceptionOrNull() is BackendFailure.Unauthorized)
        assertTrue(adminRepo.observeAdminResources().first().isEmpty())

        val learnerCreate = adminRepo.saveResource(
            AdminResourceDraft(
                categoryId = 2L,
                contentType = ContentType.VIDEO,
                titleEn = "Unauthorized Attempt",
                titleKn = "",
                descriptionEn = "Blocked",
                descriptionKn = "",
                thumbnailUrl = null,
                contentUrl = null,
                priceInr = 0.0,
                isPublished = true,
            ),
        )
        assertTrue(learnerCreate.isFailure)
        assertTrue(learnerCreate.exceptionOrNull() is BackendFailure.Unauthorized)
        assertEquals(0, postgrestApi.createCalls)

        scope.cancel()
    }

    @Test
    fun `admin dashboard computes metrics, filters resources, toggles publish, deletes, and syncs public catalog`() = runTest(dispatcher) {
        val store = InMemorySessionStore()
        val network = MutableNetwork(true)
        val authApi = FakeAdminAuthApi().apply { nextUserId = "admin_user" }
        val postgrestApi = AdminFakePostgrestApi()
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
        val contentRepo = SupabaseResourceRepositoryImpl(bundle, authRepo, network)
        val catRepo = SupabaseCategoryRepositoryImpl(bundle, network)
        val adminRepo = SupabaseAdminRepositoryImpl(bundle, authRepo, profileRepo, contentRepo, network, scope)

        authRepo.signInWithEmail("admin@hackbitskannada.in", "secret123")
        advanceUntilIdle()

        val vm = AdminDashboardViewModel(authRepo, profileRepo, adminRepo, catRepo)
        val job = launch { vm.uiState.collect {} }
        val events = mutableListOf<AdminDashboardEvent>()
        val eventJob = launch { vm.events.collect { events.add(it) } }
        advanceUntilIdle()

        val initial = vm.uiState.value
        assertTrue(initial.isAuthenticated)
        assertTrue(initial.isAdmin)
        assertEquals(ResourceLoadState.Ready, initial.loadState)
        assertEquals(4, initial.metrics.totalResources)
        assertEquals(2, initial.metrics.publishedResources)
        assertEquals(2, initial.metrics.draftResources)
        assertEquals(4, initial.metrics.totalCategories)

        // Filter drafts + search Kannada title
        vm.onSelectPublishFilter(AdminPublishFilter.DRAFT)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.filteredResources.size)
        assertTrue(vm.uiState.value.filteredResources.none { it.isPublished })

        vm.onSelectTypeFilter(ContentType.APPLICATION)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.filteredResources.size)
        assertEquals("res_app_draft", vm.uiState.value.filteredResources.first().id)

        vm.resetFilters()
        vm.onSearchQueryChange("ಕೈಪಿಡಿ")
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.filteredResources.size)
        assertEquals("res_ebook_pub", vm.uiState.value.filteredResources.first().id)

        vm.resetFilters()
        advanceUntilIdle()

        // Publish draft resource -> updates metrics and refreshes public ContentRepository
        val draftItem = vm.uiState.value.allResources.first { it.id == "res_app_draft" }
        vm.togglePublishStatus(draftItem)
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.metrics.publishedResources)
        assertEquals(1, vm.uiState.value.metrics.draftResources)
        assertTrue(events.contains(AdminDashboardEvent.PublishToggled(true)))
        assertTrue(contentRepo.observeAllContent().first().any { it.id == "res_app_draft" })

        // Delete confirmation flow removes item and syncs metrics
        val targetDelete = vm.uiState.value.allResources.first { it.id == "res_tool_draft" }
        vm.requestDelete(targetDelete)
        advanceUntilIdle()
        assertEquals("res_tool_draft", vm.uiState.value.pendingDeleteItem?.id)

        vm.confirmDelete()
        advanceUntilIdle()
        assertNull(vm.uiState.value.pendingDeleteItem)
        assertEquals(3, vm.uiState.value.metrics.totalResources)
        assertTrue(events.contains(AdminDashboardEvent.ResourceDeleted))

        // Offline handling emits Offline event
        network.online = false
        vm.refresh()
        advanceUntilIdle()
        assertTrue(events.contains(AdminDashboardEvent.Offline))

        job.cancel()
        eventJob.cancel()
        scope.cancel()
    }

    @Test
    fun `admin resource editor validates inputs, creates bilingual resource, and edits existing resource`() = runTest(dispatcher) {
        val store = InMemorySessionStore()
        val network = MutableNetwork(true)
        val authApi = FakeAdminAuthApi().apply { nextUserId = "admin_user" }
        val postgrestApi = AdminFakePostgrestApi()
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
        val contentRepo = SupabaseResourceRepositoryImpl(bundle, authRepo, network)
        val catRepo = SupabaseCategoryRepositoryImpl(bundle, network)
        val adminRepo = SupabaseAdminRepositoryImpl(bundle, authRepo, profileRepo, contentRepo, network, scope)

        authRepo.signInWithEmail("admin@hackbitskannada.in", "secret123")
        advanceUntilIdle()

        // 1. Create Mode
        val createVm = AdminResourceEditorViewModel(null, authRepo, profileRepo, adminRepo, catRepo)
        val createJob = launch { createVm.uiState.collect {} }
        val createEvents = mutableListOf<AdminEditorEvent>()
        val createEventJob = launch { createVm.events.collect { createEvents.add(it) } }
        advanceUntilIdle()

        assertFalse(createVm.uiState.value.isEditMode)
        assertEquals(4, createVm.uiState.value.categories.size)

        // Validation catches empty title, invalid URL, and paid zero price
        createVm.onFreeToggle(false)
        createVm.onPriceInputChange("0")
        createVm.onThumbnailUrlChange("ftp://bad-scheme.example.com/a.png")
        createVm.save()
        advanceUntilIdle()

        val errors = createVm.uiState.value.fieldErrors
        assertTrue(errors.contains(AdminEditorFieldError.TITLE_EN_EMPTY))
        assertTrue(errors.contains(AdminEditorFieldError.PAID_NEEDS_POSITIVE_PRICE))
        assertTrue(errors.contains(AdminEditorFieldError.INVALID_THUMBNAIL_URL))

        // Valid input saves new resource
        createVm.onTitleEnChange("Rust CLI Toolkit")
        createVm.onTitleKnChange("Rust CLI ಟೂಲ್‌ಕಿಟ್")
        createVm.onDescriptionEnChange("Build fast CLI apps in Rust.")
        createVm.onDescriptionKnChange("Rust ನಲ್ಲಿ ವೇಗವಾದ CLI ಅಪ್ಲಿಕೇಶನ್‌ಗಳನ್ನು ನಿರ್ಮಿಸಿ.")
        createVm.onSelectContentType(ContentType.TOOL)
        createVm.onThumbnailUrlChange("https://cdn.example.com/rust.png")
        createVm.onContentUrlChange("https://github.com/hackbits/rust-cli")
        createVm.onPriceInputChange("149.50")
        createVm.onPublishedToggle(true)
        createVm.save()
        advanceUntilIdle()

        assertTrue(createEvents.contains(AdminEditorEvent.Saved(isEdit = false)))
        val created = adminRepo.observeAdminResources().first().firstOrNull { it.titleEn == "Rust CLI Toolkit" }
        assertTrue(created != null)
        assertEquals("Rust CLI ಟೂಲ್‌ಕಿಟ್", created!!.titleKn)
        assertEquals(149.50, created.priceInr, 0.001)
        assertEquals("https://github.com/hackbits/rust-cli", created.externalUrl)
        assertTrue(created.isPublished)

        createJob.cancel()
        createEventJob.cancel()

        // 2. Edit Mode preloads resource and patches update
        val editVm = AdminResourceEditorViewModel(created.id, authRepo, profileRepo, adminRepo, catRepo)
        val editJob = launch { editVm.uiState.collect {} }
        val editEvents = mutableListOf<AdminEditorEvent>()
        val editEventJob = launch { editVm.events.collect { editEvents.add(it) } }
        advanceUntilIdle()

        assertTrue(editVm.uiState.value.isEditMode)
        assertEquals("Rust CLI Toolkit", editVm.uiState.value.titleEn)
        assertFalse(editVm.uiState.value.isFree)

        editVm.onTitleEnChange("Rust CLI Toolkit v2")
        editVm.onFreeToggle(true)
        editVm.save()
        advanceUntilIdle()

        assertTrue(editEvents.contains(AdminEditorEvent.Saved(isEdit = true)))
        val updated = adminRepo.observeAdminResources().first().first { it.id == created.id }
        assertEquals("Rust CLI Toolkit v2", updated.titleEn)
        assertTrue(updated.isFree)
        assertEquals(0.0, updated.priceInr, 0.001)

        editJob.cancel()
        editEventJob.cancel()
        scope.cancel()
    }

    private class MutableNetwork(var online: Boolean) : NetworkStatusProvider {
        override fun isOnline(): Boolean = online
    }

    private class InMemorySessionStore : AuthSessionStore {
        private val flow = MutableStateFlow<PersistedAuthSession?>(null)
        override val authSessionFlow: Flow<PersistedAuthSession?> = flow
        override suspend fun saveAuthSession(session: PersistedAuthSession) {
            flow.value = session
        }

        override suspend fun clearAuthSession() {
            flow.value = null
        }
    }

    private class FakeAdminAuthApi : SupabaseAuthApi {
        var nextUserId: String = "learner_user"

        override suspend fun signUp(body: AuthSignUpRequestDto): Response<AuthSessionResponseDto> =
            Response.success(AuthSessionResponseDto())

        override suspend fun signInWithPassword(body: AuthSignInRequestDto): Response<AuthSessionResponseDto> =
            Response.success(
                AuthSessionResponseDto(
                    accessToken = "token_$nextUserId",
                    refreshToken = "refresh_$nextUserId",
                    expiresAt = 9999999999L,
                    user = AuthUserDto(id = nextUserId, email = body.email),
                ),
            )

        override suspend fun refreshSession(body: AuthRefreshRequestDto): Response<AuthSessionResponseDto> =
            Response.success(AuthSessionResponseDto())

        override suspend fun signOut(bearer: String): Response<Unit> = Response.success(Unit)
        override suspend fun getUser(bearer: String): Response<AuthUserDto> =
            Response.success(AuthUserDto(id = nextUserId))
        override suspend fun recoverPassword(
            redirectTo: String,
            body: com.example.data.remote.AuthRecoverRequestDto,
        ): Response<Unit> = Response.success(Unit)
    }

    private class AdminFakePostgrestApi : SupabasePostgrestApi {
        var createCalls: Int = 0
        private var nextGeneratedId = 1

        private val categories = listOf(
            CategoryDto(2L, "youtube-videos", "video", "YouTube Videos", "ಯೂಟ್ಯೂಬ್ ವೀಡಿಯೊಗಳು", sortOrder = 1, isPublished = true),
            CategoryDto(3L, "tools", "tool", "Tools", "ಟೂಲ್ಸ್", sortOrder = 2, isPublished = true),
            CategoryDto(4L, "ebooks", "ebook", "eBooks", "ಇ-ಪುಸ್ತಕಗಳು", sortOrder = 3, isPublished = true),
            CategoryDto(5L, "applications", "application", "Applications", "ಅಪ್ಲಿಕೇಶನ್‌ಗಳು", sortOrder = 4, isPublished = true),
        )

        private val resources = mutableListOf(
            ResourceDto(
                id = "res_video_pub",
                categoryId = 2L,
                contentType = "video",
                title = "Compose Basics",
                titleEn = "Compose Basics",
                titleKn = "Compose ಮೂಲಭೂತಗಳು",
                priceInr = 0.0,
                isPublished = true,
                createdAt = "2026-12-06T09:00:00Z",
            ),
            ResourceDto(
                id = "res_ebook_pub",
                categoryId = 4L,
                contentType = "ebook",
                title = "Security Handbook",
                titleEn = "Security Handbook",
                titleKn = "ಭದ್ರತಾ ಕೈಪಿಡಿ",
                priceInr = 199.0,
                isPublished = true,
                createdAt = "2026-12-05T09:00:00Z",
            ),
            ResourceDto(
                id = "res_tool_draft",
                categoryId = 3L,
                contentType = "tool",
                title = "PortScan Draft",
                titleEn = "PortScan Draft",
                titleKn = "PortScan ಡ್ರಾಫ್ಟ್",
                priceInr = 0.0,
                isPublished = false,
                createdAt = "2026-12-04T09:00:00Z",
            ),
            ResourceDto(
                id = "res_app_draft",
                categoryId = 5L,
                contentType = "application",
                title = "Kannada Dev Notes App",
                titleEn = "Kannada Dev Notes App",
                titleKn = "ಕನ್ನಡ ಡೆವ್ ನೋಟ್ಸ್ ಆ್ಯಪ್",
                priceInr = 49.0,
                isPublished = false,
                createdAt = "2026-12-03T09:00:00Z",
            ),
        )

        private val profiles = mapOf(
            "learner_user" to ProfileDto(
                id = "learner_user",
                displayName = "Learner",
                email = "learner@example.com",
                role = "learner",
            ),
            "admin_user" to ProfileDto(
                id = "admin_user",
                displayName = "Admin Editor",
                email = "admin@hackbitskannada.in",
                role = "admin",
            ),
        )

        private fun isAdminBearer(bearer: String): Boolean = bearer == "Bearer token_admin_user"

        override suspend fun getPublishedCategories(
            select: String,
            isPublished: String,
            order: String,
        ): Response<List<CategoryDto>> = Response.success(categories.filter { it.isPublished == true })

        override suspend fun getPublishedResources(
            select: String,
            isPublished: String,
            order: String,
        ): Response<List<ResourceDto>> = Response.success(resources.filter { it.isPublished == true })

        override suspend fun getPublishedResourceById(
            select: String,
            idFilter: String,
            isPublished: String,
            limit: Int,
        ): Response<List<ResourceDto>> {
            val id = idFilter.removePrefix("eq.")
            return Response.success(resources.filter { it.id == id && it.isPublished == true })
        }

        override suspend fun getProfile(
            bearer: String,
            select: String,
            idFilter: String,
            limit: Int,
        ): Response<List<ProfileDto>> {
            val id = idFilter.removePrefix("eq.")
            return Response.success(listOfNotNull(profiles[id]))
        }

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
        ): Response<List<ResourceDto>> {
            if (!isAdminBearer(bearer)) {
                return Response.error(403, """{"message":"RLS denied"}""".toResponseBody("application/json".toMediaType()))
            }
            return Response.success(resources.toList())
        }

        override suspend fun getAllCategoriesForAdmin(
            bearer: String,
            select: String,
            order: String,
        ): Response<List<CategoryDto>> {
            if (!isAdminBearer(bearer)) {
                return Response.error(403, """{"message":"RLS denied"}""".toResponseBody("application/json".toMediaType()))
            }
            return Response.success(categories)
        }

        override suspend fun createResource(
            bearer: String,
            body: AdminResourceWriteDto,
        ): Response<List<ResourceDto>> {
            if (!isAdminBearer(bearer)) {
                return Response.error(403, """{"message":"RLS denied"}""".toResponseBody("application/json".toMediaType()))
            }
            createCalls++
            val newDto = ResourceDto(
                id = "created_uuid_${nextGeneratedId++}",
                categoryId = body.categoryId,
                contentType = body.contentType,
                title = body.title,
                titleEn = body.titleEn,
                titleKn = body.titleKn,
                description = body.description,
                descriptionEn = body.descriptionEn,
                descriptionKn = body.descriptionKn,
                thumbnailUrl = body.thumbnailUrl,
                externalUrl = body.externalUrl,
                contentUrl = body.contentUrl,
                priceInr = body.priceInr,
                isPublished = body.isPublished,
                createdAt = "2026-12-07T10:00:00Z",
            )
            resources.add(0, newDto)
            return Response.success(listOf(newDto))
        }

        override suspend fun updateResource(
            bearer: String,
            idFilter: String,
            body: AdminResourceWriteDto,
        ): Response<List<ResourceDto>> {
            if (!isAdminBearer(bearer)) {
                return Response.error(403, """{"message":"RLS denied"}""".toResponseBody("application/json".toMediaType()))
            }
            val id = idFilter.removePrefix("eq.")
            val idx = resources.indexOfFirst { it.id == id }
            if (idx < 0) return Response.success(emptyList())
            val updated = resources[idx].copy(
                categoryId = body.categoryId,
                contentType = body.contentType,
                title = body.title,
                titleEn = body.titleEn,
                titleKn = body.titleKn,
                description = body.description,
                descriptionEn = body.descriptionEn,
                descriptionKn = body.descriptionKn,
                thumbnailUrl = body.thumbnailUrl,
                externalUrl = body.externalUrl,
                contentUrl = body.contentUrl,
                priceInr = body.priceInr,
                isPublished = body.isPublished,
            )
            resources[idx] = updated
            return Response.success(listOf(updated))
        }

        override suspend fun setResourcePublished(
            bearer: String,
            idFilter: String,
            body: AdminResourcePublishPatchDto,
        ): Response<List<ResourceDto>> {
            if (!isAdminBearer(bearer)) {
                return Response.error(403, """{"message":"RLS denied"}""".toResponseBody("application/json".toMediaType()))
            }
            val id = idFilter.removePrefix("eq.")
            val idx = resources.indexOfFirst { it.id == id }
            if (idx < 0) return Response.success(emptyList())
            val updated = resources[idx].copy(isPublished = body.isPublished)
            resources[idx] = updated
            return Response.success(listOf(updated))
        }

        override suspend fun deleteResource(
            bearer: String,
            idFilter: String,
        ): Response<Unit> {
            if (!isAdminBearer(bearer)) {
                return Response.error(403, """{"message":"RLS denied"}""".toResponseBody("application/json".toMediaType()))
            }
            val id = idFilter.removePrefix("eq.")
            resources.removeAll { it.id == id }
            return Response.success(Unit)
        }
    }
}
