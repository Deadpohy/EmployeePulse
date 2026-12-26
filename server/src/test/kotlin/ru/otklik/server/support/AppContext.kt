package ru.otklik.server.support

import ru.otklik.server.Services
import ru.otklik.server.common.Actor

class AppContext(val api: Api, val services: Services) {
    fun actor(login: String): Actor {
        val user = services.directory.findByEmails(listOf(IntegrationTest.email(login))).single()
        return Actor(user.id, user.role)
    }

    fun userId(login: String): Long = actor(login).userId
}
