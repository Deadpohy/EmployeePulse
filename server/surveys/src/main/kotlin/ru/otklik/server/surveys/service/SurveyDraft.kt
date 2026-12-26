package ru.otklik.server.surveys.service

import ru.otklik.server.common.Validation
import ru.otklik.server.common.validate

data class SurveyDraft(
    val title: String,
    val description: String,
    val isAnonymous: Boolean,
    val durationDays: Int,
    val audienceDepartmentIds: Set<Long>,
    val questions: List<QuestionDraft>,
) {
    fun validated(): SurveyDraft {
        validate {
            text(title, "title", max = 300)
            text(description, "description", max = 5_000, required = false)
            rule(durationDays in 1..MAX_DURATION_DAYS, "durationDays", "От 1 до $MAX_DURATION_DAYS дней")
            rule(questions.isNotEmpty(), "questions", "Добавьте хотя бы один вопрос")
            rule(questions.size <= MAX_QUESTIONS, "questions", "Не больше $MAX_QUESTIONS вопросов")
            questions.forEachIndexed { index, question -> validateQuestion(question, "questions[$index]") }
        }
        return copy(
            title = title.trim(),
            description = description.trim(),
            questions = questions.map { q -> q.copy(text = q.text.trim(), options = q.options.map { it.trim() }) },
        )
    }

    private fun Validation.validateQuestion(question: QuestionDraft, field: String) {
        text(question.text, "$field.text", max = 1_000)
        if (question.type.isChoice) {
            val options = question.options.map { it.trim() }
            rule(options.size in 2..MAX_OPTIONS, "$field.options", "Нужно от 2 до $MAX_OPTIONS вариантов ответа")
            rule(
                options.none {
                    it.isEmpty() || it.length > 200
                },
                "$field.options",
                "Вариант ответа должен быть длиной от 1 до 200 символов",
            )
            rule(options.toSet().size == options.size, "$field.options", "Варианты ответа не должны повторяться")
        } else {
            rule(question.options.isEmpty(), "$field.options", "Варианты ответа задаются только для вопросов с выбором")
        }
    }

    companion object {
        const val MAX_QUESTIONS = 30
        const val MAX_OPTIONS = 20
        const val MAX_DURATION_DAYS = 30
    }
}
