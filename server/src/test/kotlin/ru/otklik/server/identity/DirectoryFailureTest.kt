package ru.otklik.server.identity

import io.grpc.ServerBuilder
import io.grpc.Status
import io.grpc.stub.StreamObserver
import ru.otklik.rpc.DepartmentsReply
import ru.otklik.rpc.DirectoryGrpc
import ru.otklik.rpc.Empty
import ru.otklik.server.common.DomainException
import ru.otklik.server.common.ErrorKind
import ru.otklik.server.identity.rpc.RemoteDirectory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DirectoryFailureTest {
    @Test
    fun `directory retries a transient read and surfaces a permanent error immediately`() {
        val attempts = AtomicInteger()
        val endpoint = object : DirectoryGrpc.DirectoryImplBase() {
            override fun departments(request: Empty, response: StreamObserver<DepartmentsReply>) {
                when (attempts.incrementAndGet()) {
                    1 -> response.onError(Status.UNAVAILABLE.asRuntimeException())
                    2 -> {
                        response.onNext(DepartmentsReply.getDefaultInstance())
                        response.onCompleted()
                    }
                    else -> response.onError(Status.INTERNAL.asRuntimeException())
                }
            }
        }
        val server = ServerBuilder.forPort(0).addService(endpoint).build().start()
        try {
            RemoteDirectory("localhost:${server.port}").use { directory ->
                assertTrue(directory.departmentTree().all.isEmpty())
                assertEquals(2, attempts.get())
                val failure = assertFailsWith<DomainException> { directory.departmentTree() }
                assertEquals(ErrorKind.UPSTREAM, failure.kind)
                assertEquals("IDENTITY_ERROR", failure.code)
                assertEquals(3, attempts.get())
            }
        } finally {
            server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS)
        }
    }
}
