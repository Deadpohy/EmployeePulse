package ru.otklik.client

import io.ktor.http.Url

internal val emailPattern = Regex("""[^\s@,;]+@[^\s@,;]+\.[^\s@,;]+""")

fun loginProblems(server: String, email: String, password: String): Map<String, String> = buildMap {
    val url = runCatching { Url(server.trim()) }.getOrNull()
    if (url == null ||
        !server.trim().matches(Regex("""https?://[^\s?#@]+""")) ||
        url.host.isBlank() ||
        url.user != null ||
        url.password != null
    ) {
        put("server", "Укажите полный адрес API, например http://localhost:8080/api/v1")
    }
    if (!emailPattern.matches(email.trim())) put("email", "Введите рабочую почту, например dev1@otklik.local")
    if (password.isEmpty()) put("password", "Введите пароль")
}

fun answerProblems(questions: List<Question>, answers: Map<Long, Answer>) = buildMap {
    questions.forEach { question ->
        val answer = answers[question.id]
        if (answer == null || answer.empty) {
            if (question.required) put(question.id.toString(), "Ответьте на этот вопрос")
        } else if ((answer.text?.trim()?.length ?: 0) > 2000) {
            put(question.id.toString(), "Сократите ответ до 2000 символов")
        }
    }
}
