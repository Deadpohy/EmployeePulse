package ru.otklik.server.common

import kotlinx.serialization.Serializable

@Serializable
data class MailNotification(val recipientIds: List<Long>, val subject: String, val body: String, val actionLink: String)

fun interface NotificationSink {
    fun send(recipientIds: Collection<Long>, subject: String, body: String, actionLink: String)
}

const val NOTIFICATION_TOPIC = "survey-mail-v1"
