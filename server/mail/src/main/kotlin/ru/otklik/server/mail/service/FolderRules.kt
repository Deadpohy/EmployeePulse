package ru.otklik.server.mail.service

object FolderRules {
    fun canMove(isOutgoing: Boolean, target: Folder): Boolean = when (target) {
        Folder.INBOX -> !isOutgoing
        Folder.SENT -> isOutgoing
        Folder.ARCHIVE, Folder.TRASH -> true
    }

    const val TRASH_RETENTION_DAYS = 30L
}
