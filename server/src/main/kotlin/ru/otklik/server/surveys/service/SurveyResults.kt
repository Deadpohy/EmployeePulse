package ru.otklik.server.surveys.service

import kotlin.math.roundToInt

data class ResponseRecord(
    val departmentId: Long?,
    val answers: Map<Long, AnswerValue>,
)

data class ValueCount(val value: Int, val count: Int)

data class OptionCount(val option: String, val count: Int, val percent: Double)

sealed interface QuestionStats {
    data class Scale(val average: Double, val distribution: List<ValueCount>) : QuestionStats

    data class Enps(
        val score: Int,
        val promoters: Int,
        val passives: Int,
        val detractors: Int,
        val distribution: List<ValueCount>,
    ) : QuestionStats

    data class Choice(val options: List<OptionCount>) : QuestionStats

    data class Text(val answers: List<String>) : QuestionStats
}

data class QuestionResult(
    val question: Question,
    val answeredCount: Int?,
    val stats: QuestionStats?,
) {
    val suppressed: Boolean get() = stats == null
}

data class SurveyResults(
    val responseCount: Int?,
    val questions: List<QuestionResult>,
) {
    val suppressed: Boolean get() = responseCount == null
}

object SurveyResultsCalculator {
    const val MIN_GROUP_SIZE = 5

    fun calculate(questions: List<Question>, responses: List<ResponseRecord>): SurveyResults {
        val ordered = questions.sortedBy { it.position }
        if (responses.size < MIN_GROUP_SIZE) {
            return SurveyResults(responseCount = null, questions = ordered.map { QuestionResult(it, null, null) })
        }
        val results = ordered.map { question ->
            val values = responses.mapNotNull { it.answers[question.id] }
            if (values.size < MIN_GROUP_SIZE) {
                QuestionResult(question, answeredCount = null, stats = null)
            } else {
                QuestionResult(question, values.size, statsFor(question, values))
            }
        }
        return SurveyResults(responses.size, results)
    }

    private fun statsFor(question: Question, values: List<AnswerValue>): QuestionStats = when (question.type) {
        QuestionType.SCALE -> {
            val scores = values.filterIsInstance<AnswerValue.Score>().map { it.value }
            QuestionStats.Scale(
                average = round(scores.average(), digits = 2),
                distribution = distribution(scores, 1..5),
            )
        }

        QuestionType.ENPS -> {
            val scores = values.filterIsInstance<AnswerValue.Score>().map { it.value }
            val promoters = scores.count { it >= 9 }
            val detractors = scores.count { it <= 6 }
            val passives = scores.size - promoters - detractors
            QuestionStats.Enps(
                score = ((promoters - detractors) * 100.0 / scores.size).roundToInt(),
                promoters = promoters,
                passives = passives,
                detractors = detractors,
                distribution = distribution(scores, 0..10),
            )
        }

        QuestionType.SINGLE_CHOICE, QuestionType.MULTIPLE_CHOICE -> {
            val chosen = values.filterIsInstance<AnswerValue.Choice>()
            QuestionStats.Choice(
                question.options.mapIndexed { index, option ->
                    val count = chosen.count { index in it.optionIndexes }
                    OptionCount(option, count, round(count * 100.0 / chosen.size, digits = 1))
                },
            )
        }

        QuestionType.TEXT -> QuestionStats.Text(values.filterIsInstance<AnswerValue.Text>().map { it.value }.sorted())
    }

    private fun distribution(scores: List<Int>, range: IntRange): List<ValueCount> =
        range.map { value -> ValueCount(value, scores.count { it == value }) }

    private fun round(value: Double, digits: Int): Double {
        var factor = 1.0
        repeat(digits) { factor *= 10 }
        return (value * factor).roundToInt() / factor
    }
}
