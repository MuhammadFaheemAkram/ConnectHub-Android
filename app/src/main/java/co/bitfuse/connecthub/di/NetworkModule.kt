package co.bitfuse.connecthub.di

import co.bitfuse.connecthub.BuildConfig
import co.bitfuse.connecthub.core.auth.AuthInterceptor
import co.bitfuse.connecthub.core.auth.EncryptedTokenStore
import co.bitfuse.connecthub.core.auth.InstallationIdProvider
import co.bitfuse.connecthub.core.auth.InstallationIdStore
import co.bitfuse.connecthub.core.auth.TokenAuthenticator
import co.bitfuse.connecthub.core.auth.TokenStore
import co.bitfuse.connecthub.core.network.AuthApi
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.RedactingHttpLogger
import co.bitfuse.connecthub.core.network.StorageUploadApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

/** The client WITH tokens: interceptor + authenticator. For ConnectHubApi. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AuthenticatedClient

/** The client WITHOUT tokens. For AuthApi (login, register, refresh, logout). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PublicClient

/**
 * Step 8A: the real network stack, replacing the Fake*ApiService classes for
 * auth, feed, posts, comments, profiles and search (chat, notifications and
 * settings follow in 8B). Ported from Momentum Android.
 *
 *   ConnectHubApi -> Retrofit -> @AuthenticatedClient OkHttp
 *                                    AuthInterceptor      adds "Bearer <token>"
 *                                    TokenAuthenticator   on 401: refresh + retry once
 *                                        uses AuthApi -> Retrofit -> @PublicClient OkHttp (no tokens)
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        // The API sends fields the app doesn't use (mentions, isMuted, ...): ignore them.
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

    private fun loggingInterceptor(): HttpLoggingInterceptor =
        HttpLoggingInterceptor(RedactingHttpLogger()).apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization")
        }

    private fun baseClient(): OkHttpClient.Builder = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)

    @Provides
    @Singleton
    @PublicClient
    fun providePublicClient(): OkHttpClient = baseClient()
        .addInterceptor(loggingInterceptor())
        .build()

    @Provides
    @Singleton
    @AuthenticatedClient
    fun provideAuthenticatedClient(
        authInterceptor: AuthInterceptor,
        tokenAuthenticator: TokenAuthenticator,
    ): OkHttpClient = baseClient()
        .addInterceptor(authInterceptor)
        .addInterceptor(loggingInterceptor()) // after auth, so the log shows the header (redacted)
        .authenticator(tokenAuthenticator)
        .build()

    private fun retrofit(client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun provideAuthApi(@PublicClient client: OkHttpClient, json: Json): AuthApi =
        retrofit(client, json).create(AuthApi::class.java)

    /**
     * Step 8B: photo uploads go straight to the object storage with the PUBLIC
     * client (no token), and a longer write timeout for slow mobile uploads.
     */
    @Provides
    @Singleton
    fun provideStorageUploadApi(@PublicClient client: OkHttpClient, json: Json): StorageUploadApi =
        retrofit(client.newBuilder().writeTimeout(60, TimeUnit.SECONDS).build(), json).create(StorageUploadApi::class.java)

    @Provides
    @Singleton
    fun provideConnectHubApi(@AuthenticatedClient client: OkHttpClient, json: Json): ConnectHubApi =
        retrofit(client, json).create(ConnectHubApi::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TokenModule {
    @Binds
    @Singleton
    abstract fun bindTokenStore(store: EncryptedTokenStore): TokenStore

    @Binds
    @Singleton
    abstract fun bindInstallationIdProvider(store: InstallationIdStore): InstallationIdProvider
}
