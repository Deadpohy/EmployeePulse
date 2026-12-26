package ru.otklik.server.identity.rpc

import io.grpc.Status
import io.grpc.stub.StreamObserver
import org.slf4j.LoggerFactory
import ru.otklik.rpc.Audience
import ru.otklik.rpc.DepartmentRecord
import ru.otklik.rpc.DepartmentsReply
import ru.otklik.rpc.DirectoryGrpc
import ru.otklik.rpc.Emails
import ru.otklik.rpc.Empty
import ru.otklik.rpc.Ids
import ru.otklik.rpc.People
import ru.otklik.rpc.Person
import ru.otklik.rpc.Session
import ru.otklik.rpc.Token
import ru.otklik.server.common.isDatabaseUnavailable
import ru.otklik.server.identity.service.AuthService
import ru.otklik.server.identity.service.User
import ru.otklik.server.identity.service.UserDirectory

class DirectoryEndpoint(private val directory: UserDirectory, private val auth: AuthService) :
    DirectoryGrpc.DirectoryImplBase() {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun authenticate(request: Token, response: StreamObserver<Session>) = response.reply {
        Session.newBuilder().apply {
            auth.authenticate(request.value)?.let { setUserId(it.userId).setRole(it.role.name) }
        }.build()
    }

    override fun findByIds(request: Ids, response: StreamObserver<People>) =
        response.reply { people(directory.findByIds(request.valuesList)) }

    override fun findByEmails(request: Emails, response: StreamObserver<People>) =
        response.reply { people(directory.findByEmails(request.valuesList)) }

    override fun activeUsers(request: Audience, response: StreamObserver<People>) = response.reply {
        people(directory.activeUsers(request.departments.valuesList.takeIf { request.hasDepartments() }))
    }

    override fun departments(request: Empty, response: StreamObserver<DepartmentsReply>) = response.reply {
        DepartmentsReply.newBuilder().addAllDepartments(
            directory.departmentTree().all.map { dept ->
                DepartmentRecord.newBuilder().setId(dept.id).setName(dept.name).apply {
                    dept.headId?.let(::setHeadId)
                    dept.parentId?.let(::setParentId)
                }.build()
            },
        ).build()
    }

    private fun people(users: List<User>): People = People.newBuilder().addAllUsers(
        users.map { user ->
            Person.newBuilder().setId(user.id).setFullName(user.fullName).setEmail(user.email)
                .setRole(user.role.name).setStatus(user.status.name).setCreatedAt(user.createdAt.toString()).apply {
                    user.departmentId?.let(::setDepartmentId)
                    user.position?.let(::setPosition)
                }.build()
        },
    ).build()

    private fun <T> StreamObserver<T>.reply(load: () -> T) {
        try {
            onNext(load())
            onCompleted()
        } catch (e: Exception) {
            log.error("Ошибка при чтении справочника", e)
            val status = if (e.isDatabaseUnavailable()) Status.UNAVAILABLE else Status.INTERNAL
            onError(status.asRuntimeException())
        }
    }
}
