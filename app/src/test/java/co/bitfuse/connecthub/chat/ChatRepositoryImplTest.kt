package co.bitfuse.connecthub.chat

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import co.bitfuse.connecthub.core.app.AppForegroundState
import co.bitfuse.connecthub.core.datastore.SessionLocalDataSource
import co.bitfuse.connecthub.core.network.ApiException
import co.bitfuse.connecthub.core.network.TestApi
import co.bitfuse.connecthub.core.network.dto.AuthorDto
import co.bitfuse.connecthub.core.network.dto.MessageDto
import co.bitfuse.connecthub.core.network.dto.ReceiptDto
import co.bitfuse.connecthub.core.network.dto.SendAckDto
import co.bitfuse.connecthub.core.network.dto.SocketErrorDto
import co.bitfuse.connecthub.core.network.dto.TypingDto
import co.bitfuse.connecthub.core.push.PushNotifier
import co.bitfuse.connecthub.core.testing.TestDispatcherProvider
import co.bitfuse.connecthub.data.chat.ConversationEntity
import co.bitfuse.connecthub.data.chat.MessageEntity
import co.bitfuse.connecthub.data.repository.ChatRepositoryImpl
import co.bitfuse.connecthub.domain.model.User
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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

/**
 * Step 8B: the chat rules with a scripted socket, a fake server (REST) and
 * an in-memory DAO: local-first sending, socket-then-REST, the outbox,
 * exactly-once by clientMessageId, receipts, banners, catch-up, typing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatRepositoryImplTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var server: MockWebServer
    private val dao = FakeChatDao()
    private val socket = FakeChatSocket()
    private val foreground = AppForegroundState()
    /** The app in the foreground (AppForegroundState ignores which owner). */
    private val appOnScreen = object : androidx.lifecycle.LifecycleOwner {
        override val lifecycle: androidx.lifecycle.Lifecycle get() = throw UnsupportedOperationException()
    }
    private val banners = mutableListOf<Pair<String, String>>()
    private val notifier = object : PushNotifier {
        override fun show(type: String, title: String, body: String, tag: String, data: Map<String, String>) {
            banners += tag to body
        }

        override fun cancel(tag: String) = Unit
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private suspend fun TestScope.repository(): ChatRepositoryImpl {
        val session = SessionLocalDataSource(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("s.preferences_pb").also { it.delete() } },
        )
        session.saveUser(User(id = "me", name = "Me", avatarUrl = "", bio = "", followersCount = 0, followingCount = 0))
        dao.upsertConversation(
            ConversationEntity(
                id = "c1", participantId = "maya", participantName = "Maya Chen", participantHandle = "maya_chen",
                participantAvatarUrl = null, lastMessageText = "", lastMessageIsMine = false, lastSeq = 0,
                unreadCount = 0, lastActivityAt = 0, muted = false, theirDeliveredSeq = 0, theirReadSeq = 0,
            ),
        )
        return ChatRepositoryImpl(
            api = TestApi.create(server),
            chatDao = dao,
            socket = socket,
            session = session,
            notifier = notifier,
            foregroundState = foreground,
            json = TestApi.json,
            dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher(testScheduler)),
        )
    }

    private fun message(seq: Long, clientId: String = "cm-$seq", mine: Boolean = false, text: String = "hi $seq") = MessageDto(
        id = "m$seq", conversationId = "c1", seq = seq, senderId = if (mine) "me" else "maya",
        clientMessageId = clientId, text = text, createdAt = "2026-12-02T10:00:0${seq % 10}Z", isMine = mine,
    )

    private fun json(dto: MessageDto) = TestApi.json.encodeToString(MessageDto.serializer(), dto)

    @Test
    fun `sending shows the message at once, the ack replaces it with the server's copy`() = runTest {
        val repository = repository()
        socket.nextAck = { payload ->
            // While the ack travels, the local copy is already on screen as SENDING.
            val local = kotlinx.coroutines.runBlocking { dao.byClientId(payload.clientMessageId) }
            assertEquals(MessageEntity.SENDING, local?.status)
            SendAckDto(ok = true, message = message(1, clientId = payload.clientMessageId, mine = true, text = payload.text))
        }

        repository.sendMessage("c1", "  Hello Maya  ")

        val stored = dao.messagesOf("c1").single() // one row: the local copy was replaced, not duplicated
        assertEquals("m1", stored.id)
        assertEquals(1L, stored.seq)
        assertEquals(MessageEntity.SENT, stored.status)
        assertEquals("Hello Maya", stored.text)
        assertEquals("c1", socket.sent.single().conversationId)
        assertEquals("Hello Maya", dao.getConversation("c1")!!.lastMessageText)
        assertEquals(0, server.requestCount) // nothing over REST
    }

    @Test
    fun `socket down - the same message goes by REST, without the socket-only field`() = runTest {
        val repository = repository()
        socket.isConnected.value = false
        server.enqueue(MockResponse().setResponseCode(201).setBody(json(message(1, clientId = "x", mine = true))))

        repository.sendMessage("c1", "by REST")

        val request = server.takeRequest()
        assertEquals("/api/v1/conversations/c1/messages", request.path)
        val body = request.body.readUtf8()
        assertFalse(body.contains("conversationId")) // the server forbids extra fields
        assertTrue(body.contains("\"text\":\"by REST\""))
    }

    @Test
    fun `no network - it waits as SENDING and goes out on reconnect with the same clientMessageId`() = runTest {
        val repository = repository()
        socket.isConnected.value = false
        server.shutdown() // offline

        repository.sendMessage("c1", "later")
        val pending = dao.messagesOf("c1").single()
        assertEquals(MessageEntity.SENDING, pending.status)

        socket.isConnected.value = true
        socket.nextAck = { payload -> SendAckDto(ok = true, message = message(5, clientId = payload.clientMessageId, mine = true, text = payload.text)) }
        runCatching { repository.onConnected() } // the REST refresh after it fails (offline): fine

        assertEquals(pending.clientMessageId, socket.sent.single().clientMessageId)
        assertEquals(MessageEntity.SENT, dao.messagesOf("c1").single().status)
    }

    @Test
    fun `refused by the server - FAILED, and retry sends it again`() = runTest {
        val repository = repository()
        socket.nextAck = { SendAckDto(ok = false, error = SocketErrorDto("RATE_LIMITED", "You're sending messages too fast.", 30)) }

        try {
            repository.sendMessage("c1", "spam")
            fail("expected ApiException")
        } catch (error: ApiException) {
            assertEquals("RATE_LIMITED", error.code)
            assertEquals(30L, error.retryAfterSeconds)
        }
        val failed = dao.messagesOf("c1").single()
        assertEquals(MessageEntity.FAILED, failed.status)

        socket.nextAck = { payload -> SendAckDto(ok = true, message = message(2, clientId = payload.clientMessageId, mine = true)) }
        repository.retryMessage(failed.clientMessageId)
        assertEquals(MessageEntity.SENT, dao.messagesOf("c1").single().status)
    }

    @Test
    fun `an incoming message is confirmed at once and shows a banner when its chat isn't open`() = runTest {
        val repository = repository()

        repository.onMessage(message(1))

        assertEquals(1L, socket.delivered.single().seq) // the server won't push: the socket did its job
        assertEquals(listOf("chat:c1" to "hi 1"), banners)
        assertEquals(1, dao.getConversation("c1")!!.unreadCount)
        assertTrue(socket.read.isEmpty())
    }

    @Test
    fun `on the open chat's screen - no banner, read at once`() = runTest {
        val repository = repository()
        foreground.onStart(appOnScreen)
        foreground.chatOpened("c1")

        repository.onMessage(message(1))

        assertTrue(banners.isEmpty())
        assertEquals(1L, socket.read.single().seq)
        assertEquals(0, dao.getConversation("c1")!!.unreadCount)
    }

    @Test
    fun `a muted chat stays quiet but still counts as unread`() = runTest {
        val repository = repository()
        dao.setMuted("c1", true)

        repository.onMessage(message(1))

        assertTrue(banners.isEmpty())
        assertEquals(1, dao.getConversation("c1")!!.unreadCount)
    }

    @Test
    fun `my own message from my other device - no receipt, no banner`() = runTest {
        val repository = repository()
        repository.onMessage(message(1, mine = true))
        assertTrue(socket.delivered.isEmpty())
        assertTrue(banners.isEmpty())
    }

    @Test
    fun `catch-up asks only for what's after the newest stored seq`() = runTest {
        val repository = repository()
        repository.onMessage(message(1))
        repository.onMessage(message(2))
        server.enqueue(MockResponse().setBody("[${json(message(3))}]"))

        repository.refreshMessages("c1")

        assertEquals("/api/v1/conversations/c1/messages?afterSeq=2&limit=50", server.takeRequest().path)
        assertEquals(listOf(1L, 2L, 3L), dao.messagesOf("c1").map { it.seq })
    }

    @Test
    fun `receipts - theirs move the ticks, mine (another device) clear the unread badge`() = runTest {
        val repository = repository()
        repository.onMessage(message(1))
        repository.onReceipt(ReceiptDto("c1", userId = "maya", deliveredSeq = 4, readSeq = 3))
        assertEquals(4L, dao.getConversation("c1")!!.theirDeliveredSeq)
        assertEquals(3L, dao.getConversation("c1")!!.theirReadSeq)

        repository.onReceipt(ReceiptDto("c1", userId = "me", deliveredSeq = 1, readSeq = 1))
        assertEquals(0, dao.getConversation("c1")!!.unreadCount)
    }

    @Test
    fun `typing fades by itself if the stop never arrives`() = runTest {
        val repository = repository()
        repository.onTyping(TypingDto("c1", isTyping = true, userId = "maya"))
        assertTrue(repository.observeTyping("c1").first())

        advanceTimeBy(5_001)
        assertFalse(repository.observeTyping("c1").first())
    }

    @Test
    fun `a message for an unknown chat fetches the chat first`() = runTest {
        val repository = repository()
        val newChat = co.bitfuse.connecthub.core.network.dto.ConversationDto(
            id = "c2", participant = AuthorDto("omar", "Omar", "omar", null), unreadCount = 0,
            lastActivityAt = "2026-12-02T10:00:00Z",
        )
        val page = """{"items":[${TestApi.json.encodeToString(co.bitfuse.connecthub.core.network.dto.ConversationDto.serializer(), newChat)}],"nextCursor":"more"}"""
        server.enqueue(MockResponse().setBody(page))

        repository.onMessage(message(1).copy(conversationId = "c2"))

        assertEquals("Omar", dao.getConversation("c2")!!.participantName)
        assertEquals(1, dao.messagesOf("c2").size)
        assertEquals(1, dao.getConversation("c2")!!.unreadCount)
    }
}
