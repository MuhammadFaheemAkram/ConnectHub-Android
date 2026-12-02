package co.bitfuse.connecthub.data.chat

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

/** Room v6 chat (step 8B): the outbox, exactly-once by clientMessageId, seq order, previews. */
@RunWith(AndroidJUnit4::class)
class ChatDaoTest {
    private lateinit var database: ConnectHubDatabase
    private lateinit var chatDao: ChatDao

    @Before
    fun setUp() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, ConnectHubDatabase::class.java).allowMainThreadQueries().build()
        chatDao = database.chatDao()
        chatDao.upsertConversation(conversation())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun theServersCopyReplacesTheLocalOneOnce() = runTest {
        chatDao.upsertMessage(message(id = MessageEntity.localId("c-1"), seq = null, status = MessageEntity.SENDING))
        chatDao.storeServerMessages(listOf(message(id = "m1", seq = 1)))
        chatDao.storeServerMessages(listOf(message(id = "m1", seq = 1))) // the echo of the same message

        val messages = chatDao.observeMessages("chat-1").first()
        assertEquals(listOf("m1"), messages.map { it.id })
        assertEquals(MessageEntity.SENT, messages.single().status)
    }

    @Test
    fun numberedFirstInSeqOrderThenTheOnesOnTheirWay() = runTest {
        chatDao.upsertMessage(message(id = MessageEntity.localId("c-9"), clientId = "c-9", seq = null, status = MessageEntity.SENDING))
        chatDao.storeServerMessages(listOf(message(id = "m2", clientId = "c-2", seq = 2), message(id = "m1", clientId = "c-1", seq = 1)))

        assertEquals(listOf(1L, 2L, null), chatDao.observeMessages("chat-1").first().map { it.seq })
        assertEquals(listOf("c-9"), chatDao.outbox().map { it.clientMessageId })
    }

    @Test
    fun previewMovesOnlyForward() = runTest {
        chatDao.updatePreview("chat-1", text = "new", isMine = false, seq = 5, at = 5_000, unreadDelta = 1)
        chatDao.updatePreview("chat-1", text = "old", isMine = false, seq = 3, at = 3_000, unreadDelta = 1) // a late one
        val chat = chatDao.getConversation("chat-1")!!
        assertEquals("new", chat.lastMessageText)
        assertEquals(1, chat.unreadCount)

        chatDao.markReadUpTo("chat-1", 5)
        assertEquals(0, chatDao.observeUnreadChats().first())
    }

    @Test
    fun upsertingAChatKeepsItsMessages() = runTest {
        chatDao.storeServerMessages(listOf(message(id = "m1", seq = 1)))
        chatDao.upsertConversation(conversation().copy(unreadCount = 3)) // @Upsert: no CASCADE
        assertEquals(1, chatDao.observeMessages("chat-1").first().size)
    }

    private fun conversation() = ConversationEntity(
        id = "chat-1", participantId = "user-maya", participantName = "Maya Chen", participantHandle = "maya_chen",
        participantAvatarUrl = null, lastMessageText = "", lastMessageIsMine = false, lastSeq = 0, unreadCount = 0,
        lastActivityAt = 0, muted = false, theirDeliveredSeq = 0, theirReadSeq = 0,
    )

    private fun message(id: String, seq: Long?, clientId: String = "c-1", status: String = MessageEntity.SENT) = MessageEntity(
        id = id, conversationId = "chat-1", seq = seq, senderId = "user-maya", clientMessageId = clientId,
        text = "Hello", createdAt = 1_000L + (seq ?: 99), isMine = false, status = status,
    )
}
