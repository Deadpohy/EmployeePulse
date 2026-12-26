package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class MailChange(val folder: Folder? = null, val isStarred: Boolean? = null)
