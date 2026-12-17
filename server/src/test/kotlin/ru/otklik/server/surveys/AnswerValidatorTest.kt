package ru.otklik.server.surveys

import ru.otklik.server.common.DomainException
import ru.otklik.server.surveys.service.AnswerValidator
import ru.otklik.server.surveys.service.AnswerValue
import ru.otklik.server.surveys.service.ChoiceAnswer
import ru.otklik.server.surveys.service.Question
import ru.otklik.server.surveys.service.QuestionType
import ru.otklik.server.surveys.service.ScoreAnswer
import ru.otklik.server.surveys.service.SubmittedAnswer
import ru.otklik.server.surveys.service.TextAnswer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AnswerValidatorTest {
    private val questions = listOf(
        Question(1, 1, QuestionType.SCALE, "Нагрузка", required = true, options = emptyList()),
        Question(2, 2, QuestionType.ENPS, "Порекомендуете?", required = true, options = emptyList()),
        Question(3, 3, QuestionType.SINGLE_CHOICE, "Формат", required = false, options = listOf("Офис", "Удалёнка")),
        Question(4, 4, QuestionType.MULTIPLE_CHOICE, "Что улучшить", required = false, options = listOf("A", "B", "C")),
        Question(5, 5, QuestionType.TEXT, "Комментарий", required = false, options = emptyList()),
    )

    private fun answer(questionId: Long, value: AnswerValue) = SubmittedAnswer(questionId, value)

    @Test
    fun `correct answers pass and are normalized`() {
        val result = AnswerValidator.validate(
            questions,
            listOf(
                answer(1, ScoreAnswer(5)),
                answer(2, ScoreAnswer(0)),
                answer(4, ChoiceAnswer(listOf(2, 0))),
                answer(5, TextAnswer("  Всё хорошо  ")),
            ),
        )
        assertEquals(ChoiceAnswer(listOf(0, 2)), result.single { it.questionId == 4L }.value)
        assertEquals(TextAnswer("Всё хорошо"), result.single { it.questionId == 5L }.value)
    }

    @Test
    fun `missing required answer is reported`() {
        val error = assertFailsWith<DomainException> {
            AnswerValidator.validate(questions, listOf(answer(1, ScoreAnswer(3))))
        }
        assertEquals(listOf("answers"), error.details.map { it.field })
    }

    @Test
    fun `values outside allowed ranges are rejected`() {
        val error = assertFailsWith<DomainException> {
            AnswerValidator.validate(
                questions,
                listOf(
                    answer(1, ScoreAnswer(0)),
                    answer(2, ScoreAnswer(11)),
                    answer(3, ChoiceAnswer(listOf(0, 1))),
                    answer(4, ChoiceAnswer(listOf(5))),
                    answer(5, TextAnswer("   ")),
                ),
            )
        }
        assertEquals((0..4).map { "answers[$it]" }, error.details.map { it.field })
    }

    @Test
    fun `wrong value kind unknown question and duplicates are rejected`() {
        val error = assertFailsWith<DomainException> {
            AnswerValidator.validate(
                questions,
                listOf(
                    answer(1, TextAnswer("пять")),
                    answer(2, ScoreAnswer(9)),
                    answer(2, ScoreAnswer(10)),
                    answer(99, ScoreAnswer(1)),
                ),
            )
        }
        assertEquals(listOf("answers[0]", "answers[2]", "answers[3]"), error.details.map { it.field })
    }
}
