package co.bitfuse.connecthub.core.network

import co.bitfuse.connecthub.di.NetworkModule
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockWebServer
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** The app's real Retrofit + Json setup, pointed at a MockWebServer (step 8A tests). */
object TestApi {
    val json: Json = NetworkModule.provideJson()

    fun create(server: MockWebServer): ConnectHubApi =
        Retrofit.Builder()
            .baseUrl(server.url("/api/v1/"))
            .client(OkHttpClient())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ConnectHubApi::class.java)

    /** A recorded response of the REAL API (app/src/test/resources/contract/). */
    fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("contract/$name.json")) { "missing fixture $name" }.readText()
}
