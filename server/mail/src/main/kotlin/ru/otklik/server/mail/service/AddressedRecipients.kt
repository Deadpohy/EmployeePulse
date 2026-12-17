package ru.otklik.server.mail.service

data class AddressedRecipients(val to: List<String>, val cc: List<String>, val bcc: List<String>)
