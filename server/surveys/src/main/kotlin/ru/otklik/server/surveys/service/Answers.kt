package ru.otklik.server.surveys.service

import ru.otklik.server.common.FieldError
import ru.otklik.server.common.validationFailed

sealed interface AnswerValue {
    data class Score(val value: Int) : AnswerValue

    data class Choice(val optionIndexes: List<Int>) : AnswerValue

    data class Text(val value: String) : AnswerValue
}

data class SubmittedAnswer(val questionId: Long, val value: AnswerValue)

object AnswerValidator {
    const val MAX_TEXT_LENGTH = 2_000

    fun validate(questions: List<Question>, answers: List<SubmittedAnswer>): List<SubmittedAnswer> {
        val errors = mutableListOf<FieldError>()
        val questionsById = questions.associateBy { it.id }
        val seen = mutableSetOf<Long>()
        val normalized = mutableListOf<SubmittedAnswer>()

        answers.forEachIndexed { index, answer ->
            val field = "answers[$index]"
            val question = questionsById[answer.questionId]
            when {
                question == null -> errors += FieldError(field, "Вопрос ${answer.questionId} не входит в опрос")
                !seen.add(answer.questionId) ->
                    errors +=
                        FieldError(field, "Повторный ответ на вопрос ${answer.questionId}")
                else -> {
                    val problem = checkValue(question, answer.value)
                    if (problem != null) {
                        errors += FieldError(field, problem)
                    } else {
                        normalized += SubmittedAnswer(question.id, normalize(answer.value))
                    }
                }
            }
        }

        questions.filter { it.required && it.id !in seen }.forEach {
            errors += FieldError("answers", "Нет ответа на обязательный вопрос ${it.id} «${it.text}»")
        }

        if (errors.isNotEmpty()) throw validationFailed(errors)
        return normalized
    }

    private fun checkValue(question: Question, value: AnswerValue): String? = when (question.type) {
        QuestionType.SCALE, QuestionType.ENPS -> {
            val range = requireNotNull(question.type.scoreRange)
            when {
                value !is AnswerValue.Score -> "Ожидается оценка (score)"
                value.value !in range -> "Оценка должна быть от ${range.first} до ${range.last}"
                else -> null
            }
        }

        QuestionType.SINGLE_CHOICE, QuestionType.MULTIPLE_CHOICE -> {
            val indexes = (value as? AnswerValue.Choice)?.optionIndexes
            when {
                indexes == null -> "Ожидается выбор вариантов (selectedOptions)"
                indexes.isEmpty() -> "Выберите хотя бы один вариант"
                question.type == QuestionType.SINGLE_CHOICE && indexes.size != 1 -> "Можно выбрать только один вариант"
                indexes.toSet().size != indexes.size -> "Варианты не должны повторяться"
                indexes.any { it !in question.options.indices } ->
                    "Номер варианта должен быть от 0 до ${question.options.lastIndex}"
                else -> null
            }
        }

        QuestionType.TEXT -> {
            val text = (value as? AnswerValue.Text)?.value?.trim()
            when {
                text == null -> "Ожидается текстовый ответ (text)"
                text.isEmpty() -> "Ответ не может быть пустым"
                text.length > MAX_TEXT_LENGTH -> "Не длиннее $MAX_TEXT_LENGTH символов"
                else -> null
            }
        }
    }

    private fun normalize(value: AnswerValue): AnswerValue = when (value) {
        is AnswerValue.Score -> value
        is AnswerValue.Choice -> AnswerValue.Choice(value.optionIndexes.sorted())
        is AnswerValue.Text -> AnswerValue.Text(value.value.trim())
    }
}
