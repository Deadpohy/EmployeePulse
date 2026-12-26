package ru.otklik.server.mail.api

import kotlinx.serialization.Serializable

@Serializable
data class CreateMailingListRequest(val address: String, val title: String, val memberIds: List<Long> = emptyList())
