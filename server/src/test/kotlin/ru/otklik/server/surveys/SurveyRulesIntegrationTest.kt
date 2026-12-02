package ru.otklik.server.surveys

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import ru.otklik.server.support.IntegrationTest
import ru.otklik.server.support.TestDatabase
import ru.otklik.server.support.answersBody
import ru.otklik.server.support.assertError
import ru.otklik.server.support.assertStatus
import ru.otklik.server.support.departmentId
import ru.otklik.server.support.json
import ru.otklik.server.support.list
import ru.otklik.server.support.long
import ru.otklik.server.support.string
import ru.otklik.server.support.surveyBody
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SurveyRulesIntegrationTest : IntegrationTest() {
    @Test
    fun `manager surveys only own departments and plain employee cannot survey`() = withApp {
        val lead = api.login("dev.lead")
        val development = departmentId(lead, "Разработка")
        val sales = departmentId(lead, "Продажи")

        api.post("/api/v1/surveys", lead, surveyBody("Чужой отдел", true, listOf(sales)))
            .assertError(HttpStatusCode.Forbidden, "AUDIENCE_FORBIDDEN")
        api.post("/api/v1/surveys", lead, surveyBody("Вся компания", true, emptyList()))
            .assertError(HttpStatusCode.Forbidden, "AUDIENCE_FORBIDDEN")
        api.post("/api/v1/surveys", lead, surveyBody("Свой отдел", true, listOf(development)))
            .assertStatus(HttpStatusCode.Created)
        api.post("/api/v1/surveys", api.login("dev1"), surveyBody("Сотрудник", true, listOf(development)))
            .assertError(HttpStatusCode.Forbidden, "AUDIENCE_FORBIDDEN")
    }

    @Test
    fun `invalid draft returns every problem at once`() = withApp {
        val hr = api.login("hr")
        val response = api.post(
            "/api/v1/surveys",
            hr,
            buildJsonObject {
                put("title", "")
                put("isAnonymous", true)
                put("durationDays", 0)
                putJsonArray("questions") {}
            },
        )
        response.assertError(HttpStatusCode.BadRequest, "VALIDATION_FAILED")
        val fields = response.json().list("details").map { it.jsonObject.string("field") }.toSet()
        assertEquals(setOf("title", "durationDays", "questions"), fields)
    }

    @Test
    fun `concurrent draft edits do not overwrite each other`() = withApp {
        val lead = api.login("dev.lead")
        val development = departmentId(lead, "Разработка")
        val surveyId = api.post(
            "/api/v1/surveys",
            lead,
            surveyBody("Черновик", true, listOf(development)),
        ).json().long("id")
        val path = "/api/v1/surveys/$surveyId"

        val first = api.put(path, lead, surveyBody("Правка первого", true, listOf(development), version = 0))
        first.assertStatus(HttpStatusCode.OK)
        assertEquals(1L, first.json().long("version"))

        api.put(path, lead, surveyBody("Правка второго", true, listOf(development), version = 0))
            .assertError(HttpStatusCode.Conflict, "VERSION_CONFLICT")
        assertEquals("Правка первого", api.get(path, lead).json().string("title"))

        api.put(path, lead, surveyBody("Без версии", true, listOf(development)))
            .assertError(HttpStatusCode.BadRequest, "VALIDATION_FAILED")

        api.post("$path/publish", lead).assertStatus(HttpStatusCode.OK)
        api.put(path, lead, surveyBody("После публикации", true, listOf(development), version = 1))
            .assertError(HttpStatusCode.Conflict, "SURVEY_NOT_DRAFT")
        api.delete(path, lead).assertError(HttpStatusCode.Conflict, "SURVEY_NOT_DRAFT")
    }

    @Test
    fun `named survey answer can be changed while survey is active`() = withApp {
        val hr = api.login("hr")
        val sales = departmentId(hr, "Продажи")
        val surveyId = api.post(
            "/api/v1/surveys",
            hr,
            surveyBody("Именной опрос", anonymous = false, audience = listOf(sales)),
        )
            .json().long("id")
        api.post("/api/v1/surveys/$surveyId/publish", hr).assertStatus(HttpStatusCode.OK)

        val employee = api.login("sales1")
        val form = api.get("/api/v1/surveys/$surveyId/form", employee).json()
        assertTrue(form.getValue("canEditResponse").jsonPrimitive.boolean)
        val questionIds = form.list("questions").map { it.jsonObject.long("id") }

        api.put("/api/v1/surveys/$surveyId/my-response", employee, answersBody(questionIds, 2, 5))
            .assertStatus(HttpStatusCode.Created)
        val second = api.put(
            "/api/v1/surveys/$surveyId/my-response",
            employee,
            answersBody(questionIds, 4, 8, comment = "Передумал"),
        )
        second.assertStatus(HttpStatusCode.OK)
        assertEquals("UPDATED", second.json().string("status"))

        val myAnswers = api.get("/api/v1/surveys/$surveyId/form", employee).json().list("myAnswers").map {
            it.jsonObject
        }
        assertEquals(4L, myAnswers.single { it.long("questionId") == questionIds[0] }.long("score"))
        assertEquals(3, myAnswers.size)

        assertEquals(
            1L,
            TestDatabase.queryLong(
                "SELECT count(*) FROM survey_responses WHERE survey_id = ? AND respondent_id = ?",
                surveyId,
                userId("sales1"),
            ),
        )
    }

    @Test
    fun `reminder goes once and only to those who have not answered`() = withApp {
        val hr = api.login("hr")
        val sales = departmentId(hr, "Продажи")
        val surveyId = api.post(
            "/api/v1/surveys",
            hr,
            surveyBody("Короткий опрос", true, listOf(sales), durationDays = 1),
        )
            .json().long("id")
        api.post("/api/v1/surveys/$surveyId/publish", hr).assertStatus(HttpStatusCode.OK)
        val questionIds = api.get("/api/v1/surveys/$surveyId", hr).json().list("questions").map {
            it.jsonObject.long("id")
        }
        api.put("/api/v1/surveys/$surveyId/my-response", api.login("sales1"), answersBody(questionIds, 4, 9))
            .assertStatus(HttpStatusCode.Created)

        val job = services.surveyLifecycle
        assertEquals(2, job.sendReminders())
        assertEquals(0, job.sendReminders())

        suspend fun subjects(login: String) = api.get("/api/v1/mail/folders/inbox/messages", api.login(login)).json()
            .list("items").map { it.jsonObject.string("subject") }
        assertTrue(subjects("sales2").contains("Напоминание: опрос «Короткий опрос»"))
        assertEquals(listOf("Опрос: Короткий опрос"), subjects("sales1"))
    }

    @Test
    fun `survey cannot be published to department without employees`() = withApp {
        val admin = api.login("admin", ADMIN_PASSWORD)
        val emptyDepartment = api.post(
            "/api/v1/admin/departments",
            admin,
            buildJsonObject {
                put("name", "Новый отдел")
                put("parentId", departmentId(admin, "Отклик"))
            },
        ).json().long("id")

        val hr = api.login("hr")
        val surveyId = api.post(
            "/api/v1/surveys",
            hr,
            surveyBody("Пустой отдел", true, listOf(emptyDepartment)),
        ).json().long("id")
        api.post("/api/v1/surveys/$surveyId/publish", hr).assertError(HttpStatusCode.Conflict, "EMPTY_AUDIENCE")
        assertEquals("DRAFT", api.get("/api/v1/surveys/$surveyId", hr).json().string("status"))
    }
}
