package ru.otklik.server.mail.api

import kotlinx.serialization.Serializable

@Serializable
data class ReplaceMembersRequest(val memberIds: List<Long>)
