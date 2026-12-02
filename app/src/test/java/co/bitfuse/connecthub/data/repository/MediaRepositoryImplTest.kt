package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.media.ImagePreparer
import co.bitfuse.connecthub.core.media.PreparedImage
import co.bitfuse.connecthub.core.network.StorageUploadApi
import co.bitfuse.connecthub.core.network.TestApi
import co.bitfuse.connecthub.core.testing.TestDispatcherProvider
import co.bitfuse.connecthub.domain.model.ImagePurpose
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException

/**
 * Step 8B: the whole photo upload against a fake server playing BOTH the API
 * and the object storage: sign, multipart upload, complete, wait for READY.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MediaRepositoryImplTest {
    private lateinit var server: MockWebServer
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 4, 5)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun TestScope.repository(): MediaRepositoryImpl {
        val storage = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient())
            .addConverterFactory(TestApi.json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(StorageUploadApi::class.java)
        return MediaRepositoryImpl(
            api = TestApi.create(server),
            storage = storage,
            preparer = object : ImagePreparer {
                override suspend fun prepare(contentUri: String) = PreparedImage(jpeg)
            },
            json = TestApi.json,
            dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher(testScheduler)),
        )
    }

    private fun media(status: String, variants: String = "{}", reason: String? = null): String {
        val failure = if (reason == null) "null" else "\"$reason\""
        return """{"id":"m1","purpose":"POST","status":"$status","variants":$variants,"failureReason":$failure}"""
    }

    private fun enqueueUploadForm() {
        val uploadUrl = server.url("/connecthub-media").toString()
        server.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """{"mediaId":"m1","upload":{"url":"$uploadUrl","fields":{"key":"uploads/u1/m1","Content-Type":"image/jpeg","policy":"p0l1cy"}},
                   "maxBytes":7,"expiresAt":"2026-12-02T10:00:00Z"}""",
            ),
        )
        server.enqueue(MockResponse().setResponseCode(204)) // the storage
    }

    @Test
    fun `sign, upload as multipart, complete, wait until ready`() = runTest {
        val repository = repository()
        enqueueUploadForm()
        server.enqueue(MockResponse().setResponseCode(202).setBody(media("UPLOADED")))
        server.enqueue(MockResponse().setBody(media("READY", """{"large":"http://cdn/large.jpg","thumb":"http://cdn/thumb.jpg"}""")))

        val image = repository.uploadImage("content://photo/1", ImagePurpose.Post)

        assertEquals("m1", image.mediaId)
        assertEquals("http://cdn/large.jpg", image.url)

        val sign = server.takeRequest()
        assertEquals("/api/v1/media/uploads", sign.path)
        assertEquals("""{"purpose":"POST","contentType":"image/jpeg","sizeBytes":7}""", sign.body.readUtf8())

        val upload = server.takeRequest()
        assertEquals("/connecthub-media", upload.path)
        assertTrue(upload.getHeader("Content-Type")!!.startsWith("multipart/form-data"))
        assertEquals(null, upload.getHeader("Authorization")) // the storage never sees our token
        val body = upload.body.readUtf8()
        // The policy fields come BEFORE the file.
        assertTrue(body.indexOf("name=\"policy\"") < body.indexOf("name=\"file\""))
        assertTrue(body.contains("uploads/u1/m1"))

        assertEquals("/api/v1/media/m1/complete", server.takeRequest().path)
        assertEquals("/api/v1/media/m1", server.takeRequest().path)
    }

    @Test
    fun `a photo the server can't use shows its reason`() = runTest {
        val repository = repository()
        enqueueUploadForm()
        server.enqueue(MockResponse().setResponseCode(202).setBody(media("FAILED", reason = "That file isn't a supported image.")))

        try {
            repository.uploadImage("content://photo/1", ImagePurpose.Avatar)
            fail("expected IOException")
        } catch (error: IOException) {
            assertEquals("That file isn't a supported image.", error.message)
        }
    }
}
