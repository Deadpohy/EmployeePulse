package ru.otklik.server.mail.api

import kotlinx.serialization.Serializable
import ru.otklik.server.mail.service.Folder

@Serializable
data class UpdateMessageRequest(
    val isRead: Boolean? = null,
    val isStarred: Boolean? = null,
    val folder: Folder? = null,
)
