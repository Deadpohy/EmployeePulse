package ru.otklik.server.surveys

import ru.otklik.server.surveys.service.ChoiceAnswer
import ru.otklik.server.surveys.service.ChoiceStats
import ru.otklik.server.surveys.service.EnpsStats
import ru.otklik.server.surveys.service.Question
import ru.otklik.server.surveys.service.QuestionType
import ru.otklik.server.surveys.service.ResponseRecord
import ru.otklik.server.surveys.service.ScaleStats
import ru.otklik.server.surveys.service.ScoreAnswer
import ru.otklik.server.surveys.service.SurveyResultsCalculator
import ru.otklik.server.surveys.service.TextAnswer
import ru.otklik.server.surveys.service.TextStats
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SurveyResultsCalculatorTest {
    private val scale = Question(1, 1, QuestionType.SCALE, "Нагрузка", required = true, options = emptyList())
    private val enps = Question(2, 2, QuestionType.ENPS, "Порекомендуете?", required = true, options = emptyList())
    private val choice =
        Question(3, 3, QuestionType.MULTIPLE_CHOICE, "Что улучшить", false, listOf("Офис", "Еда", "Процессы"))
    private val text = Question(4, 4, QuestionType.TEXT, "Комментарий", required = false, options = emptyList())
    private val questions = listOf(text, choice, enps, scale)

    private fun response(scaleValue: Int, enpsValue: Int, options: List<Int>? = null, comment: String? = null) =
        ResponseRecord(
            departmentId = 1,
            answers = buildMap {
                put(1L, ScoreAnswer(scaleValue))
                put(2L, ScoreAnswer(enpsValue))
                options?.let { put(3L, ChoiceAnswer(it)) }
                comment?.let { put(4L, TextAnswer(it)) }
            },
        )

    @Test
    fun `fewer than five responses hide all numbers`() {
        val results = SurveyResultsCalculator.calculate(questions, List(4) { response(5, 10) })
        assertTrue(results.suppressed)
        assertNull(results.responseCount)
        assertTrue(results.questions.all { it.suppressed && it.answeredCount == null })
    }

    @Test
    fun `scale average and distribution`() {
        val responses = listOf(5, 4, 4, 3, 5, 2).map { response(it, 10) }
        val results = SurveyResultsCalculator.calculate(questions, responses)
        val stats = results.questions.single { it.question.id == 1L }.stats as ScaleStats
        assertEquals(3.83, stats.average)
        assertEquals(listOf(0, 1, 1, 2, 2), stats.distribution.map { it.count })
        assertEquals(6, results.responseCount)
    }

    @Test
    fun `enps is share of promoters minus share of detractors`() {
        val responses = listOf(10, 9, 8, 7, 3, 10).map { response(4, it) }
        val stats = SurveyResultsCalculator.calculate(questions, responses)
            .questions.single { it.question.id == 2L }.stats as EnpsStats
        assertEquals(33, stats.score)
        assertEquals(Triple(3, 2, 1), Triple(stats.promoters, stats.passives, stats.detractors))
    }

    @Test
    fun `optional question with few answers is hidden even if survey has enough responses`() {
        val responses = List(4) { response(4, 9) } + List(2) { response(3, 8, comment = "Мало переговорок") }
        val results = SurveyResultsCalculator.calculate(questions, responses)
        assertTrue(results.questions.single { it.question.id == 4L }.suppressed)
        assertTrue(!results.questions.single { it.question.id == 1L }.suppressed)
    }

    @Test
    fun `choice percents are counted from those who answered and questions are ordered by position`() {
        val responses = List(5) { response(4, 9, options = listOf(0, 2)) } + response(4, 9, options = listOf(1))
        val results = SurveyResultsCalculator.calculate(questions, responses)
        assertEquals(listOf(1L, 2L, 3L, 4L), results.questions.map { it.question.id })
        val stats = results.questions.single { it.question.id == 3L }.stats as ChoiceStats
        assertEquals(listOf(5, 1, 5), stats.options.map { it.count })
        assertEquals(83.3, stats.options[0].percent)
    }

    @Test
    fun `text answers are sorted so order does not reveal authors`() {
        val comments = listOf("Я", "Б", "В", "А", "Г")
        val responses = comments.map { response(4, 9, comment = it) }
        val stats = SurveyResultsCalculator.calculate(questions, responses)
            .questions.single { it.question.id == 4L }.stats as TextStats
        assertEquals(listOf("А", "Б", "В", "Г", "Я"), stats.answers)
    }
}
