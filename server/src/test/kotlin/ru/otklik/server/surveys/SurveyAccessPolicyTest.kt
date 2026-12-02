package ru.otklik.server.surveys

import ru.otklik.server.common.Actor
import ru.otklik.server.common.Role
import ru.otklik.server.identity.service.Department
import ru.otklik.server.identity.service.DepartmentTree
import ru.otklik.server.surveys.service.ResultsScope
import ru.otklik.server.surveys.service.Survey
import ru.otklik.server.surveys.service.SurveyAccessPolicy
import ru.otklik.server.surveys.service.SurveyStatus
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SurveyAccessPolicyTest {
    private val policy = SurveyAccessPolicy()

    private val tree = DepartmentTree(
        listOf(
            Department(1, "Компания", null, null),
            Department(2, "Разработка", 1, 10),
            Department(3, "Бэкенд", 2, 11),
            Department(4, "Продажи", 1, 20),
        ),
    )
    private val hr = Actor(1, Role.HR)
    private val devLead = Actor(10, Role.EMPLOYEE)
    private val backendLead = Actor(11, Role.EMPLOYEE)
    private val salesLead = Actor(20, Role.EMPLOYEE)
    private val employee = Actor(30, Role.EMPLOYEE)
    private val admin = Actor(40, Role.ADMIN)

    private fun survey(author: Long, audience: Set<Long>) = Survey(
        id = 1, authorId = author, title = "t", description = "", isAnonymous = true, status = SurveyStatus.CLOSED,
        durationDays = 7, audienceDepartmentIds = audience, version = 0, createdAt = Instant.EPOCH,
        publishedAt = Instant.EPOCH, endsAt = Instant.EPOCH, closedAt = Instant.EPOCH, questions = emptyList(),
    )

    @Test
    fun `who can create surveys for which audience`() {
        assertTrue(policy.canCreateFor(hr, emptySet(), tree))
        assertTrue(policy.canCreateFor(devLead, setOf(2, 3), tree))
        assertTrue(policy.canCreateFor(devLead, setOf(3), tree))
        assertFalse(policy.canCreateFor(devLead, emptySet(), tree), "опрос на всю компанию создаёт только HR")
        assertFalse(policy.canCreateFor(devLead, setOf(4), tree), "чужой отдел")
        assertFalse(policy.canCreateFor(backendLead, setOf(2), tree), "вышестоящий отдел")
        assertFalse(policy.canCreateFor(employee, setOf(2), tree))
        assertFalse(policy.canCreateFor(admin, emptySet(), tree))
    }

    @Test
    fun `author and hr see everything with participation`() {
        val companySurvey = survey(author = hr.userId, audience = emptySet())
        assertEquals(
            ResultsScope(null, includeParticipation = true),
            policy.resultsScope(hr, companySurvey, tree, null, false, false),
        )
        assertEquals(setOf(2L, 3L), policy.resultsScope(hr, companySurvey, tree, 2, false, false)?.departmentIds)
    }

    @Test
    fun `manager sees only own departments within audience`() {
        val companySurvey = survey(author = hr.userId, audience = emptySet())
        assertEquals(setOf(2L, 3L), policy.resultsScope(devLead, companySurvey, tree, null, true, false)?.departmentIds)
        assertEquals(setOf(3L), policy.resultsScope(devLead, companySurvey, tree, 3, true, false)?.departmentIds)
        assertNull(policy.resultsScope(devLead, companySurvey, tree, 4, true, false))

        val salesSurvey = survey(author = hr.userId, audience = setOf(4))
        assertNull(policy.resultsScope(devLead, salesSurvey, tree, null, false, false))
        assertEquals(setOf(4L), policy.resultsScope(salesLead, salesSurvey, tree, null, true, false)?.departmentIds)
    }

    @Test
    fun `participant sees overall results only after report`() {
        val companySurvey = survey(author = hr.userId, audience = emptySet())
        assertNull(
            policy.resultsScope(employee, companySurvey, tree, null, isParticipant = true, reportPublished = false),
        )
        assertEquals(
            ResultsScope(null, includeParticipation = false),
            policy.resultsScope(employee, companySurvey, tree, null, isParticipant = true, reportPublished = true),
        )
        assertNull(policy.resultsScope(employee, companySurvey, tree, 2, isParticipant = true, reportPublished = true))
        assertNull(
            policy.resultsScope(employee, companySurvey, tree, null, isParticipant = false, reportPublished = true),
        )
    }
}
