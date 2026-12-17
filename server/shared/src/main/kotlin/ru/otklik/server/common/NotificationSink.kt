package ru.otklik.server.common

fun interface NotificationSink {
    fun send(recipientIds: Collection<Long>, subject: String, body: String, actionLink: String)
}
