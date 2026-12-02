package ru.otklik.server.surveys.service

import ru.otklik.server.common.Validation
import ru.otklik.server.common.validate
import java.time.Instant

enum class SurveyStatus { DRAFT, ACTIVE, CLOSED, ARCHIVED }

enum class QuestionType {
    SCALE,

    ENPS,
    SINGLE_CHOICE,
    MULTIPLE_CHOICE,
    TEXT,
    ;

    val isChoice: Boolean get() = this == SINGLE_CHOICE || this == MULTIPLE_CHOICE

    val scoreRange: IntRange? get() = when (this) {
        SCALE -> 1..5
        ENPS -> 0..10
        else -> null
    }
}

data class Question(
    val id: Long,
    val position: Int,
    val type: QuestionType,
    val text: String,
    val required: Boolean,
    val options: List<String>,
)

data class Survey(
    val id: Long,
    val authorId: Long,
    val title: String,
    val description: String,
    val isAnonymous: Boolean,
    val status: SurveyStatus,
    val durationDays: Int,
    val audienceDepartmentIds: Set<Long>,
    val version: Long,
    val createdAt: Instant,
    val publishedAt: Instant?,
    val endsAt: Instant?,
    val closedAt: Instant?,
    val questions: List<Question>,
) {
    fun acceptsResponses(now: Instant): Boolean =
        status == SurveyStatus.ACTIVE && endsAt != null && now.isBefore(endsAt)

    val isFinished: Boolean get() = status == SurveyStatus.CLOSED || status == SurveyStatus.ARCHIVED
}

data class QuestionDraft(val type: QuestionType, val text: String, val required: Boolean, val options: List<String>)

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

data class SurveyReport(val surveyId: Long, val authorId: Long, val body: String, val publishedAt: Instant)

data class ParticipationStats(val invited: Long, val responded: Long) {
    val rate: Double get() = if (invited == 0L) 0.0 else responded.toDouble() / invited
}
