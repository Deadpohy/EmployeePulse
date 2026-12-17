package ru.otklik.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class OtklikApi {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val http = HttpClient(OkHttp) {
        engine { config { retryOnConnectionFailure(false) } }
        followRedirects = false
        install(HttpRequestRetry) {
            noRetry()
            retryOnExceptionIf(maxRetries = 1) { request, cause ->
                request.method == HttpMethod.Get &&
                    cause is IOException &&
                    cause !is HttpRequestTimeoutException &&
                    cause !is SocketTimeoutException &&
                    cause !is ConnectTimeoutException
            }
            delayMillis { 100L }
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 5_000
            requestTimeoutMillis = 15_000
            socketTimeoutMillis = 15_000
        }
    }

    private var base = ""
    private var token = ""

    private suspend inline fun <reified T> call(
        path: String,
        method: HttpMethod = HttpMethod.Get,
        payload: String? = null,
    ): T {
        val mutation = method != HttpMethod.Get && path != "auth/login"
        try {
            val response = http.request("$base/$path") {
                this.method = method
                if (token.isNotEmpty()) bearerAuth(token)
                if (payload != null) {
                    contentType(ContentType.Application.Json)
                    setBody(payload)
                }
            }
            val text = response.bodyAsText()
            if (!response.status.isSuccess()) {
                val status = response.status.value
                val error = runCatching { json.decodeFromString<ApiError>(text) }.getOrNull()
                val expired = status == 401 && path != "auth/login"
                val message = when {
                    expired -> "Сеанс завершён. Войдите снова, чтобы продолжить."
                    status == 401 -> "Проверьте адрес почты и пароль."
                    status >= 500 -> "Сервис временно недоступен. Попробуйте позже."
                    status == 404 && path == "auth/login" -> "Проверьте адрес сервера и путь /api/v1."
                    error == null -> "Сервер отклонил запрос (HTTP $status). Проверьте данные."
                    error.details.isNotEmpty() -> error.details.first().message
                    else -> error.message
                }
                throw RequestFailure(
                    message,
                    error?.details.orEmpty().associate { it.field to it.message },
                    expired,
                    mutation && status >= 500,
                )
            }
            if (T::class == Unit::class) return Unit as T
            return json.decodeFromString<T>(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: RequestFailure) {
            throw e
        } catch (e: Exception) {
            val message = when (e) {
                is HttpRequestTimeoutException, is SocketTimeoutException ->
                    "Сервер долго не отвечает. Проверьте подключение."
                is SerializationException -> "Не удалось прочитать ответ сервера. Проверьте адрес API."
                else -> "Нет связи с сервером. Проверьте сеть и адрес подключения."
            }
            throw RequestFailure(message, uncertain = mutation)
        }
    }

    suspend fun login(address: String, email: String, password: String): Profile {
        base = address.trim().trimEnd('/')
        token = ""
        val body = json.encodeToString(LoginRequest(email.trim(), password))
        token = call<Session>("auth/login", HttpMethod.Post, body).accessToken
        return call("me")
    }

    fun logout() {
        token = ""
    }
    fun close() = http.close()

    suspend fun folders(): List<FolderCount> = call("mail/folders")
    suspend fun letters(folder: Folder, offset: Int): Page<Letter> =
        call("mail/folders/${folder.name}/messages?limit=30&offset=$offset")

    suspend fun open(id: Long): Letter = call("mail/messages/$id")
    suspend fun thread(id: Long): List<Letter> = call("mail/messages/$id/thread")
    suspend fun send(mail: OutgoingMail): Letter = call("mail/messages", HttpMethod.Post, json.encodeToString(mail))
    suspend fun update(id: Long, change: MailChange): Letter =
        call("mail/messages/$id", HttpMethod.Patch, json.encodeToString(change))

    suspend fun delete(id: Long): Unit = call("mail/messages/$id", HttpMethod.Delete)
    suspend fun departments(): List<Department> = call("departments")
    suspend fun surveys(managed: Boolean, offset: Int): Page<Survey> {
        val type = if (managed) "managed" else "assigned"
        return call("surveys/$type?limit=30&offset=$offset")
    }

    suspend fun overview(id: Long): Survey = call("surveys/$id")
    suspend fun form(id: Long): Survey = call("surveys/$id/form")
    suspend fun saveDraft(id: Long?, draft: SurveyDraft): Survey {
        val path = if (id == null) "surveys" else "surveys/$id"
        return call(path, if (id == null) HttpMethod.Post else HttpMethod.Put, json.encodeToString(draft))
    }

    suspend fun transition(id: Long, action: String): Survey = call("surveys/$id/$action", HttpMethod.Post)
    suspend fun answer(id: Long, answers: List<Answer>): Unit =
        call("surveys/$id/my-response", HttpMethod.Put, json.encodeToString(Submission(answers)))

    suspend fun results(id: Long): Results = call("surveys/$id/results")
    suspend fun report(id: Long, text: String): Report =
        call("surveys/$id/report", HttpMethod.Post, json.encodeToString(Report(text)))
}
