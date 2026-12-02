package ru.otklik.server.surveys

import io.grpc.Server
import io.ktor.http.HttpStatusCode
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.jsonObject
import org.testcontainers.kafka.KafkaContainer
import ru.otklik.server.identity.startIdentity
import ru.otklik.server.mail.startMail
import ru.otklik.server.support.Api
import ru.otklik.server.support.IntegrationTest
import ru.otklik.server.support.answersBody
import ru.otklik.server.support.assertError
import ru.otklik.server.support.assertStatus
import ru.otklik.server.support.json
import ru.otklik.server.support.list
import ru.otklik.server.support.long
import ru.otklik.server.support.string
import ru.otklik.server.support.surveyBody
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class DistributedSurveyTest : IntegrationTest() {
    @Test
    fun `publish with mail offline then deliver once and accept an anonymous answer`() = runBlocking {
        val config = testConfig()
        KafkaContainer("apache/kafka:4.0.2").use { kafka ->
            kafka.start()
            lateinit var grpc: Server
            val identity = TestApplication {
                environment { this.config = MapApplicationConfig() }
                application { grpc = startIdentity(config, clock, 0) }
            }
            identity.start()
            try {
                val target = "localhost:${grpc.port}"
                val surveys = TestApplication {
                    environment { this.config = MapApplicationConfig() }
                    application { startSurveys(config.database, config.jobs, clock, target, kafka.bootstrapServers) }
                }
                surveys.start()
                try {
                    val auth = Api(identity.client)
                    val hr = auth.login("hr")
                    val employee = auth.login("dev1")
                    val api = Api(surveys.client)
                    val draft = api.post("/api/v1/surveys", hr, surveyBody("Нагрузка", true, emptyList()))
                    draft.assertStatus(HttpStatusCode.Created)
                    val id = draft.json().long("id")
                    val path = "/api/v1/surveys/$id"
                    api.post("$path/publish", hr).assertStatus(HttpStatusCode.OK)
                    api.post("$path/publish", hr).assertError(HttpStatusCode.Conflict, "SURVEY_NOT_DRAFT")

                    val mail = TestApplication {
                        environment { this.config = MapApplicationConfig() }
                        application {
                            startMail(config.database, config.jobs, clock, target, kafka.bootstrapServers, DOMAIN)
                        }
                    }
                    mail.start()
                    try {
                        val mailbox = Api(mail.client)
                        withContext(Dispatchers.IO) {
                            withTimeout(30_000) {
                                while (mailbox.get("/api/v1/mail/folders/inbox/messages", employee)
                                        .json().list("items").isEmpty()
                                ) {
                                    delay(100)
                                }
                            }
                        }
                        val message = mailbox.get("/api/v1/mail/folders/inbox/messages", employee)
                            .json().list("items").single().jsonObject
                        val details = mailbox.get("/api/v1/mail/messages/${message.long("id")}", employee)
                        assertEquals("otklik://surveys/$id", details.json().string("actionLink"))

                        val questions = api.get("$path/form", employee).json().list("questions").map {
                            it.jsonObject.long("id")
                        }
                        val answers = answersBody(questions, 4, 8)
                        api.put("$path/my-response", employee, answers).assertStatus(HttpStatusCode.Created)
                        api.put(
                            "$path/my-response",
                            employee,
                            answers,
                        ).assertError(HttpStatusCode.Conflict, "ALREADY_RESPONDED")

                        grpc.shutdownNow().awaitTermination(5, TimeUnit.SECONDS)
                        api.get(
                            "$path/form",
                            employee,
                        ).assertError(HttpStatusCode.ServiceUnavailable, "IDENTITY_UNAVAILABLE")
                    } finally {
                        mail.stop()
                    }
                } finally {
                    surveys.stop()
                }
            } finally {
                identity.stop()
            }
        }
    }
}
