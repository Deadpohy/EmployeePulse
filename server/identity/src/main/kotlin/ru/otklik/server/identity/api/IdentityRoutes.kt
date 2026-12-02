package ru.otklik.server.identity.api

import io.ktor.http.HttpStatusCode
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
import ru.otklik.server.common.io
import ru.otklik.server.common.pageRequest
import ru.otklik.server.common.toDto
import ru.otklik.server.identity.service.AuthService
import ru.otklik.server.identity.service.CreateUserCommand
import ru.otklik.server.identity.service.OrgAdminService
import ru.otklik.server.identity.service.UpdateUserCommand
import ru.otklik.server.identity.service.UserDirectory

fun Route.authRoutes(auth: AuthService) {
    post("/auth/login") {
        val request = call.receive<LoginRequest>()
        val result = io { auth.login(request.email, request.password) }
        call.respond(
            LoginResponse(
                accessToken = result.token.value,
                tokenType = "Bearer",
                expiresAt = result.token.expiresAt.toString(),
                user = result.user.toDto(),
            ),
        )
    }
}

fun Route.identityRoutes(org: OrgAdminService, directory: UserDirectory) {
    get("/me") {
        val actor = call.actor()
        val (user, managed) = io { org.getUser(actor.userId) to directory.departmentTree().managedBy(actor.userId) }
        call.respond(MeResponse(user.toDto(), managed.sorted()))
    }

    get("/users") {
        val page = call.pageRequest()
        val query = call.request.queryParameters["query"]
        call.respond(io { org.searchUsers(query, page) }.toDto { it.toDto() })
    }

    get("/users/{id}") {
        val id = call.idParameter()
        call.respond(io { org.getUser(id) }.toDto())
    }

    get("/departments") {
        call.respond(io { org.listDepartments() }.map { it.toDto() })
    }

    route("/admin") {
        post("/users") {
            val actor = call.actor()
            val request = call.receive<CreateUserRequest>()
            val command = CreateUserCommand(
                email = request.email,
                fullName = request.fullName,
                position = request.position,
                departmentId = request.departmentId,
                role = request.role,
                password = request.password,
            )
            call.respond(HttpStatusCode.Created, io { org.createUser(actor, command) }.toDto())
        }

        patch("/users/{id}") {
            val actor = call.actor()
            val id = call.idParameter()
            val request = call.receive<UpdateUserRequest>()
            val command = UpdateUserCommand(
                fullName = request.fullName,
                position = request.position,
                departmentId = request.departmentId,
                role = request.role,
                status = request.status,
            )
            call.respond(io { org.updateUser(actor, id, command) }.toDto())
        }

        post("/departments") {
            val actor = call.actor()
            val request = call.receive<CreateDepartmentRequest>()
            call.respond(
                HttpStatusCode.Created,
                io {
                    org.createDepartment(actor, request.name, request.parentId)
                }.toDto(),
            )
        }

        put("/departments/{id}/head") {
            val actor = call.actor()
            val id = call.idParameter()
            val request = call.receive<AssignHeadRequest>()
            call.respond(io { org.assignHead(actor, id, request.userId) }.toDto())
        }

        delete("/departments/{id}/head") {
            val actor = call.actor()
            val id = call.idParameter()
            call.respond(io { org.removeHead(actor, id) }.toDto())
        }
    }
}
