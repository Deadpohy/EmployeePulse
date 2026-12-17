package ru.otklik.server.mail.api

import kotlinx.serialization.Serializable

@Serializable
data class MailingListDto(val id: Long, val address: String, val title: String, val memberIds: List<Long>)
