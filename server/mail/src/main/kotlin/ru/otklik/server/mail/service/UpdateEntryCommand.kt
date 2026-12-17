package ru.otklik.server.mail.service

data class UpdateEntryCommand(val isRead: Boolean? = null, val isStarred: Boolean? = null, val folder: Folder? = null)
