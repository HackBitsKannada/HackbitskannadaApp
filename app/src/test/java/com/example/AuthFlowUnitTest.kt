package com.example

import com.example.data.local.AuthSessionStore
import com.example.data.local.PersistedAuthSession
import com.example.data.remote.AdminResourcePublishPatchDto
import com.example.data.remote.AdminResourceWriteDto
import com.example.data.remote.AuthRecoverRequestDto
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
import com.example.presentation.viewmodels.AuthEvent
import com.example.presentation.viewmodels.AuthScreenError
import com.example.presentation.viewmodels.AuthViewModel
import com.example.presentation.viewmodels.SubmitVisualState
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class AuthFlowUnitTest {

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
    fun registration_validatesFieldsAndConfirmPasswordMismatch() = runTest(testDispatcher) {
        val harness = Harness()
        try {
            val vm = harness.createViewModel()

            vm.signUp(fullName = "  ", email = "a@b.com", password = "secret1", confirmPassword = "secret1")
            assertEquals(AuthScreenError.EmptyFullName, vm.uiState.value.formError)

            vm.signUp(fullName = "Kiran", email = "invalid-email", password = "secret1", confirmPassword = "secret1")
            assertEquals(AuthScreenError.InvalidEmail, vm.uiState.value.formError)

            vm.signUp(fullName = "Kiran", email = "kiran@example.com", password = "123", confirmPassword = "123")
            assertEquals(AuthScreenError.ShortPassword, vm.uiState.value.formError)

            vm.signUp(fullName = "Kiran", email = "kiran@example.com", password = "password1", confirmPassword = "password2")
            assertEquals(AuthScreenError.PasswordsDoNotMatch, vm.uiState.value.formError)
            assertEquals(0, harness.authApi.signUpCalls)
        } finally {
            harness.dispose()
        }
    }

    @Test
    fun registration_withEmailConfirmation_emitsConfirmationNotice() = runTest(testDispatcher) {
        val harness = Harness()
        try {
            harness.authApi.requireEmailConfirmation = true
            val vm = harness.createViewModel()
            val events = mutableListOf<AuthEvent>()
            val job = launch { vm.events.collect { events.add(it) } }

            vm.signUp(
                fullName = "Kiran",
                email = "kiran@example.com",
                password = "password1",
                confirmPassword = "password1",
            )
            advanceUntilIdle()

            assertEquals("kiran@example.com", vm.uiState.value.confirmationNoticeEmail)
            assertFalse(harness.authRepository.observeSession().first().isAuthenticated)
            assertTrue(events.any { it == AuthEvent.CheckConfirmationEmail("kiran@example.com") })
            job.cancel()
        } finally {
            harness.dispose()
        }
    }

    @Test
    fun login_withInvalidCredentials_exposesFriendlyError() = runTest(testDispatcher) {
        val harness = Harness()
        try {
            harness.authApi.signInErrorBody = """{"error_description":"Invalid login credentials"}"""
            val vm = harness.createViewModel()
            val events = mutableListOf<AuthEvent>()
            val job = launch { vm.events.collect { events.add(it) } }

            vm.signIn(email = "learner@example.com", password = "wrongpassword")
            advanceUntilIdle()

            val error = vm.uiState.value.formError
            assertTrue(error is AuthScreenError.Remote)
            assertTrue((error as AuthScreenError.Remote).message.contains("Incorrect email or password"))
            assertFalse(harness.authRepository.observeSession().first().isAuthenticated)
            assertTrue(events.any { it is AuthEvent.Error })
            job.cancel()
        } finally {
            harness.dispose()
        }
    }

    @Test
    fun login_rememberSessionTruePersistsAcrossRestart_falseIsEphemeral() = runTest(testDispatcher) {
        val harness = Harness()
        try {
            val vm = harness.createViewModel()

            // Remember session = true persists into AuthSessionStore
            vm.setRememberSession(true)
            vm.signIn(email = "learner@example.com", password = "password123")
            advanceUntilIdle()

            assertTrue(harness.authRepository.observeSession().first().isAuthenticated)
            assertNotNull(harness.sessionStore.storedFlow.value)

            // Simulate app restart with new AuthRepository backed by the same AuthSessionStore
            val restartedRepo = harness.createAuthRepository()
            val restoredState = restartedRepo.observeSession().first()
            assertTrue(restoredState.isAuthenticated)
            assertEquals("learner_user", restoredState.userId)

            // Logout clears both persisted and volatile sessions
            restartedRepo.signOut()
            advanceUntilIdle()
            assertFalse(restartedRepo.observeSession().first().isAuthenticated)
            assertNull(harness.sessionStore.storedFlow.value)

            // Remember session = false keeps active session in memory only
            val vm2 = harness.createViewModel()
            vm2.setRememberSession(false)
            vm2.signIn(email = "learner@example.com", password = "password123")
            advanceUntilIdle()

            assertTrue(harness.authRepository.observeSession().first().isAuthenticated)
            assertNull(harness.sessionStore.storedFlow.value)

            val repoAfterColdRestart = harness.createAuthRepository()
            assertFalse(repoAfterColdRestart.observeSession().first().isAuthenticated)
        } finally {
            harness.dispose()
        }
    }

    @Test
    fun login_routesAdminVsLearnerBasedOnProfilesRole() = runTest(testDispatcher) {
        val harness = Harness()
        try {
            // Admin sign in
            harness.authApi.nextUserId = "admin_user"
            val adminVm = harness.createViewModel(redirectToAdmin = true)
            val adminEvents = mutableListOf<AuthEvent>()
            val adminJob = launch { adminVm.events.collect { adminEvents.add(it) } }

            adminVm.signIn(email = "admin@hackbitskannada.in", password = "password123")
            advanceUntilIdle()

            val adminSignedIn = adminEvents.filterIsInstance<AuthEvent.SignedIn>().single()
            assertTrue(adminSignedIn.isAdmin)
            assertTrue(adminSignedIn.redirectToAdmin)
            adminJob.cancel()

            // Logout and sign in as Learner
            harness.authRepository.signOut()
            harness.authApi.nextUserId = "learner_user"
            val learnerVm = harness.createViewModel(redirectToAdmin = true)
            val learnerEvents = mutableListOf<AuthEvent>()
            val learnerJob = launch { learnerVm.events.collect { learnerEvents.add(it) } }

            learnerVm.signIn(email = "learner@example.com", password = "password123")
            advanceUntilIdle()

            val learnerSignedIn = learnerEvents.filterIsInstance<AuthEvent.SignedIn>().single()
            assertFalse(learnerSignedIn.isAdmin)
            assertTrue(learnerSignedIn.redirectToAdmin)
            learnerJob.cancel()
        } finally {
            harness.dispose()
        }
    }

    @Test
    fun forgotPassword_sendsResetWithProductionRedirectUrl() = runTest(testDispatcher) {
        val harness = Harness()
        try {
            val vm = harness.createViewModel()
            val events = mutableListOf<AuthEvent>()
            val job = launch { vm.events.collect { events.add(it) } }

            vm.sendPasswordReset("bad-email")
            assertEquals(AuthScreenError.InvalidEmail, vm.uiState.value.formError)
            assertEquals(0, harness.authApi.recoverCalls)

            vm.sendPasswordReset("learner@example.com")
            advanceUntilIdle()

            assertEquals(1, harness.authApi.recoverCalls)
            assertEquals("learner@example.com", vm.uiState.value.passwordResetSentEmail)
            val redirectUrl = harness.authApi.lastRecoverRedirectTo.orEmpty()
            assertTrue(redirectUrl.startsWith("https://"))
            assertFalse(redirectUrl.contains("localhost"))
            assertFalse(redirectUrl.contains("127.0.0.1"))
            assertTrue(events.any { it == AuthEvent.PasswordResetSent("learner@example.com") })
            job.cancel()
        } finally {
            harness.dispose()
        }
    }

    @Test
    fun forgotPassword_offline_surfacesOfflineState() = runTest(testDispatcher) {
        val harness = Harness(online = false)
        try {
            val vm = harness.createViewModel()
            val events = mutableListOf<AuthEvent>()
            val job = launch { vm.events.collect { events.add(it) } }

            vm.sendPasswordReset("learner@example.com")
            advanceUntilIdle()

            assertEquals(AuthScreenError.Offline, vm.uiState.value.formError)
            assertTrue(events.contains(AuthEvent.Offline))
            job.cancel()
        } finally {
            harness.dispose()
        }
    }

    @Test
    fun passwordStrength_evaluatesLengthUppercaseDigitAndSymbol() {
        val empty = AuthViewModel.evaluatePasswordStrength("")
        assertEquals(0, empty.score)
        assertFalse(empty.hasMinLength)
        assertFalse(empty.hasUppercase)
        assertFalse(empty.hasDigit)
        assertFalse(empty.hasSymbol)

        val weak = AuthViewModel.evaluatePasswordStrength("abc")
        assertEquals(0, weak.score)

        val fair = AuthViewModel.evaluatePasswordStrength("abcdefgh")
        assertEquals(1, fair.score)
        assertTrue(fair.hasMinLength)

        val strong = AuthViewModel.evaluatePasswordStrength("Abcdefg1")
        assertEquals(3, strong.score)
        assertTrue(strong.hasMinLength)
        assertTrue(strong.hasUppercase)
        assertTrue(strong.hasDigit)
        assertFalse(strong.hasSymbol)

        val fortress = AuthViewModel.evaluatePasswordStrength("HackBits@2026")
        assertEquals(4, fortress.score)
        assertTrue(fortress.hasMinLength)
        assertTrue(fortress.hasUppercase)
        assertTrue(fortress.hasDigit)
        assertTrue(fortress.hasSymbol)
    }

    @Test
    fun submitStateAndShakeKey_transitionAcrossValidationSuccessAndError() = runTest(testDispatcher) {
        val harness = Harness()
        try {
            val vm = harness.createViewModel(successHoldMs = 0L)
            assertEquals(SubmitVisualState.IDLE, vm.uiState.value.submitState)
            assertEquals(0, vm.uiState.value.validationShakeKey)

            vm.signIn(email = "invalid-email", password = "password123")
            assertEquals(SubmitVisualState.ERROR, vm.uiState.value.submitState)
            assertEquals(1, vm.uiState.value.validationShakeKey)

            vm.clearError()
            assertEquals(SubmitVisualState.IDLE, vm.uiState.value.submitState)
            assertNull(vm.uiState.value.formError)

            vm.signIn(email = "learner@example.com", password = "password123")
            advanceUntilIdle()
            assertEquals(SubmitVisualState.SUCCESS, vm.uiState.value.submitState)
        } finally {
            harness.dispose()
        }
    }

    @Test
    fun login_missingOrFailingProfileRow_safelyDefaultsToLearner() = runTest(testDispatcher) {
        val harness = Harness()
        try {
            harness.authApi.nextUserId = "missing_profile_user"
            val vm1 = harness.createViewModel(redirectToAdmin = true, successHoldMs = 0L)
            val events1 = mutableListOf<AuthEvent>()
            val job1 = launch { vm1.events.collect { events1.add(it) } }

            vm1.signIn(email = "newuser@example.com", password = "password123")
            advanceUntilIdle()

            val signedIn1 = events1.filterIsInstance<AuthEvent.SignedIn>().single()
            assertFalse(signedIn1.isAdmin)
            job1.cancel()

            harness.authRepository.signOut()
            harness.authApi.nextUserId = "admin_user"
            harness.postgrestApi.profileGetErrorCode = 500
            val vm2 = harness.createViewModel(redirectToAdmin = true, successHoldMs = 0L)
            val events2 = mutableListOf<AuthEvent>()
            val job2 = launch { vm2.events.collect { events2.add(it) } }

            vm2.signIn(email = "admin@hackbitskannada.in", password = "password123")
            advanceUntilIdle()

            val signedIn2 = events2.filterIsInstance<AuthEvent.SignedIn>().single()
            assertFalse(signedIn2.isAdmin)
            job2.cancel()
        } finally {
            harness.dispose()
        }
    }

    @Test
    fun updateProfile_preservesAdminRoleWhenUpsertReturnsEmptyBody() = runTest(testDispatcher) {
        val harness = Harness()
        try {
            harness.authApi.nextUserId = "admin_user"
            harness.authRepository.signInWithEmail("admin@hackbitskannada.in", "password123", rememberSession = true)
            harness.profileRepository.refreshProfile().getOrThrow()

            val updated = harness.profileRepository.updateProfile(
                displayName = "Admin Updated",
                handle = "admin_hb",
                bioEn = "Maintainer",
                bioKn = "ನಿರ್ವಾಹಕರು",
            ).getOrThrow()

            assertEquals("admin", updated.role)
            assertTrue(updated.isAdmin)
            assertEquals("Admin Updated", updated.displayName)
        } finally {
            harness.dispose()
        }
    }

    private inner class Harness(online: Boolean = true) {
        private val scope = CoroutineScope(SupervisorJob() + testDispatcher)
        val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val config = SupabaseConfig(
            "https://example.supabase.co",
            "sb_publishable_test_key",
        )
        val networkStatus = object : NetworkStatusProvider {
            override fun isOnline(): Boolean = online
        }
        val sessionStore = InMemoryAuthSessionStore()
        val authApi = FakePhase2AuthApi()
        val postgrestApi = FakePhase2PostgrestApi()
        val bundle = SupabaseClientBundle(
            config = config,
            authApi = authApi,
            postgrestApi = postgrestApi,
            storageApi = null,
            moshi = moshi,
        )
        val authRepository = createAuthRepository()
        val profileRepository = SupabaseProfileRepositoryImpl(
            bundle,
            authRepository,
            networkStatus,
            scope,
        )
        val bookmarkRepository = SupabaseBookmarkRepositoryImpl(
            bundle,
            authRepository,
            networkStatus,
            scope,
        )

        fun createAuthRepository() = SupabaseAuthRepositoryImpl(
            client = bundle,
            sessionStore = sessionStore,
            networkStatus = networkStatus,
            currentTimeSec = { 1000L },
        )

        fun createViewModel(
            redirectToAdmin: Boolean = false,
            successHoldMs: Long = 0L,
        ) = AuthViewModel(
            isSupabaseConfigured = true,
            redirectToAdmin = redirectToAdmin,
            authRepository = authRepository,
            profileRepository = profileRepository,
            bookmarkRepository = bookmarkRepository,
            successHoldMs = successHoldMs,
        )

        fun dispose() {
            scope.cancel()
        }
    }

    private class InMemoryAuthSessionStore : AuthSessionStore {
        val storedFlow = MutableStateFlow<PersistedAuthSession?>(null)
        override val authSessionFlow: Flow<PersistedAuthSession?> = storedFlow

        override suspend fun saveAuthSession(session: PersistedAuthSession) {
            storedFlow.value = session
        }

        override suspend fun clearAuthSession() {
            storedFlow.value = null
        }
    }

    private class FakePhase2AuthApi : SupabaseAuthApi {
        var nextUserId: String = "learner_user"
        var requireEmailConfirmation: Boolean = false
        var signInErrorBody: String? = null
        var signUpCalls: Int = 0
        var recoverCalls: Int = 0
        var lastRecoverRedirectTo: String? = null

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
                        accessToken = "token_$nextUserId",
                        refreshToken = "refresh_$nextUserId",
                        expiresAt = 9999999999L,
                        user = AuthUserDto(id = nextUserId, email = body.email),
                    ),
                )
            }
        }

        override suspend fun signInWithPassword(body: AuthSignInRequestDto): Response<AuthSessionResponseDto> {
            signInErrorBody?.let { err ->
                return Response.error(400, err.toResponseBody("application/json".toMediaType()))
            }
            return Response.success(
                AuthSessionResponseDto(
                    accessToken = "token_$nextUserId",
                    refreshToken = "refresh_$nextUserId",
                    expiresAt = 9999999999L,
                    user = AuthUserDto(id = nextUserId, email = body.email),
                ),
            )
        }

        override suspend fun refreshSession(body: AuthRefreshRequestDto): Response<AuthSessionResponseDto> =
            Response.success(
                AuthSessionResponseDto(
                    accessToken = "token_$nextUserId",
                    refreshToken = "refresh_$nextUserId",
                    expiresAt = 9999999999L,
                    user = AuthUserDto(id = nextUserId, email = "$nextUserId@example.com"),
                ),
            )

        override suspend fun signOut(bearer: String): Response<Unit> = Response.success(Unit)

        override suspend fun getUser(bearer: String): Response<AuthUserDto> =
            Response.success(AuthUserDto(id = nextUserId, email = "$nextUserId@example.com"))

        override suspend fun recoverPassword(
            redirectTo: String,
            body: AuthRecoverRequestDto,
        ): Response<Unit> {
            recoverCalls++
            lastRecoverRedirectTo = redirectTo
            return Response.success(Unit)
        }
    }

    private class FakePhase2PostgrestApi : SupabasePostgrestApi {
        var profileGetErrorCode: Int? = null
        private val profiles = mapOf(
            "learner_user" to ProfileDto(
                id = "learner_user",
                displayName = "Learner User",
                email = "learner@example.com",
                role = "learner",
            ),
            "admin_user" to ProfileDto(
                id = "admin_user",
                displayName = "Admin User",
                email = "admin@hackbitskannada.in",
                role = "admin",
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
        ): Response<List<ResourceDto>> = Response.success(emptyList())

        override suspend fun getPublishedResourceById(
            select: String,
            idFilter: String,
            isPublished: String,
            limit: Int,
        ): Response<List<ResourceDto>> = Response.success(emptyList())

        override suspend fun getProfile(
            bearer: String,
            select: String,
            idFilter: String,
            limit: Int,
        ): Response<List<ProfileDto>> {
            profileGetErrorCode?.let { code ->
                return Response.error(code, "{}".toResponseBody("application/json".toMediaType()))
            }
            val uid = idFilter.removePrefix("eq.")
            return Response.success(listOfNotNull(profiles[uid]))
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
        ): Response<List<ResourceDto>> = Response.error(403, "{}".toResponseBody("application/json".toMediaType()))

        override suspend fun getAllCategoriesForAdmin(
            bearer: String,
            select: String,
            order: String,
        ): Response<List<CategoryDto>> = Response.error(403, "{}".toResponseBody("application/json".toMediaType()))

        override suspend fun createResource(
            bearer: String,
            body: AdminResourceWriteDto,
        ): Response<List<ResourceDto>> = Response.error(403, "{}".toResponseBody("application/json".toMediaType()))

        override suspend fun updateResource(
            bearer: String,
            idFilter: String,
            body: AdminResourceWriteDto,
        ): Response<List<ResourceDto>> = Response.error(403, "{}".toResponseBody("application/json".toMediaType()))

        override suspend fun setResourcePublished(
            bearer: String,
            idFilter: String,
            body: AdminResourcePublishPatchDto,
        ): Response<List<ResourceDto>> = Response.error(403, "{}".toResponseBody("application/json".toMediaType()))

        override suspend fun deleteResource(
            bearer: String,
            idFilter: String,
        ): Response<Unit> = Response.error(403, "{}".toResponseBody("application/json".toMediaType()))
    }
}
