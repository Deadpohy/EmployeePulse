package ru.otklik.server.mail

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import ru.otklik.server.support.AppContext
import ru.otklik.server.support.IntegrationTest
import ru.otklik.server.support.assertError
import ru.otklik.server.support.assertStatus
import ru.otklik.server.support.json
import ru.otklik.server.support.jsonList
import ru.otklik.server.support.list
import ru.otklik.server.support.long
import ru.otklik.server.support.obj
import ru.otklik.server.support.string
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MailIntegrationTest : IntegrationTest() {
    private fun message(
        to: List<String>,
        subject: String,
        cc: List<String> = emptyList(),
        bcc: List<String> = emptyList(),
    ) = buildJsonObject {
        putJsonArray("to") { to.forEach { add(it) } }
        putJsonArray("cc") { cc.forEach { add(it) } }
        putJsonArray("bcc") { bcc.forEach { add(it) } }
        put("subject", subject)
        put("body", "Текст письма «$subject»")
    }

    private suspend fun AppContext.send(fromToken: String, to: String, subject: String): Long {
        val response = api.post("/api/v1/mail/messages", fromToken, message(listOf(to), subject))
        response.assertStatus(HttpStatusCode.Created)
        return response.json().long("id")
    }

    private suspend fun AppContext.folder(token: String, folder: String): JsonObject =
        api.get("/api/v1/mail/folders/$folder/messages", token).json()

    @Test
    fun `message reaches every recipient once and bcc stays hidden`() = withApp {
        val admin = api.login("admin", ADMIN_PASSWORD)
        api.post(
            "/api/v1/admin/mailing-lists",
            admin,
            buildJsonObject {
                put("address", "team@otklik.local")
                put("title", "Команда")
                putJsonArray("memberIds") { listOf("dev1", "dev2", "dev3").forEach { add(userId(it)) } }
            },
        ).assertStatus(HttpStatusCode.Created)

        val dev1 = api.login("dev1")
        val sent = api.post(
            "/api/v1/mail/messages",
            dev1,
            message(listOf("team@otklik.local"), "Релиз", cc = listOf(email("dev2")), bcc = listOf(email("sales1"))),
        )
        sent.assertStatus(HttpStatusCode.Created)
        val messageId = sent.json().long("id")
        assertEquals(listOf(email("sales1")), sent.json().list("bcc").map { it.jsonObject.string("email") })

        val dev2 = api.login("dev2")
        assertEquals(1L, folder(dev2, "inbox").long("total"))
        val seenByDev2 = api.get("/api/v1/mail/messages/$messageId", dev2).json()
        assertEquals(listOf("team@otklik.local"), seenByDev2.list("to").map { it.jsonObject.string("email") })
        assertTrue(seenByDev2.list("bcc").isEmpty(), "Скрытая копия видна только отправителю")

        assertEquals(1L, folder(api.login("dev3"), "inbox").long("total"))
        assertEquals(1L, folder(api.login("sales1"), "inbox").long("total"))
        assertEquals(0L, folder(dev1, "inbox").long("total"))
        assertEquals(1L, folder(dev1, "sent").long("total"))
    }

    @Test
    fun `opening a message marks it read`() = withApp {
        val dev1 = api.login("dev1")
        val dev2 = api.login("dev2")
        val messageId = send(dev1, email("dev2"), "Вопрос")

        fun unread(folders: List<JsonObject>) = folders.single { it.string("folder") == "INBOX" }.long("unread")
        assertEquals(1L, unread(api.get("/api/v1/mail/folders", dev2).jsonList().map { it.jsonObject }))

        val opened = api.get("/api/v1/mail/messages/$messageId", dev2).json()
        assertEquals("true", opened.getValue("isRead").toString())
        assertEquals(0L, unread(api.get("/api/v1/mail/folders", dev2).jsonList().map { it.jsonObject }))
    }

    @Test
    fun `reply joins the thread of the original message`() = withApp {
        val dev1 = api.login("dev1")
        val dev2 = api.login("dev2")
        val originalId = send(dev1, email("dev2"), "Обед?")

        val reply = api.post(
            "/api/v1/mail/messages",
            dev2,
            buildJsonObject {
                putJsonArray("to") { add(email("dev1")) }
                put("subject", "Re: Обед?")
                put("body", "Давай в час")
                put("replyToMessageId", originalId)
            },
        )
        reply.assertStatus(HttpStatusCode.Created)
        assertEquals(originalId, reply.json().long("threadId"))

        val thread = api.get("/api/v1/mail/messages/${reply.json().long("id")}/thread", dev1).jsonList()
        assertEquals(listOf("Обед?", "Re: Обед?"), thread.map { it.jsonObject.string("subject") })
    }

    @Test
    fun `deleting works only from trash and only in own mailbox`() = withApp {
        val dev1 = api.login("dev1")
        val dev2 = api.login("dev2")
        val messageId = send(dev1, email("dev2"), "Удали меня")
        val path = "/api/v1/mail/messages/$messageId"

        api.delete(path, dev2).assertError(HttpStatusCode.Conflict, "NOT_IN_TRASH")
        api.patch(
            path,
            dev2,
            buildJsonObject {
                put("folder", "SENT")
            },
        ).assertError(HttpStatusCode.Conflict, "FOLDER_NOT_ALLOWED")

        val trashed = api.patch(path, dev2, buildJsonObject { put("folder", "TRASH") })
        trashed.assertStatus(HttpStatusCode.OK)
        assertEquals("TRASH", trashed.json().string("folder"))

        api.delete(path, dev2).assertStatus(HttpStatusCode.NoContent)
        api.get(path, dev2).assertError(HttpStatusCode.NotFound, "MESSAGE_NOT_FOUND")
        api.get(path, dev1).assertStatus(HttpStatusCode.OK)
    }

    @Test
    fun `trash older than 30 days is purged by background job`() = withApp {
        val dev1 = api.login("dev1")
        val dev2 = api.login("dev2")
        val messageId = send(dev1, email("dev2"), "Старое")
        api.patch("/api/v1/mail/messages/$messageId", dev2, buildJsonObject { put("folder", "TRASH") })
            .assertStatus(HttpStatusCode.OK)

        val mail = services.mail
        assertEquals(0, mail.purgeExpiredTrash())
        clock.advance(Duration.ofDays(31))
        assertEquals(1, mail.purgeExpiredTrash())
        api.get("/api/v1/mail/messages/$messageId", dev2).assertError(HttpStatusCode.NotFound, "MESSAGE_NOT_FOUND")
    }

    @Test
    fun `unknown address and empty message are rejected`() = withApp {
        val dev1 = api.login("dev1")
        val unknown = api.post("/api/v1/mail/messages", dev1, message(listOf(email("ghost")), "Привет"))
        unknown.assertError(HttpStatusCode.BadRequest, "VALIDATION_FAILED")
        assertEquals("to[0]", unknown.json().list("details").single().jsonObject.string("field"))

        api.post(
            "/api/v1/mail/messages",
            dev1,
            buildJsonObject { putJsonArray("to") { add(email("dev2")) } },
        ).assertError(HttpStatusCode.BadRequest, "VALIDATION_FAILED")
    }

    @Test
    fun `system message comes from Otklik and cannot be replied to`() = withApp {
        services.systemMailer.send(listOf(userId("dev1")), "Опрос: тест", "Ответьте, пожалуйста", "otklik://surveys/1")

        val dev1 = api.login("dev1")
        val item = folder(dev1, "inbox").list("items").single().jsonObject
        assertEquals("SYSTEM", item.string("kind"))
        assertEquals("Отклик", item.obj("from").string("name"))

        api.post(
            "/api/v1/mail/messages",
            dev1,
            buildJsonObject {
                putJsonArray("to") { add(email("dev2")) }
                put("subject", "Re")
                put("body", "Ответ")
                put("replyToMessageId", item.long("id"))
            },
        ).assertError(HttpStatusCode.Conflict, "SYSTEM_MESSAGE_REPLY")
    }
}
