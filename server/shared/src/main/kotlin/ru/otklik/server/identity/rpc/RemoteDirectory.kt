package ru.otklik.server.identity.rpc

import io.grpc.ManagedChannelBuilder
import io.grpc.Status
import io.grpc.StatusRuntimeException
import ru.otklik.rpc.Audience
import ru.otklik.rpc.DirectoryGrpc
import ru.otklik.rpc.Emails
import ru.otklik.rpc.Empty
import ru.otklik.rpc.Ids
import ru.otklik.rpc.People
import ru.otklik.rpc.Token
import ru.otklik.server.common.Actor
import ru.otklik.server.common.DomainException
import ru.otklik.server.common.ErrorKind
import ru.otklik.server.common.Role
import ru.otklik.server.identity.service.Department
import ru.otklik.server.identity.service.DepartmentTree
import ru.otklik.server.identity.service.User
import ru.otklik.server.identity.service.UserDirectory
import ru.otklik.server.identity.service.UserStatus
import java.time.Instant
import java.util.concurrent.TimeUnit

class RemoteDirectory(target: String) :
    UserDirectory,
    AutoCloseable {
    private val retry = mapOf(
        "maxAttempts" to 3.0,
        "initialBackoff" to "0.1s",
        "maxBackoff" to "0.4s",
        "backoffMultiplier" to 2.0,
        "retryableStatusCodes" to listOf("UNAVAILABLE"),
    )
    private val channel = ManagedChannelBuilder.forTarget(target).usePlaintext().enableRetry()
        .defaultServiceConfig(
            mapOf(
                "methodConfig" to listOf(
                    mapOf(
                        "name" to listOf(mapOf("service" to DirectoryGrpc.SERVICE_NAME)),
                        "retryPolicy" to retry,
                    ),
                ),
            ),
        ).build()
    private val stub = DirectoryGrpc.newBlockingStub(channel)

    private fun <T> read(block: DirectoryGrpc.DirectoryBlockingStub.() -> T): T = try {
        stub.withDeadlineAfter(2, TimeUnit.SECONDS).block()
    } catch (e: StatusRuntimeException) {
        when (e.status.code) {
            Status.Code.DEADLINE_EXCEEDED, Status.Code.UNAVAILABLE ->
                throw DomainException(ErrorKind.UNAVAILABLE, "IDENTITY_UNAVAILABLE", "Справочник временно недоступен")
            else -> throw DomainException(ErrorKind.UPSTREAM, "IDENTITY_ERROR", "Ошибка сервиса идентификации")
        }
    }

    fun authenticate(token: String): Actor? = read {
        val session = authenticate(Token.newBuilder().setValue(token).build())
        if (session.hasUserId()) Actor(session.userId, Role.valueOf(session.role)) else null
    }

    override fun findByIds(ids: Collection<Long>): List<User> = if (ids.isEmpty()) {
        emptyList()
    } else {
        read {
            findByIds(Ids.newBuilder().addAllValues(ids).build()).users()
        }
    }

    override fun findByEmails(emails: Collection<String>): List<User> = if (emails.isEmpty()) {
        emptyList()
    } else {
        read {
            findByEmails(Emails.newBuilder().addAllValues(emails).build()).users()
        }
    }

    override fun activeUsers(departmentIds: Collection<Long>?): List<User> = read {
        activeUsers(
            Audience.newBuilder().apply {
                departmentIds?.let { setDepartments(Ids.newBuilder().addAllValues(it)) }
            }.build(),
        ).users()
    }

    override fun departmentTree(): DepartmentTree = read {
        DepartmentTree(
            departments(Empty.getDefaultInstance()).departmentsList.map { department ->
                Department(
                    department.id,
                    department.name,
                    department.parentId.takeIf { department.hasParentId() },
                    department.headId.takeIf { department.hasHeadId() },
                )
            },
        )
    }

    override fun close() {
        if (!channel.shutdown().awaitTermination(2, TimeUnit.SECONDS)) channel.shutdownNow()
    }

    private fun People.users(): List<User> = usersList.map { person ->
        User(
            person.id,
            person.email,
            person.fullName,
            person.position.takeIf { person.hasPosition() },
            person.departmentId.takeIf { person.hasDepartmentId() },
            Role.valueOf(person.role),
            UserStatus.valueOf(person.status),
            Instant.parse(person.createdAt),
        )
    }
}
