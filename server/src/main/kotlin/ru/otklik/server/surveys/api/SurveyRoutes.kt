package ru.otklik.server.surveys.api

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import ru.otklik.server.common.actor
import ru.otklik.server.common.idParameter
import ru.otklik.server.common.invalidField
import ru.otklik.server.common.io
import ru.otklik.server.common.optionalLongQuery
import ru.otklik.server.common.pageRequest
import ru.otklik.server.common.toDto
import ru.otklik.server.surveys.service.SubmitOutcome
import ru.otklik.server.surveys.service.SurveyAuthoringService
import ru.otklik.server.surveys.service.SurveyParticipationService
import ru.otklik.server.surveys.service.SurveyResultsService

fun Route.surveyRoutes(
    authoring: SurveyAuthoringService,
    participation: SurveyParticipationService,
    results: SurveyResultsService,
) {
    route("/surveys") {
        post {
            val actor = call.actor()
            val draft = call.receive<SurveyRequest>().toDraft()
            call.respond(HttpStatusCode.Created, io { authoring.create(actor, draft) }.toDto())
        }

        get("/managed") {
            val actor = call.actor()
            val page = call.pageRequest()
            call.respond(io { authoring.listManaged(actor, page) }.toDto { it.toSummaryDto() })
        }

        get("/assigned") {
            val actor = call.actor()
            val page = call.pageRequest()
            call.respond(io { participation.listAssigned(actor, page) }.toDto { it.toDto() })
        }

        route("/{id}") {
            get {
                val actor = call.actor()
                val id = call.idParameter()
                call.respond(io { authoring.overview(actor, id) }.toDto())
            }

            put {
                val actor = call.actor()
                val id = call.idParameter()
                val request = call.receive<SurveyRequest>()
                val version = request.version
                    ?: throw invalidField("version", "Укажите версию опроса, которую вы редактируете")
                call.respond(io { authoring.update(actor, id, version, request.toDraft()) }.toDto())
            }

            delete {
                val actor = call.actor()
                val id = call.idParameter()
                io { authoring.delete(actor, id) }
                call.respond(HttpStatusCode.NoContent)
            }

            post("/publish") {
                val actor = call.actor()
                val id = call.idParameter()
                call.respond(io { authoring.publish(actor, id) }.toDto())
            }

            post("/close") {
                val actor = call.actor()
                val id = call.idParameter()
                call.respond(io { authoring.close(actor, id) }.toDto())
            }

            post("/archive") {
                val actor = call.actor()
                val id = call.idParameter()
                call.respond(io { authoring.archive(actor, id) }.toDto())
            }

            get("/form") {
                val actor = call.actor()
                val id = call.idParameter()
                call.respond(io { participation.form(actor, id) }.toDto())
            }

            put("/my-response") {
                val actor = call.actor()
                val id = call.idParameter()
                val answers = call.receive<SubmitResponseRequest>().answers.toSubmittedAnswers()
                val outcome = io { participation.submit(actor, id, answers) }
                val status = if (outcome == SubmitOutcome.CREATED) HttpStatusCode.Created else HttpStatusCode.OK
                call.respond(status, SubmitResponseResult(outcome))
            }

            get("/results") {
                val actor = call.actor()
                val id = call.idParameter()
                val departmentId = call.optionalLongQuery("departmentId")
                call.respond(io { results.results(actor, id, departmentId) }.toDto())
            }

            post("/report") {
                val actor = call.actor()
                val id = call.idParameter()
                val request = call.receive<PublishReportRequest>()
                call.respond(HttpStatusCode.Created, io { authoring.publishReport(actor, id, request.body) }.toDto())
            }
        }
    }
}
