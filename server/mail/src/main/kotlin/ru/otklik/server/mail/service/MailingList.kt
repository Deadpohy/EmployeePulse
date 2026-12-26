package ru.otklik.server.mail.service

data class MailingList(val id: Long, val address: String, val title: String, val memberIds: Set<Long>)
