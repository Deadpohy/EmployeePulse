package ru.otklik.server.mail.api

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import ru.otklik.server.common.actor
import ru.otklik.server.common.idParameter
import ru.otklik.server.common.invalidField
import ru.otklik.server.common.io
import ru.otklik.server.common.pageRequest
import ru.otklik.server.common.toDto
import ru.otklik.server.mail.service.Folder
import ru.otklik.server.mail.service.MailService
import ru.otklik.server.mail.service.MailingListService
import ru.otklik.server.mail.service.SendMessageCommand
import ru.otklik.server.mail.service.UpdateEntryCommand

fun Route.mailRoutes(mail: MailService, mailingLists: MailingListService) {
    route("/mail") {
        get("/folders") {
            val actor = call.actor()
            call.respond(io { mail.folders(actor) }.map { it.toDto() })
        }

        get("/folders/{folder}/messages") {
            val actor = call.actor()
            val folder = call.folderParameter()
            val page = call.pageRequest()
            call.respond(io { mail.listFolder(actor, folder, page) }.toDto { it.toDto() })
        }

        post("/messages") {
            val actor = call.actor()
            val request = call.receive<SendMessageRequest>()
            val command = SendMessageCommand(
                to = request.to,
                cc = request.cc,
                bcc = request.bcc,
                subject = request.subject,
                body = request.body,
                replyToMessageId = request.replyToMessageId,
            )
            call.respond(HttpStatusCode.Created, io { mail.send(actor, command) }.toDto())
        }

        get("/messages/{id}") {
            val actor = call.actor()
            val id = call.idParameter()
            call.respond(io { mail.open(actor, id) }.toDto())
        }

        get("/messages/{id}/thread") {
            val actor = call.actor()
            val id = call.idParameter()
            call.respond(io { mail.thread(actor, id) }.map { it.toDto() })
        }

        patch("/messages/{id}") {
            val actor = call.actor()
            val id = call.idParameter()
            val request = call.receive<UpdateMessageRequest>()
            val command = UpdateEntryCommand(request.isRead, request.isStarred, request.folder)
            call.respond(io { mail.update(actor, id, command) }.toDto())
        }

        delete("/messages/{id}") {
            val actor = call.actor()
            val id = call.idParameter()
            io { mail.deleteForever(actor, id) }
            call.respond(HttpStatusCode.NoContent)
        }

        get("/mailing-lists") {
            call.respond(io { mailingLists.listAll() }.map { it.toDto() })
        }

        get("/mailing-lists/{id}") {
            val id = call.idParameter()
            call.respond(io { mailingLists.get(id) }.toDto())
        }
    }

    route("/admin/mailing-lists") {
        post {
            val actor = call.actor()
            val request = call.receive<CreateMailingListRequest>()
            val list = io { mailingLists.create(actor, request.address, request.title, request.memberIds) }
            call.respond(HttpStatusCode.Created, list.toDto())
        }

        put("/{id}/members") {
            val actor = call.actor()
            val id = call.idParameter()
            val request = call.receive<ReplaceMembersRequest>()
            call.respond(io { mailingLists.replaceMembers(actor, id, request.memberIds) }.toDto())
        }
    }
}

private fun ApplicationCall.folderParameter(): Folder {
    val raw = parameters["folder"].orEmpty()
    return Folder.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        ?: throw invalidField("folder", "Допустимые папки: inbox, sent, archive, trash")
}
