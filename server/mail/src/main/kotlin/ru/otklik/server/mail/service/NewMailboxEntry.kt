package ru.otklik.server.mail.service

data class NewMailboxEntry(val ownerId: Long, val folder: Folder, val isRead: Boolean)
