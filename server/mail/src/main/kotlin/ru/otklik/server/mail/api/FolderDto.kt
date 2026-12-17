package ru.otklik.server.mail.api

import kotlinx.serialization.Serializable
import ru.otklik.server.mail.service.Folder

@Serializable
data class FolderDto(val folder: Folder, val total: Long, val unread: Long)
