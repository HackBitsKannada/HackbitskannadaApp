package com.example.data.remote

import com.example.domain.models.BackendFailure
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.TimeUnit

interface SupabaseAuthApi {
    @POST("auth/v1/signup")
    suspend fun signUp(@Body body: AuthSignUpRequestDto): Response<AuthSessionResponseDto>

    @POST("auth/v1/token?grant_type=password")
    suspend fun signInWithPassword(@Body body: AuthSignInRequestDto): Response<AuthSessionResponseDto>

    @POST("auth/v1/token?grant_type=refresh_token")
    suspend fun refreshSession(@Body body: AuthRefreshRequestDto): Response<AuthSessionResponseDto>

    @POST("auth/v1/logout")
    suspend fun signOut(@Header("Authorization") bearer: String): Response<Unit>

    @POST("auth/v1/recover")
    suspend fun recoverPassword(
        @Query("redirect_to") redirectTo: String,
        @Body body: AuthRecoverRequestDto,
    ): Response<Unit>

    @GET("auth/v1/user")
    suspend fun getUser(@Header("Authorization") bearer: String): Response<AuthUserDto>
}

interface SupabasePostgrestApi {
    @GET("rest/v1/categories")
    suspend fun getPublishedCategories(
        @Query("select") select: String = "*",
        @Query("is_published") isPublished: String = "eq.true",
        @Query("order") order: String = "sort_order.asc",
    ): Response<List<CategoryDto>>

    @GET("rest/v1/resources")
    suspend fun getPublishedResources(
        @Query("select") select: String = "*",
        @Query("is_published") isPublished: String = "eq.true",
        @Query("order") order: String = "created_at.desc",
    ): Response<List<ResourceDto>>

    @GET("rest/v1/resources")
    suspend fun getPublishedResourceById(
        @Query("select") select: String = "*",
        @Query("id") idFilter: String,
        @Query("is_published") isPublished: String = "eq.true",
        @Query("limit") limit: Int = 1,
    ): Response<List<ResourceDto>>

    @GET("rest/v1/profiles")
    suspend fun getProfile(
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
        @Query("id") idFilter: String,
        @Query("limit") limit: Int = 1,
    ): Response<List<ProfileDto>>

    @Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/profiles")
    suspend fun upsertProfile(
        @Header("Authorization") bearer: String,
        @Body body: ProfileUpsertDto,
    ): Response<List<ProfileDto>>

    @GET("rest/v1/bookmarks")
    suspend fun getBookmarks(
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "id,user_id,resource_id,created_at",
        @Query("user_id") userIdFilter: String,
        @Query("order") order: String = "created_at.desc",
    ): Response<List<BookmarkDto>>

    @Headers("Prefer: return=representation,resolution=ignore-duplicates")
    @POST("rest/v1/bookmarks")
    suspend fun addBookmark(
        @Header("Authorization") bearer: String,
        @Body body: BookmarkInsertDto,
    ): Response<List<BookmarkDto>>

    @DELETE("rest/v1/bookmarks")
    suspend fun removeBookmark(
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("resource_id") resourceIdFilter: String,
    ): Response<Unit>

    @GET("rest/v1/resources")
    suspend fun getAllResourcesForAdmin(
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc",
    ): Response<List<ResourceDto>>

    @GET("rest/v1/categories")
    suspend fun getAllCategoriesForAdmin(
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "sort_order.asc",
    ): Response<List<CategoryDto>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/resources")
    suspend fun createResource(
        @Header("Authorization") bearer: String,
        @Body body: AdminResourceWriteDto,
    ): Response<List<ResourceDto>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/resources")
    suspend fun updateResource(
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
        @Body body: AdminResourceWriteDto,
    ): Response<List<ResourceDto>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/resources")
    suspend fun setResourcePublished(
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
        @Body body: AdminResourcePublishPatchDto,
    ): Response<List<ResourceDto>>

    @DELETE("rest/v1/resources")
    suspend fun deleteResource(
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
    ): Response<Unit>
}

interface SupabaseStorageApi {
    @POST("storage/v1/object/sign/{bucket}/{path}")
    suspend fun createSignedUrl(
        @Header("Authorization") bearer: String?,
        @Path("bucket") bucket: String,
        @Path("path", encoded = true) path: String,
        @Body body: StorageSignRequestDto,
    ): Response<StorageSignedUrlResponseDto>
}

class SupabaseClientBundle(
    val config: SupabaseConfig,
    val authApi: SupabaseAuthApi?,
    val postgrestApi: SupabasePostgrestApi?,
    val storageApi: SupabaseStorageApi?,
    private val moshi: Moshi,
) {
    fun parseError(code: Int, errorBody: ResponseBody?): BackendFailure {
        val raw = runCatching { errorBody?.string() }.getOrNull()
        val parsed = raw?.let {
            runCatching { moshi.adapter(SupabaseErrorDto::class.java).fromJson(it) }.getOrNull()
        }
        val msg = parsed?.readableMessage()?.takeIf { it.isNotBlank() }
            ?: "Request failed with HTTP $code"
        return when (code) {
            401, 403 -> BackendFailure.Unauthorized(msg)
            404 -> BackendFailure.NotFound(msg)
            400, 422 -> BackendFailure.Validation(msg)
            else -> BackendFailure.Server(code, msg)
        }
    }

    fun mapException(error: Throwable): BackendFailure = when (error) {
        is BackendFailure -> error
        is IOException -> BackendFailure.Network(
            details = error.localizedMessage ?: "Network communication error",
            rootCause = error,
        )
        else -> BackendFailure.Network(
            details = error.localizedMessage ?: "Unexpected error",
            rootCause = error,
        )
    }

    companion object {
        fun create(config: SupabaseConfig): SupabaseClientBundle {
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            val baseUrl = config.normalizedBaseUrl
            val anonKey = config.anonKey
            val expectedHost = config.host

            if (baseUrl == null || anonKey == null || expectedHost == null) {
                return SupabaseClientBundle(config, null, null, null, moshi)
            }

            // Security: Never attach HTTP logging interceptor in client builds so apikey/JWT never hit Logcat.
            // Only send apikey header to the configured Supabase project host.
            val okHttpClient = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val original = chain.request()
                    val builder = original.newBuilder()
                        .header("Accept", "application/json")
                    if (original.url.host.equals(expectedHost, ignoreCase = true)) {
                        builder.header("apikey", anonKey)
                        if (original.header("Authorization") == null) {
                            builder.header("Authorization", "Bearer $anonKey")
                        }
                    }
                    chain.proceed(builder.build())
                }
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()

            return SupabaseClientBundle(
                config = config,
                authApi = retrofit.create(SupabaseAuthApi::class.java),
                postgrestApi = retrofit.create(SupabasePostgrestApi::class.java),
                storageApi = retrofit.create(SupabaseStorageApi::class.java),
                moshi = moshi,
            )
        }
    }
}
