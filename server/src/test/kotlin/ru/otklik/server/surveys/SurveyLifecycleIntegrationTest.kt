package ru.otklik.server.surveys

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import ru.otklik.server.support.IntegrationTest
import ru.otklik.server.support.TestDatabase
import ru.otklik.server.support.answersBody
import ru.otklik.server.support.assertError
import ru.otklik.server.support.assertStatus
import ru.otklik.server.support.departmentId
import ru.otklik.server.support.json
import ru.otklik.server.support.list
import ru.otklik.server.support.long
import ru.otklik.server.support.obj
import ru.otklik.server.support.string
import ru.otklik.server.support.surveyBody
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SurveyLifecycleIntegrationTest : IntegrationTest() {
    @Test
    fun `full survey cycle keeps answers anonymous and hides small groups`() = withApp {
        val hr = api.login("hr")
        val development = departmentId(hr, "Разработка")
        val backend = departmentId(hr, "Бэкенд")

        val draft = api.post(
            "/api/v1/surveys",
            hr,
            surveyBody("Нагрузка в октябре", anonymous = true, audience = listOf(development)),
        )
        draft.assertStatus(HttpStatusCode.Created)
        val surveyId = draft.json().long("id")
        assertEquals("DRAFT", draft.json().string("status"))
        val base = "/api/v1/surveys/$surveyId"

        val published = api.post("$base/publish", hr)
        published.assertStatus(HttpStatusCode.OK)
        assertEquals("ACTIVE", published.json().string("status"))
        assertEquals(8L, published.json().obj("participation").long("invited"))

        val dev1 = api.login("dev1")
        val invitation = api.get("/api/v1/mail/folders/inbox/messages", dev1).json().list("items").single().jsonObject
        assertEquals("SYSTEM", invitation.string("kind"))
        assertEquals("Опрос: Нагрузка в октябре", invitation.string("subject"))
        val invitationDetails = api.get("/api/v1/mail/messages/${invitation.long("id")}", dev1).json()
        assertEquals("otklik://surveys/$surveyId", invitationDetails.string("actionLink"))

        api.get("$base/form", api.login("sales1")).assertError(HttpStatusCode.NotFound, "SURVEY_NOT_FOUND")

        val form = api.get("$base/form", dev1).json()
        assertFalse(form.getValue("canEditResponse").jsonPrimitive.boolean)
        val questionIds = form.list("questions").map { it.jsonObject.long("id") }

        val answers = listOf(
            "dev.lead" to (5 to 10),
            "dev1" to (4 to 9),
            "dev2" to (4 to 8),
            "dev3" to (3 to 7),
            "dev4" to (5 to 3),
            "dev5" to (2 to 10),
        )
        for ((login, scores) in answers) {
            api.put(
                "$base/my-response",
                api.login(login),
                answersBody(questionIds, scores.first, scores.second, listOf(0)),
            )
                .assertStatus(HttpStatusCode.Created)
        }

        api.put("$base/my-response", dev1, answersBody(questionIds, 1, 1))
            .assertError(HttpStatusCode.Conflict, "ALREADY_RESPONDED")
        api.put("$base/my-response", api.login("backend1"), answersBody(questionIds, 9, 1))
            .assertError(HttpStatusCode.BadRequest, "VALIDATION_FAILED")

        assertEquals(6L, TestDatabase.queryLong("SELECT count(*) FROM survey_responses WHERE survey_id = ?", surveyId))
        assertEquals(
            0L,
            TestDatabase.queryLong(
                "SELECT count(*) FROM survey_responses WHERE survey_id = ? AND respondent_id IS NOT NULL",
                surveyId,
            ),
        )

        api.get("$base/results", hr).assertError(HttpStatusCode.Conflict, "RESULTS_NOT_AVAILABLE")

        clock.advance(Duration.ofDays(8))
        api.put("$base/my-response", api.login("backend2"), answersBody(questionIds, 4, 9))
            .assertError(HttpStatusCode.Conflict, "SURVEY_NOT_ACTIVE")
        assertEquals(1, services.surveyLifecycle.closeExpired())
        assertEquals("CLOSED", api.get(base, hr).json().string("status"))
        val hrInbox = api.get("/api/v1/mail/folders/inbox/messages", hr).json().list("items")
        assertTrue(hrInbox.any { it.jsonObject.string("subject") == "Опрос «Нагрузка в октябре» завершён" })

        val results = api.get("$base/results", hr).json()
        assertEquals(6L, results.long("responseCount"))
        assertFalse(results.getValue("suppressed").jsonPrimitive.boolean)
        assertEquals(8L, results.obj("participation").long("invited"))
        assertEquals(6L, results.obj("participation").long("responded"))
        val questions = results.list("questions").map { it.jsonObject }
        assertEquals(3.83, questions[0].getValue("average").jsonPrimitive.double)
        assertEquals(33L, questions[1].obj("enps").long("score"))
        assertTrue(questions[3].getValue("suppressed").jsonPrimitive.boolean, "Комментариев нет, поэтому вопрос скрыт")

        val backendSlice = api.get("$base/results?departmentId=$backend", hr).json()
        assertTrue(backendSlice.getValue("suppressed").jsonPrimitive.boolean)
        assertEquals(JsonNull, backendSlice.getValue("responseCount"))

        val leadResults = api.get("$base/results", api.login("dev.lead")).json()
        assertEquals(6L, leadResults.long("responseCount"))
        assertEquals(JsonNull, leadResults.getValue("participation"))
        api.get("$base/results", dev1).assertError(HttpStatusCode.Forbidden, "RESULTS_NOT_PUBLISHED")

        val report =
            buildJsonObject { put("body", "Нагрузка выросла из-за релиза. С ноября вводим дежурства по очереди.") }
        api.post("$base/report", hr, report).assertStatus(HttpStatusCode.Created)
        api.post("$base/report", hr, report).assertError(HttpStatusCode.Conflict, "REPORT_ALREADY_PUBLISHED")

        val backend1Inbox = api.get("/api/v1/mail/folders/inbox/messages", api.login("backend1")).json().list("items")
        assertTrue(backend1Inbox.any { it.jsonObject.string("subject") == "Итоги опроса «Нагрузка в октябре»" })
        api.get("$base/results", dev1).assertStatus(HttpStatusCode.OK)
    }

    @Test
    fun `results are hidden when fewer than five people answered`() = withApp {
        val hr = api.login("hr")
        val sales = departmentId(hr, "Продажи")
        val surveyId = api.post(
            "/api/v1/surveys",
            hr,
            surveyBody("Маленький отдел", anonymous = true, audience = listOf(sales)),
        )
            .json().long("id")
        api.post("/api/v1/surveys/$surveyId/publish", hr).assertStatus(HttpStatusCode.OK)
        val questionIds = api.get("/api/v1/surveys/$surveyId", hr).json().list("questions").map {
            it.jsonObject.long("id")
        }

        for (login in listOf("sales.lead", "sales1", "sales2")) {
            api.put("/api/v1/surveys/$surveyId/my-response", api.login(login), answersBody(questionIds, 3, 6))
                .assertStatus(HttpStatusCode.Created)
        }
        api.post("/api/v1/surveys/$surveyId/close", hr).assertStatus(HttpStatusCode.OK)

        val results = api.get("/api/v1/surveys/$surveyId/results", hr).json()
        assertTrue(results.getValue("suppressed").jsonPrimitive.boolean)
        assertEquals(JsonNull, results.getValue("responseCount"))
        api.post("/api/v1/surveys/$surveyId/report", hr, buildJsonObject { put("body", "Итоги") })
            .assertError(HttpStatusCode.Conflict, "NOT_ENOUGH_RESPONSES")
    }
}
