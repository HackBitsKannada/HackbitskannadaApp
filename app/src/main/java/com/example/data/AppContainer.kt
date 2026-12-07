package com.example.data

import android.content.Context
import com.example.data.local.PreferencesStorage
import com.example.data.remote.AndroidNetworkStatusProvider
import com.example.data.remote.NetworkStatusProvider
import com.example.data.remote.SupabaseClientBundle
import com.example.data.remote.SupabaseConfig
import com.example.data.repositories.LibraryRepositoryImpl
import com.example.data.repositories.SupabaseAdminRepositoryImpl
import com.example.data.repositories.SupabaseAuthRepositoryImpl
import com.example.data.repositories.SupabaseBookmarkRepositoryImpl
import com.example.data.repositories.SupabaseCategoryRepositoryImpl
import com.example.data.repositories.SupabaseProfileRepositoryImpl
import com.example.data.repositories.SupabaseResourceRepositoryImpl
import com.example.data.repositories.UserPreferencesRepositoryImpl
import com.example.domain.repositories.AdminResourceRepository
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.BookmarkRepository
import com.example.domain.repositories.CategoryRepository
import com.example.domain.repositories.ContentRepository
import com.example.domain.repositories.LibraryRepository
import com.example.domain.repositories.ProfileRepository
import com.example.domain.repositories.UserPreferencesRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferencesStorage: PreferencesStorage = PreferencesStorage(appContext)
    val networkStatusProvider: NetworkStatusProvider = AndroidNetworkStatusProvider(appContext)
    val supabaseConfig: SupabaseConfig = SupabaseConfig.fromClientConfig()
    val supabaseClient: SupabaseClientBundle = SupabaseClientBundle.create(supabaseConfig)

    val authRepository: AuthRepository = SupabaseAuthRepositoryImpl(
        client = supabaseClient,
        sessionStore = preferencesStorage,
        networkStatus = networkStatusProvider,
    )

    val profileRepository: ProfileRepository = SupabaseProfileRepositoryImpl(
        client = supabaseClient,
        authRepository = authRepository,
        networkStatus = networkStatusProvider,
    )

    val categoryRepository: CategoryRepository = SupabaseCategoryRepositoryImpl(
        client = supabaseClient,
        networkStatus = networkStatusProvider,
    )

    val contentRepository: ContentRepository = SupabaseResourceRepositoryImpl(
        client = supabaseClient,
        authRepository = authRepository,
        networkStatus = networkStatusProvider,
    )

    val bookmarkRepository: BookmarkRepository = SupabaseBookmarkRepositoryImpl(
        client = supabaseClient,
        authRepository = authRepository,
        networkStatus = networkStatusProvider,
    )

    val adminResourceRepository: AdminResourceRepository = SupabaseAdminRepositoryImpl(
        client = supabaseClient,
        authRepository = authRepository,
        profileRepository = profileRepository,
        contentRepository = contentRepository,
        networkStatus = networkStatusProvider,
    )

    val libraryRepository: LibraryRepository = LibraryRepositoryImpl(preferencesStorage)
    val userPreferencesRepository: UserPreferencesRepository = UserPreferencesRepositoryImpl(preferencesStorage)
}
