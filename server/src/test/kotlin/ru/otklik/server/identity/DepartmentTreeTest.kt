package ru.otklik.server.identity

import ru.otklik.server.identity.service.Department
import ru.otklik.server.identity.service.DepartmentTree
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DepartmentTreeTest {
    private val tree = DepartmentTree(
        listOf(
            Department(1, "Компания", parentId = null, headId = null),
            Department(2, "Разработка", parentId = 1, headId = 10),
            Department(3, "Бэкенд", parentId = 2, headId = null),
            Department(4, "Продажи", parentId = 1, headId = 20),
        ),
    )

    @Test
    fun `subtree contains department and all nested ones`() {
        assertEquals(setOf(2L, 3L), tree.subtree(2))
        assertEquals(setOf(1L, 2L, 3L, 4L), tree.subtree(1))
    }

    @Test
    fun `subtree of unknown department is empty`() {
        assertTrue(tree.subtree(99).isEmpty())
    }

    @Test
    fun `manager rights cover headed departments with nested ones`() {
        assertEquals(setOf(2L, 3L), tree.managedBy(10))
        assertEquals(setOf(4L), tree.managedBy(20))
        assertTrue(tree.managedBy(30).isEmpty())
    }

    @Test
    fun `cycle in data does not hang traversal`() {
        val broken = DepartmentTree(
            listOf(
                Department(1, "A", parentId = 2, headId = null),
                Department(2, "B", parentId = 1, headId = null),
            ),
        )
        assertEquals(setOf(1L, 2L), broken.subtree(1))
    }
}
