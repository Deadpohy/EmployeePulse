package ru.otklik.server.surveys.service

import ru.otklik.server.common.Actor
import ru.otklik.server.common.Role
import ru.otklik.server.identity.service.DepartmentTree

data class ResultsScope(val departmentIds: Set<Long>?, val includeParticipation: Boolean)

class SurveyAccessPolicy {
    fun canCreateFor(actor: Actor, audience: Set<Long>, tree: DepartmentTree): Boolean = when (actor.role) {
        Role.HR -> true
        Role.EMPLOYEE -> audience.isNotEmpty() && tree.managedBy(actor.userId).containsAll(audience)
        Role.ADMIN -> false
    }

    fun canManage(actor: Actor, survey: Survey): Boolean = actor.role == Role.HR || survey.authorId == actor.userId

    fun resultsScope(
        actor: Actor,
        survey: Survey,
        tree: DepartmentTree,
        requestedDepartmentId: Long?,
        isParticipant: Boolean,
        reportPublished: Boolean,
    ): ResultsScope? {
        if (canManage(actor, survey)) {
            return if (requestedDepartmentId == null) {
                ResultsScope(departmentIds = null, includeParticipation = true)
            } else {
                ResultsScope(tree.subtree(requestedDepartmentId), includeParticipation = false)
            }
        }

        val audience = if (survey.audienceDepartmentIds.isEmpty()) {
            tree.ids
        } else {
            tree.subtreeOf(
                survey.audienceDepartmentIds,
            )
        }
        val visible = tree.managedBy(actor.userId) intersect audience
        if (visible.isNotEmpty()) {
            return when {
                requestedDepartmentId == null -> ResultsScope(visible, includeParticipation = false)
                requestedDepartmentId in visible ->
                    ResultsScope(tree.subtree(requestedDepartmentId) intersect visible, includeParticipation = false)
                else -> null
            }
        }

        if (isParticipant && reportPublished && requestedDepartmentId == null) {
            return ResultsScope(departmentIds = null, includeParticipation = false)
        }
        return null
    }
}
