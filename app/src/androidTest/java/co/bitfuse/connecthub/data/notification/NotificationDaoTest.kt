package co.bitfuse.connecthub.data.notification

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import co.bitfuse.connecthub.core.database.ConnectHubDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationDaoTest {
    private lateinit var database: ConnectHubDatabase
    private lateinit var dao: NotificationDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, ConnectHubDatabase::class.java).allowMainThreadQueries().build()
        dao = database.notificationDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun newestGroupFirstAndReadUpToWhatWasSeen() = runTest {
        dao.replaceNotifications(listOf(notification("old", 1_000), notification("new", 2_000)))
        assertEquals(listOf("new", "old"), dao.observeNotifications().first().map { it.id })
        assertEquals("2026-12-02T10:00:02.123456Z", dao.newest()?.updatedAtIso)

        dao.markReadUpTo(1_000)
        assertEquals(mapOf("new" to false, "old" to true), dao.observeNotifications().first().associate { it.id to it.isRead })
    }

    private fun notification(id: String, at: Long) = NotificationEntity(
        id = id, type = "LIKE", title = "Maya liked your post", body = "", postId = null, actorId = "maya",
        actorAvatarUrl = null, createdAt = at, updatedAtIso = "2026-12-02T10:00:0${at / 1000}.123456Z", isRead = false,
    )
}
