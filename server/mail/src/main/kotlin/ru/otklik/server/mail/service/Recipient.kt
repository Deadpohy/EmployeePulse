package ru.otklik.server.mail.service

data class Recipient(val userId: Long, val type: RecipientType, val viaListId: Long?)
