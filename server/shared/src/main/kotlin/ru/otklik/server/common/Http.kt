package ru.otklik.server.common

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.principal
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.UnsupportedMediaTypeException
import io.ktor.server.plugins.callid.CallId
import io.ktor.server.plugins.callid.callIdMdc
import io.ktor.server.plugins.callid.generate
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.slf4j.event.Level
import java.sql.SQLException

data class AuthPrincipal(val actor: Actor)

suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

fun ApplicationCall.actor(): Actor =
    principal<AuthPrincipal>()?.actor ?: throw unauthorized("UNAUTHORIZED", "Требуется вход")

fun ApplicationCall.idParameter(name: String = "id"): Long {
    val id = parameters[name]?.toLongOrNull()
    if (id == null || id <= 0) throw invalidField(name, "Ожидается положительное целое число")
    return id
}

fun ApplicationCall.optionalLongQuery(name: String): Long? {
    val raw = request.queryParameters[name] ?: return null
    return raw.toLongOrNull() ?: throw invalidField(name, "Ожидается целое число")
}

fun ApplicationCall.pageRequest(): PageRequest {
    val limit = request.queryParameters["limit"]?.let {
        it.toIntOrNull() ?: throw invalidField("limit", "Ожидается целое число")
    } ?: PageRequest.DEFAULT_LIMIT
    val offset = optionalLongQuery("offset") ?: 0
    return PageRequest(limit, offset)
}

@Serializable
data class HealthResponse(val status: String)

fun Route.healthRoutes() {
    get("/health") {
        call.respond(HealthResponse(status = "UP"))
    }
}

@Serializable
data class ErrorResponse(val code: String, val message: String, val details: List<ErrorDetail> = emptyList())

@Serializable
data class ErrorDetail(val field: String, val message: String)

@Serializable
data class PageDto<T>(val items: List<T>, val total: Long, val limit: Int, val offset: Long)

fun <T, R> Page<T>.toDto(transform: (T) -> R): PageDto<R> = PageDto(items.map(transform), total, limit, offset)

fun ErrorKind.toHttpStatus(): HttpStatusCode = when (this) {
    ErrorKind.VALIDATION -> HttpStatusCode.BadRequest
    ErrorKind.UNAUTHORIZED -> HttpStatusCode.Unauthorized
    ErrorKind.FORBIDDEN -> HttpStatusCode.Forbidden
    ErrorKind.NOT_FOUND -> HttpStatusCode.NotFound
    ErrorKind.UNAVAILABLE -> HttpStatusCode.ServiceUnavailable
    ErrorKind.UPSTREAM -> HttpStatusCode.BadGateway
    ErrorKind.CONFLICT -> HttpStatusCode.Conflict
}

fun Application.configureHttp() {
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            },
        )
    }

    install(CallId) {
        retrieveFromHeader(HttpHeaders.XRequestId)
        generate(16, "0123456789abcdef")
        replyToHeader(HttpHeaders.XRequestId)
    }

    install(CallLogging) {
        level = Level.INFO
        callIdMdc("requestId")
        filter { call -> call.request.path().startsWith("/api") }
    }

    install(StatusPages) {
        exception<DomainException> { call, cause ->
            call.respond(
                cause.kind.toHttpStatus(),
                ErrorResponse(cause.code, cause.message, cause.details.map { ErrorDetail(it.field, it.message) }),
            )
        }
        exception<BadRequestException> { call, cause ->
            val reason = generateSequence<Throwable>(cause) { it.cause }.last().message ?: cause.message
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("BAD_REQUEST", "Некорректный запрос: $reason"))
        }
        exception<UnsupportedMediaTypeException> { call, _ ->
            call.respond(
                HttpStatusCode.UnsupportedMediaType,
                ErrorResponse("UNSUPPORTED_MEDIA_TYPE", "Ожидается Content-Type: application/json"),
            )
        }
        exception<SQLException> { call, cause ->
            val transient = cause.isDatabaseUnavailable()
            val status = if (transient) HttpStatusCode.ServiceUnavailable else HttpStatusCode.InternalServerError
            call.application.environment.log.error("Ошибка базы данных", cause)
            val error = if (transient) {
                ErrorResponse("DATABASE_UNAVAILABLE", "База данных временно недоступна")
            } else {
                ErrorResponse("INTERNAL_ERROR", "Внутренняя ошибка сервера")
            }
            call.respond(status, error)
        }
        exception<Throwable> { call, cause ->
            if (cause is CancellationException) throw cause
            call.application.environment.log.error(
                "Необработанная ошибка: ${call.request.httpMethod.value} ${call.request.path()}",
                cause,
            )
            call.respond(
                HttpStatusCode.InternalServerError,
                ErrorResponse("INTERNAL_ERROR", "Внутренняя ошибка сервера"),
            )
        }
        status(HttpStatusCode.NotFound) { call, status ->
            call.respond(status, ErrorResponse("NOT_FOUND", "Ресурс не найден"))
        }
        status(HttpStatusCode.MethodNotAllowed) { call, status ->
            call.respond(status, ErrorResponse("METHOD_NOT_ALLOWED", "Метод не поддерживается"))
        }
        status(HttpStatusCode.Unauthorized) { call, status ->
            call.respond(
                status,
                ErrorResponse(
                    "UNAUTHORIZED",
                    "Требуется вход: передайте токен в заголовке Authorization: Bearer <token>",
                ),
            )
        }
    }
}
