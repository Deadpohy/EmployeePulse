package ru.otklik.server.identity

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import ru.otklik.server.support.IntegrationTest
import ru.otklik.server.support.assertError
import ru.otklik.server.support.assertStatus
import ru.otklik.server.support.departmentId
import ru.otklik.server.support.json
import ru.otklik.server.support.jsonList
import ru.otklik.server.support.list
import ru.otklik.server.support.obj
import ru.otklik.server.support.string
import kotlin.test.Test
import kotlin.test.assertEquals

class IdentityIntegrationTest : IntegrationTest() {
    @Test
    fun `admin logs in and sees own profile`() = withApp {
        val token = api.login("admin", ADMIN_PASSWORD)
        val me = api.get("/api/v1/me", token).also { it.assertStatus(HttpStatusCode.OK) }.json()
        assertEquals("ADMIN", me.obj("user").string("role"))
    }

    @Test
    fun `wrong password and missing token give 401 in common format`() = withApp {
        api.post(
            "/api/v1/auth/login",
            token = null,
            body = buildJsonObject {
                put("email", email("dev1"))
                put("password", "wrong-password")
            },
        ).assertError(HttpStatusCode.Unauthorized, "INVALID_CREDENTIALS")

        api.get("/api/v1/me", token = null).assertError(HttpStatusCode.Unauthorized, "UNAUTHORIZED")
    }

    @Test
    fun `manager rights cover headed department and nested ones`() = withApp {
        val token = api.login("dev.lead")
        val expected = setOf(departmentId(token, "Разработка"), departmentId(token, "Бэкенд"))
        val managed = api.get("/api/v1/me", token).json().list("managedDepartmentIds").map {
            it.jsonPrimitive.long
        }.toSet()
        assertEquals(expected, managed)
    }

    @Test
    fun `admin creates employee who can log in`() = withApp {
        val admin = api.login("admin", ADMIN_PASSWORD)
        val body = buildJsonObject {
            put("email", "  New.Person@OTKLIK.local ")
            put("fullName", "Новый Сотрудник")
            put("position", "Стажёр")
            put("password", "new-password-1")
        }
        val created = api.post("/api/v1/admin/users", admin, body)
        created.assertStatus(HttpStatusCode.Created)
        assertEquals("new.person@otklik.local", created.json().string("email"))

        api.login("new.person", "new-password-1")
        api.post("/api/v1/admin/users", admin, body).assertError(HttpStatusCode.Conflict, "EMAIL_TAKEN")
    }

    @Test
    fun `invalid user data is reported field by field`() = withApp {
        val admin = api.login("admin", ADMIN_PASSWORD)
        val response = api.post(
            "/api/v1/admin/users",
            admin,
            buildJsonObject {
                put("email", "someone@gmail.com")
                put("fullName", " ")
                put("password", "123")
            },
        )
        response.assertError(HttpStatusCode.BadRequest, "VALIDATION_FAILED")
        val fields = response.json().list("details").map { it.jsonObject.string("field") }.toSet()
        assertEquals(setOf("email", "fullName", "password"), fields)
    }

    @Test
    fun `request body without required fields gives 400`() = withApp {
        val admin = api.login("admin", ADMIN_PASSWORD)
        api.post("/api/v1/admin/users", admin, buildJsonObject { put("email", email("x")) })
            .assertError(HttpStatusCode.BadRequest, "BAD_REQUEST")
    }

    @Test
    fun `only admin manages users`() = withApp {
        val hr = api.login("hr")
        api.post(
            "/api/v1/admin/users",
            hr,
            buildJsonObject {
                put("email", email("someone"))
                put("fullName", "Кто-то")
                put("password", "password-123")
            },
        ).assertError(HttpStatusCode.Forbidden, "ADMIN_ONLY")
    }

    @Test
    fun `blocked employee loses access immediately`() = withApp {
        val admin = api.login("admin", ADMIN_PASSWORD)
        val employeeToken = api.login("dev1")

        api.patch("/api/v1/admin/users/${userId("dev1")}", admin, buildJsonObject { put("status", "BLOCKED") })
            .assertStatus(HttpStatusCode.OK)

        api.get("/api/v1/me", employeeToken).assertError(HttpStatusCode.Unauthorized, "UNAUTHORIZED")
        api.post(
            "/api/v1/auth/login",
            token = null,
            body = buildJsonObject {
                put("email", email("dev1"))
                put("password", DEMO_PASSWORD)
            },
        ).assertError(HttpStatusCode.Forbidden, "USER_BLOCKED")
    }

    @Test
    fun `admin cannot demote himself`() = withApp {
        val admin = api.login("admin", ADMIN_PASSWORD)
        api.patch("/api/v1/admin/users/${userId("admin")}", admin, buildJsonObject { put("role", "EMPLOYEE") })
            .assertError(HttpStatusCode.Conflict, "CANNOT_DEMOTE_SELF")
    }

    @Test
    fun `department head must work in that department`() = withApp {
        val admin = api.login("admin", ADMIN_PASSWORD)
        val development = departmentId(admin, "Разработка")
        api.put(
            "/api/v1/admin/departments/$development/head",
            admin,
            buildJsonObject { put("userId", userId("sales1")) },
        ).assertError(HttpStatusCode.Conflict, "HEAD_NOT_IN_DEPARTMENT")
    }

    @Test
    fun `employee directory is searchable`() = withApp {
        val token = api.login("dev1")
        val page = api.get("/api/v1/users?query=%D0%B8%D0%B2%D0%B0%D0%BD&limit=5", token).json()
        assertEquals(listOf(email("dev1")), page.list("items").map { it.jsonObject.string("email") })
        assertEquals(1L, page.getValue("total").jsonPrimitive.long)
        api.get("/api/v1/users?limit=1000", token).assertError(HttpStatusCode.BadRequest, "VALIDATION_FAILED")
    }

    @Test
    fun `health endpoint works without token`() = withApp {
        val health = api.get("/api/v1/health", token = null)
        health.assertStatus(HttpStatusCode.OK)
        assertEquals("UP", health.json().string("status"))
        api.get("/api/v1/departments", token = null).assertError(HttpStatusCode.Unauthorized, "UNAUTHORIZED")
        assertEquals(5, api.get("/api/v1/departments", api.login("dev1")).jsonList().size)
    }
}
