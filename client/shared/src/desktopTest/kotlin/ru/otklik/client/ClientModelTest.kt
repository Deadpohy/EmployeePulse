package ru.otklik.client

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClientModelTest {
    @Test
    fun droppedConnectionRetriesOnlyReadsAndOnlyOnce() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val reads = AtomicInteger()
        val writes = AtomicInteger()
        server.createContext("/") { exchange ->
            if (exchange.requestMethod == "GET") {
                if (reads.incrementAndGet() == 2) {
                    val json = """{"user":{"id":1,"email":"a@b.ru","fullName":"A","role":"EMPLOYEE"},
                        "managedDepartmentIds":[]}""".toByteArray()
                    exchange.sendResponseHeaders(200, json.size.toLong())
                    exchange.responseBody.use { it.write(json) }
                }
            } else if (exchange.requestURI.path == "/auth/login") {
                val json = """{"accessToken":"test"}""".toByteArray()
                exchange.sendResponseHeaders(200, json.size.toLong())
                exchange.responseBody.use { it.write(json) }
            } else {
                writes.incrementAndGet()
            }
            exchange.close()
        }
        server.start()
        val api = OtklikApi()
        try {
            val profile = api.login("http://127.0.0.1:${server.address.port}", "a@b.ru", "pass")
            assertEquals(1L, profile.user.id)
            assertEquals(2, reads.get())
            assertFailsWith<RequestFailure> { api.folders() }
            assertEquals(4, reads.get())
            val failure = assertFailsWith<RequestFailure> {
                api.send(MailForm(to = "a@b.ru", body = "Тест").outgoing())
            }
            assertTrue(failure.uncertain)
            assertEquals(1, writes.get())
        } finally {
            api.close()
            server.stop(0)
        }
    }

    @Test
    fun returningFromLetterKeepsLoadedPagesAndReadStatus() = runBlocking(Dispatchers.Main) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val reads = AtomicInteger()
        fun letter(id: Int, read: Boolean) = """
            {"id":$id,"from":{"name":"Отклик"},"subject":"Тема","sentAt":"2026-01-01T10:00:00Z",
             "folder":"INBOX","isRead":$read,"isStarred":false}
        """.trimIndent()
        server.createContext("/") { exchange ->
            val uri = exchange.requestURI
            val body = when (uri.path) {
                "/auth/login" -> """{"accessToken":"test"}"""
                "/me" ->
                    """{"user":{"id":1,"email":"a@b.ru","fullName":"A","role":"EMPLOYEE"},
                    "managedDepartmentIds":[]}"""
                "/mail/folders" -> """[{"folder":"INBOX","unread":2}]"""
                "/mail/folders/INBOX/messages" -> {
                    reads.incrementAndGet()
                    val id = if (uri.query.contains("offset=0")) 1 else 2
                    """{"total":2,"items":[${letter(id, false)}]}"""
                }
                "/mail/messages/2" -> letter(2, true)
                else -> error("Unexpected request $uri")
            }.toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        val model = ClientModel("http://127.0.0.1:${server.address.port}")
        suspend fun awaitIdle() = withTimeout(5_000) {
            while (model.busy != null) delay(10)
            assertNull(model.error)
        }
        try {
            model.email = "a@b.ru"
            model.password = "pass"
            model.login()
            awaitIdle()
            assertTrue(model.more)
            model.refresh(append = true)
            awaitIdle()
            model.openLetter(2)
            awaitIdle()
            assertEquals(Screen.LETTER, model.screen)
            model.back()
            awaitIdle()
            assertEquals(Screen.MAIL, model.screen)
            assertEquals(listOf(1L, 2L), model.letters.map { it.id })
            assertTrue(model.letters.last().isRead)
            assertEquals(1, model.counts.single().unread)
            assertFalse(model.more)
            assertEquals(2, reads.get())
        } finally {
            model.close()
            server.stop(0)
        }
    }

    @Test
    fun failedSendRetainsFormAndRetryOnlyReloadsTheSentFolder() = runBlocking(Dispatchers.Main) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val sends = AtomicInteger()
        val sentReads = AtomicInteger()
        val unavailable = 503 to """{"code":"UNAVAILABLE","message":"Unavailable"}"""
        val emptyPage = 200 to """{"items":[],"total":0}"""
        server.createContext("/") { exchange ->
            val (status, body) = when (exchange.requestURI.path) {
                "/auth/login" -> 200 to """{"accessToken":"test"}"""
                "/me" ->
                    200 to """{"user":{"id":1,"email":"a@b.ru","fullName":"A","role":"EMPLOYEE"},
                    "managedDepartmentIds":[]}"""
                "/mail/folders" -> 200 to "[]"
                "/mail/messages" -> {
                    if (sends.incrementAndGet() == 1) {
                        unavailable
                    } else {
                        201 to """{"id":2,"from":{"name":"A"},"subject":"","sentAt":"2026-01-01T10:00:00Z",
                            "folder":"SENT","isRead":true,"isStarred":false}"""
                    }
                }
                "/mail/folders/SENT/messages" -> if (sentReads.incrementAndGet() == 1) unavailable else emptyPage
                else -> emptyPage
            }
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val model = ClientModel("http://127.0.0.1:${server.address.port}")
        suspend fun awaitIdle() = withTimeout(5_000) {
            while (model.busy != null) delay(10)
        }
        try {
            model.email = "a@b.ru"
            model.password = "pass"
            model.login()
            awaitIdle()
            assertNull(model.error)
            model.write()
            model.send()
            assertTrue("to" in model.fields)
            val draft = MailForm(to = "c@d.ru", body = "Привет")
            model.mail = draft
            assertTrue(model.fields.isEmpty())
            model.send()
            assertNotNull(model.confirmation)
            model.confirm()
            assertNotNull(model.busy)
            model.confirm()
            model.send()
            awaitIdle()
            assertEquals(1, sends.get())
            assertEquals(Screen.WRITE, model.screen)
            assertEquals(draft, model.mail)
            assertNotNull(model.error)
            assertFalse(model.canRetry)
            model.back()
            assertNotNull(model.confirmation)
            model.back()
            assertEquals(draft, model.mail)

            // The user explicitly sends again. This time only the following GET fails.
            model.send()
            model.confirm()
            awaitIdle()
            assertEquals(Folder.SENT, model.folder)
            assertTrue(model.error.orEmpty().contains("Письмо отправлено"))
            assertTrue(model.canRetry)
            model.retry()
            awaitIdle()
            assertNull(model.error)
            assertEquals(2, sends.get())
            assertEquals(2, sentReads.get())
        } finally {
            model.close()
            server.stop(0)
        }
    }
}
