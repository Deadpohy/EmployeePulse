package ru.otklik.server.identity.service

import ru.otklik.server.common.Role
import java.time.Instant

data class Department(
    val id: Long,
    val name: String,
    val parentId: Long?,
    val headId: Long?,
)

class DepartmentTree(departments: Collection<Department>) {
    val all: List<Department> = departments.sortedBy { it.id }
    private val byId = departments.associateBy { it.id }
    private val childrenByParent = departments.groupBy { it.parentId }

    operator fun get(id: Long): Department? = byId[id]

    operator fun contains(id: Long): Boolean = id in byId

    val ids: Set<Long> get() = byId.keys

    fun subtree(rootId: Long): Set<Long> {
        if (rootId !in byId) return emptySet()
        val result = linkedSetOf<Long>()
        val queue = ArrayDeque<Long>()
        queue.addLast(rootId)
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (result.add(id)) {
                childrenByParent[id].orEmpty().forEach { queue.addLast(it.id) }
            }
        }
        return result
    }

    fun subtreeOf(rootIds: Collection<Long>): Set<Long> = rootIds.flatMapTo(linkedSetOf()) { subtree(it) }

    fun managedBy(userId: Long): Set<Long> = subtreeOf(all.filter { it.headId == userId }.map { it.id })
}

enum class UserStatus { ACTIVE, BLOCKED }

data class User(
    val id: Long,
    val email: String,
    val fullName: String,
    val position: String?,
    val departmentId: Long?,
    val role: Role,
    val status: UserStatus,
    val createdAt: Instant,
) {
    val isActive: Boolean get() = status == UserStatus.ACTIVE
}

data class NewUser(
    val email: String,
    val fullName: String,
    val position: String?,
    val departmentId: Long?,
    val role: Role,
)

data class UserCredentials(val user: User, val passwordHash: String)
