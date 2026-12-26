package ru.otklik.server.support

import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlin.test.assertEquals

class Api(private val client: HttpClient) {
    suspend fun login(login: String, password: String = IntegrationTest.DEMO_PASSWORD): String {
        val response = post(
            "/api/v1/auth/login",
            token = null,
            body = buildJsonObject {
                put("email", IntegrationTest.email(login))
                put("password", password)
            },
        )
        response.assertStatus(HttpStatusCode.OK)
        return response.json().string("accessToken")
    }

    suspend fun get(path: String, token: String?): HttpResponse = client.get(path) { auth(token) }

    suspend fun post(path: String, token: String?, body: JsonElement? = null): HttpResponse = client.post(path) {
        auth(token)
        json(body)
    }

    suspend fun put(path: String, token: String?, body: JsonElement? = null): HttpResponse = client.put(path) {
        auth(token)
        json(body)
    }

    suspend fun patch(path: String, token: String?, body: JsonElement? = null): HttpResponse = client.patch(path) {
        auth(token)
        json(body)
    }

    suspend fun delete(path: String, token: String?): HttpResponse = client.delete(path) { auth(token) }

    private fun HttpRequestBuilder.auth(token: String?) {
        if (token != null) header(HttpHeaders.Authorization, "Bearer $token")
    }

    private fun HttpRequestBuilder.json(body: JsonElement?) {
        if (body != null) {
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
    }
}

suspend fun HttpResponse.json(): JsonObject = Json.parseToJsonElement(bodyAsText()).jsonObject

suspend fun HttpResponse.jsonList(): JsonArray = Json.parseToJsonElement(bodyAsText()).jsonArray

suspend fun HttpResponse.assertStatus(expected: HttpStatusCode) {
    assertEquals(expected, status, "Неожиданный статус, тело ответа: ${bodyAsText()}")
}

suspend fun HttpResponse.assertError(expected: HttpStatusCode, code: String) {
    assertStatus(expected)
    assertEquals(code, json().string("code"))
}

fun JsonObject.string(key: String): String = getValue(key).jsonPrimitive.content

fun JsonObject.long(key: String): Long = getValue(key).jsonPrimitive.long

fun JsonObject.obj(key: String): JsonObject = getValue(key).jsonObject

fun JsonObject.list(key: String): JsonArray = getValue(key).jsonArray

suspend fun AppContext.departmentId(token: String, name: String): Long =
    api.get("/api/v1/departments", token).jsonList()
        .map { it.jsonObject }
        .single { it.string("name") == name }
        .long("id")
