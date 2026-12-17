package ru.otklik.client

data class MailForm(
    val to: String = "",
    val cc: String = "",
    val bcc: String = "",
    val subject: String = "",
    val body: String = "",
    val replyTo: Long? = null,
) {
    private fun addresses(raw: String) = raw.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }

    fun outgoing() = OutgoingMail(addresses(to), addresses(cc), addresses(bcc), subject.trim(), body, replyTo)

    fun problems() = buildMap {
        val mail = outgoing()
        val addresses = mail.to + mail.cc + mail.bcc
        if (addresses.isEmpty()) put("to", "Добавьте хотя бы одного получателя")
        if (addresses.size > 200) put("to", "В одном письме может быть до 200 адресов")
        for ((key, group) in mapOf("to" to mail.to, "cc" to mail.cc, "bcc" to mail.bcc)) {
            if (group.any { !emailPattern.matches(it) }) put(key, "Проверьте адреса и разделите их запятыми")
        }
        if (subject.length > 500) put("subject", "Сократите тему до 500 символов")
        if (body.length > 50_000) put("body", "Сократите текст до 50 000 символов")
        if (body.isBlank() && subject.isBlank()) put("body", "Напишите текст письма или укажите тему")
    }
}
