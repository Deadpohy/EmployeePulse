package ru.otklik.server.mail.api

import kotlinx.serialization.Serializable

@Serializable
data class CorrespondentDto(val userId: Long?, val email: String?, val name: String)
