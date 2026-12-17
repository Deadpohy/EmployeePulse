package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class Letter(
    val id: Long,
    val from: Person,
    val subject: String,
    val sentAt: String,
    val folder: Folder,
    val isRead: Boolean,
    val isStarred: Boolean,
    val preview: String = "",
    val body: String = "",
    val to: List<Person> = emptyList(),
    val cc: List<Person> = emptyList(),
    val bcc: List<Person> = emptyList(),
    val actionLink: String? = null,
) {
    val surveyId get() = actionLink?.takeIf { it.startsWith("otklik://surveys/") }
        ?.substringAfterLast('/')?.toLongOrNull()
}
