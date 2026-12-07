package com.example

import com.example.data.local.SampleCatalogDataSource
import com.example.data.repositories.ContentRepositoryImpl
import com.example.domain.models.ContentItem
import com.example.domain.models.ContentType
import com.example.domain.models.DifficultyLevel
import com.example.domain.models.EditorialNotification
import com.example.domain.models.LibraryState
import com.example.domain.models.TechTrack
import com.example.domain.models.BackendFailure
import com.example.domain.repositories.BookmarkRepository
import com.example.domain.repositories.ContentRepository
import com.example.domain.repositories.LibraryRepository
import com.example.presentation.viewmodels.CategoryViewModel
import com.example.presentation.viewmodels.DetailViewModel
import com.example.presentation.viewmodels.ExploreViewModel
import com.example.presentation.viewmodels.LanguageFilter
import com.example.presentation.viewmodels.PriceFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `catalog contains all four explore categories`() = runTest(testDispatcher) {
        val repo = ContentRepositoryImpl()
        val all = repo.observeAllContent().first()
        assertTrue(all.any { it.type == ContentType.VIDEO })
        assertTrue(all.any { it.type == ContentType.TOOL })
        assertTrue(all.any { it.type == ContentType.EBOOK })
        assertTrue(all.any { it.type == ContentType.APPLICATION })
    }

    @Test
    fun `search matches both English and Kannada content`() = runTest(testDispatcher) {
        val repo = ContentRepositoryImpl()
        val kotlinMatches = repo.searchContent("Kotlin").first()
        val kannadaMatches = repo.searchContent("ಕನ್ನಡ").first()
        assertTrue(kotlinMatches.isNotEmpty())
        assertTrue(kannadaMatches.isNotEmpty())
    }

    @Test
    fun `featured editorial item exists and has highlights`() = runTest(testDispatcher) {
        val repo = ContentRepositoryImpl()
        val featured = repo.observeAllContent().first().firstOrNull { it.isFeaturedEditorial }
        assertNotNull(featured)
        assertTrue(featured!!.highlightsEn.isNotEmpty())
        assertTrue(featured.highlightsKn.isNotEmpty())
        assertEquals("ed_compose_arch", featured.id)
    }

    @Test
    fun `category viewmodel filters by price language level and resets cleanly`() = runTest(testDispatcher) {
        val contentRepo = ContentRepositoryImpl()
        val libraryRepo = InMemoryLibraryRepository()
        val bookmarkRepo = InMemoryBookmarkRepository()
        val viewModel = CategoryViewModel(ContentType.EBOOK, contentRepo, libraryRepo, bookmarkRepo)

        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        val initial = viewModel.uiState.value
        assertFalse(initial.isLoading)
        assertTrue(initial.items.isNotEmpty())

        viewModel.selectPriceFilter(PriceFilter.PRO)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.items.all { !it.isFree })

        viewModel.selectLanguageFilter(LanguageFilter.KANNADA)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.items.isNotEmpty())

        viewModel.selectLevelFilter(DifficultyLevel.ADVANCED)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.items.isEmpty())

        viewModel.resetFilters()
        advanceUntilIdle()
        assertEquals(initial.items.size, viewModel.uiState.value.items.size)

        collectJob.cancel()
    }

    @Test
    fun `category viewmodel exposes error state when refresh fails`() = runTest(testDispatcher) {
        val failingRepo = object : ContentRepository {
            private val backing = ContentRepositoryImpl()
            override fun observeAllContent(): Flow<List<ContentItem>> = backing.observeAllContent()
            override fun observeByCategory(type: ContentType): Flow<List<ContentItem>> = backing.observeByCategory(type)
            override fun observeByTrack(track: TechTrack): Flow<List<ContentItem>> = backing.observeByTrack(track)
            override fun observeContentById(id: String): Flow<ContentItem?> = backing.observeContentById(id)
            override fun searchContent(query: String): Flow<List<ContentItem>> = backing.searchContent(query)
            override fun observeNotifications(): Flow<List<EditorialNotification>> = backing.observeNotifications()
            override suspend fun markAllNotificationsRead() = backing.markAllNotificationsRead()
            override suspend fun refreshCatalog(): Result<Unit> = Result.failure(IllegalStateException("Network unavailable"))
        }

        val viewModel = CategoryViewModel(
            ContentType.TOOL,
            failingRepo,
            InMemoryLibraryRepository(),
            InMemoryBookmarkRepository(),
        )
        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Network unavailable", viewModel.uiState.value.errorMessage)

        collectJob.cancel()
    }

    @Test
    fun `explore viewmodel toggles bookmarks and filters categories`() = runTest(testDispatcher) {
        val contentRepo = ContentRepositoryImpl()
        val libraryRepo = InMemoryLibraryRepository()
        val bookmarkRepo = InMemoryBookmarkRepository()
        val categoryRepo = object : com.example.domain.repositories.CategoryRepository {
            override fun observeCategories() = MutableStateFlow(emptyList<com.example.domain.models.CategoryRecord>())
            override fun observeLoadState() = MutableStateFlow(com.example.domain.models.ResourceLoadState.Ready)
            override suspend fun refreshPublishedCategories() = Result.success(emptyList<com.example.domain.models.CategoryRecord>())
        }
        val viewModel = ExploreViewModel(contentRepo, categoryRepo, libraryRepo, bookmarkRepo)

        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectCategory(ContentType.TOOL)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.filteredItems.all { it.type == ContentType.TOOL })

        val toolId = viewModel.uiState.value.filteredItems.first().id
        val wasBookmarked = viewModel.uiState.value.bookmarkedIds.contains(toolId)
        viewModel.toggleBookmark(toolId)
        advanceUntilIdle()
        assertEquals(!wasBookmarked, viewModel.uiState.value.bookmarkedIds.contains(toolId))

        collectJob.cancel()
    }

    @Test
    fun `detail viewmodel marks unknown id as not found`() = runTest(testDispatcher) {
        val failingMissingRepo = object : ContentRepository {
            private val backing = ContentRepositoryImpl()
            override fun observeAllContent(): Flow<List<ContentItem>> = backing.observeAllContent()
            override fun observeByCategory(type: ContentType): Flow<List<ContentItem>> = backing.observeByCategory(type)
            override fun observeByTrack(track: TechTrack): Flow<List<ContentItem>> = backing.observeByTrack(track)
            override fun observeContentById(id: String): Flow<ContentItem?> = backing.observeContentById(id)
            override fun searchContent(query: String): Flow<List<ContentItem>> = backing.searchContent(query)
            override fun observeNotifications(): Flow<List<EditorialNotification>> = backing.observeNotifications()
            override suspend fun markAllNotificationsRead() = backing.markAllNotificationsRead()
            override suspend fun refreshCatalog(): Result<Unit> = Result.success(Unit)
            override suspend fun fetchResourceById(id: String): Result<ContentItem> =
                Result.failure(BackendFailure.NotFound("Missing"))
        }
        val viewModel = DetailViewModel(
            contentId = "non_existent_id",
            contentRepository = failingMissingRepo,
            libraryRepository = InMemoryLibraryRepository(),
            bookmarkRepository = InMemoryBookmarkRepository(),
        )
        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isNotFound)

        collectJob.cancel()
    }

    private class InMemoryLibraryRepository : LibraryRepository {
        private val state = MutableStateFlow(
            LibraryState(
                purchasedIds = SampleCatalogDataSource.defaultPurchasedIds,
                downloadedIds = SampleCatalogDataSource.defaultDownloadedIds,
                savedIds = SampleCatalogDataSource.defaultSavedIds,
                bookmarkedIds = SampleCatalogDataSource.defaultBookmarkedIds,
            ),
        )

        override fun observeLibraryState(): Flow<LibraryState> = state

        override suspend fun toggleBookmark(contentId: String): Boolean {
            var added = false
            state.update { current ->
                val next = current.bookmarkedIds.toMutableSet()
                added = if (next.contains(contentId)) {
                    next.remove(contentId)
                    false
                } else {
                    next.add(contentId)
                    true
                }
                current.copy(bookmarkedIds = next)
            }
            return added
        }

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

        override suspend fun markDownloaded(contentId: String) {
            state.update { it.copy(downloadedIds = it.downloadedIds + contentId) }
        }

        override suspend fun addToLibrary(contentId: String) {
            state.update { it.copy(purchasedIds = it.purchasedIds + contentId) }
        }

        override suspend fun recordHistory(contentId: String, progressPercent: Int) = Unit

        override suspend fun clearHistory() {
            state.update { it.copy(history = emptyList()) }
        }
    }

    private class InMemoryBookmarkRepository : BookmarkRepository {
        private val bookmarked = MutableStateFlow(SampleCatalogDataSource.defaultBookmarkedIds)
        override fun observeBookmarkedIds(): Flow<Set<String>> = bookmarked
        override fun observeLastError(): Flow<BackendFailure?> = MutableStateFlow(null)
        override suspend fun syncBookmarks(): Result<Set<String>> = Result.success(bookmarked.value)
        override suspend fun toggleBookmark(contentId: String): Result<Boolean> {
            val next = bookmarked.value.toMutableSet()
            val added = if (next.contains(contentId)) {
                next.remove(contentId)
                false
            } else {
                next.add(contentId)
                true
            }
            bookmarked.value = next
            return Result.success(added)
        }
    }
}
