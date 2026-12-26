package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class FolderCount(val folder: Folder, val unread: Int)
