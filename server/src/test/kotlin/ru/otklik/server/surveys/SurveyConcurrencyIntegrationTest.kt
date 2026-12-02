package ru.otklik.server.surveys

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.jsonObject
import ru.otklik.server.common.DomainException
import ru.otklik.server.support.IntegrationTest
import ru.otklik.server.support.TestDatabase
import ru.otklik.server.support.assertStatus
import ru.otklik.server.support.departmentId
import ru.otklik.server.support.json
import ru.otklik.server.support.list
import ru.otklik.server.support.long
import ru.otklik.server.support.surveyBody
import ru.otklik.server.surveys.service.AnswerValue
import ru.otklik.server.surveys.service.SubmitOutcome
import ru.otklik.server.surveys.service.SubmittedAnswer
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class SurveyConcurrencyIntegrationTest : IntegrationTest() {
    @Test
    fun `simultaneous submissions of one employee are saved exactly once`() = withApp {
        val hr = api.login("hr")
        val sales = departmentId(hr, "Продажи")
        val surveyId = api.post(
            "/api/v1/surveys",
            hr,
            surveyBody("Гонка ответов", true, listOf(sales)),
        ).json().long("id")
        api.post("/api/v1/surveys/$surveyId/publish", hr).assertStatus(HttpStatusCode.OK)
        val questionIds = api.get("/api/v1/surveys/$surveyId", hr).json().list("questions").map {
            it.jsonObject.long("id")
        }

        val participation = services.surveyParticipation
        val employee = actor("sales1")
        val answers = listOf(
            SubmittedAnswer(questionIds[0], AnswerValue.Score(4)),
            SubmittedAnswer(questionIds[1], AnswerValue.Score(9)),
        )

        val outcomes = runConcurrently(threads = 8) { participation.submit(employee, surveyId, answers) }

        assertEquals(1, outcomes.count { it.getOrNull() == SubmitOutcome.CREATED })
        assertEquals(7, outcomes.count { (it.exceptionOrNull() as? DomainException)?.code == "ALREADY_RESPONDED" })
        assertEquals(1L, TestDatabase.queryLong("SELECT count(*) FROM survey_responses WHERE survey_id = ?", surveyId))
    }

    @Test
    fun `simultaneous publications invite every participant once`() = withApp {
        val hr = api.login("hr")
        val sales = departmentId(hr, "Продажи")
        val surveyId = api.post(
            "/api/v1/surveys",
            hr,
            surveyBody("Гонка публикаций", true, listOf(sales)),
        ).json().long("id")

        val authoring = services.surveyAuthoring
        val hrActor = actor("hr")
        val outcomes = runConcurrently(threads = 5) { authoring.publish(hrActor, surveyId) }

        assertEquals(1, outcomes.count { it.isSuccess })
        assertEquals(4, outcomes.count { (it.exceptionOrNull() as? DomainException)?.code == "SURVEY_NOT_DRAFT" })
        assertEquals(
            3L,
            TestDatabase.queryLong("SELECT count(*) FROM survey_participants WHERE survey_id = ?", surveyId),
        )
        assertEquals(1L, TestDatabase.queryLong("SELECT count(*) FROM messages WHERE kind = 'SYSTEM'"))
    }

    private fun <T> runConcurrently(threads: Int, action: () -> T): List<Result<T>> {
        val pool = Executors.newFixedThreadPool(threads)
        val start = CountDownLatch(1)
        try {
            val futures = List(threads) {
                pool.submit(
                    Callable {
                        start.await()
                        runCatching(action)
                    },
                )
            }
            start.countDown()
            return futures.map { it.get(30, TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }
    }
}
