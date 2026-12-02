package co.bitfuse.connecthub.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import co.bitfuse.connecthub.core.datastore.SettingsLocalDataSource
import co.bitfuse.connecthub.core.network.ApiException
import co.bitfuse.connecthub.core.network.TestApi
import co.bitfuse.connecthub.core.testing.MainDispatcherRule
import co.bitfuse.connecthub.core.testing.TestDispatcherProvider
import co.bitfuse.connecthub.domain.model.PushKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Step 8B: device settings in DataStore, account settings on the server (one field per PATCH). */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsRepositoryImplTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun TestScope.repository(): SettingsRepositoryImpl {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            temporaryFolder.newFolder().resolve("settings.preferences_pb")
        }
        return SettingsRepositoryImpl(
            settingsLocalDataSource = SettingsLocalDataSource(dataStore),
            api = TestApi.create(server),
            json = TestApi.json,
            dispatchers = TestDispatcherProvider(mainDispatcherRule.testDispatcher),
        )
    }

    private fun settings(language: String = "en", enabled: Boolean = true, likes: Boolean = true) =
        """{"language":"$language","pushEnabled":$enabled,"pushLikes":$likes,"pushComments":true,"pushFollows":true,
            "pushMentions":true,"pushNewPosts":true,"pushMessages":true}"""

    @Test
    fun `theme stays on the device`() = runTest {
        val repository = repository()
        repository.updateTheme(true)
        repository.updateDynamicColor(true)
        val settings = repository.observeSettings().first()
        assertTrue(settings.darkMode)
        assertTrue(settings.dynamicColor)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `refresh reads the account's settings`() = runTest {
        val repository = repository()
        server.enqueue(MockResponse().setBody(settings(language = "fr", likes = false)))

        repository.refreshSettings()

        val settings = repository.observeSettings().first()
        assertEquals("French", settings.language)
        assertFalse(settings.push.likes)
    }

    @Test
    fun `one switch is one field`() = runTest {
        val repository = repository()
        server.enqueue(MockResponse().setBody(settings(likes = false)))

        repository.updatePushPreference(PushKind.Likes, false)

        val request = server.takeRequest()
        assertEquals("PATCH", request.method)
        assertEquals("""{"pushLikes":false}""", request.body.readUtf8())
        assertFalse(repository.observeSettings().first().push.likes)
    }

    @Test
    fun `language goes as its code`() = runTest {
        val repository = repository()
        server.enqueue(MockResponse().setBody(settings(language = "es")))

        repository.updateLanguage("Spanish")

        assertEquals("""{"language":"es"}""", server.takeRequest().body.readUtf8())
        assertEquals("Spanish", repository.observeSettings().first().language)
    }

    @Test
    fun `a refused change is rolled back`() = runTest {
        val repository = repository()
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"detail":"Busy","code":"SERVER_BUSY"}"""))

        try {
            repository.updateNotificationSetting(false)
            fail("expected ApiException")
        } catch (error: ApiException) {
            assertEquals("SERVER_BUSY", error.code)
        }
        assertTrue(repository.observeSettings().first().notificationsEnabled)
    }
}
