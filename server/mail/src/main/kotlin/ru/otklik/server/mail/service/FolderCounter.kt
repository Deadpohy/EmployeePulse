package ru.otklik.server.mail.service

data class FolderCounter(val folder: Folder, val total: Long, val unread: Long)
