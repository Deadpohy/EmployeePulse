package ru.otklik.client

data class Editor(
    val id: Long? = null,
    val version: Long? = null,
    val title: String = "",
    val description: String = "",
    val days: String = "7",
    val anonymous: Boolean = true,
    val audience: List<Long> = emptyList(),
    val questions: List<Question> = listOf(Question()),
) {
    fun problems(hr: Boolean): Map<String, String> = buildMap {
        if (title.isBlank()) put("title", "Укажите название опроса")
        if (title.length > 300) put("title", "Сократите название до 300 символов")
        if (description.length > 5000) put("description", "Сократите описание до 5000 символов")
        if (days.toIntOrNull() !in 1..30) put("durationDays", "Укажите от 1 до 30 дней")
        if (!hr && audience.isEmpty()) put("audienceDepartmentIds", "Выберите свой отдел")
        if (questions.size !in 1..30) put("questions", "Добавьте от 1 до 30 вопросов")
        questions.forEachIndexed { index, question ->
            val field = "questions[$index]"
            if (question.text.isBlank()) put("$field.text", "Напишите вопрос")
            if (question.text.length > 1000) put("$field.text", "Сократите вопрос до 1000 символов")
            if (question.type.choice) {
                val options = question.options.map { it.trim() }
                if (options.size !in 2..20 ||
                    options.any { it.length !in 1..200 } ||
                    options.distinct().size != options.size
                ) {
                    put("$field.options", "Добавьте от 2 до 20 разных вариантов, до 200 символов в каждом")
                }
            }
        }
    }

    fun draft() = SurveyDraft(
        title.trim(),
        description.trim(),
        days.toInt(),
        anonymous,
        audience,
        questions.map { it.copy(text = it.text.trim(), options = it.options.map(String::trim)) },
        version,
    )
}

fun Survey.editor() = Editor(
    id,
    version,
    title,
    description,
    durationDays.toString(),
    isAnonymous,
    audienceDepartmentIds,
    questions,
)
