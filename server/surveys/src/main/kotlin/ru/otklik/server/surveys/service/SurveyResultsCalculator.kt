package ru.otklik.server.surveys.service

import kotlin.math.roundToInt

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
            val scores = values.filterIsInstance<ScoreAnswer>().map { it.value }
            ScaleStats(
                average = round(scores.average(), digits = 2),
                distribution = distribution(scores, 1..5),
            )
        }

        QuestionType.ENPS -> {
            val scores = values.filterIsInstance<ScoreAnswer>().map { it.value }
            val promoters = scores.count { it >= 9 }
            val detractors = scores.count { it <= 6 }
            val passives = scores.size - promoters - detractors
            EnpsStats(
                score = ((promoters - detractors) * 100.0 / scores.size).roundToInt(),
                promoters = promoters,
                passives = passives,
                detractors = detractors,
                distribution = distribution(scores, 0..10),
            )
        }

        QuestionType.SINGLE_CHOICE, QuestionType.MULTIPLE_CHOICE -> {
            val chosen = values.filterIsInstance<ChoiceAnswer>()
            ChoiceStats(
                question.options.mapIndexed { index, option ->
                    val count = chosen.count { index in it.optionIndexes }
                    OptionCount(option, count, round(count * 100.0 / chosen.size, digits = 1))
                },
            )
        }

        QuestionType.TEXT -> TextStats(values.filterIsInstance<TextAnswer>().map { it.value }.sorted())
    }

    private fun distribution(scores: List<Int>, range: IntRange): List<ValueCount> =
        range.map { value -> ValueCount(value, scores.count { it == value }) }

    private fun round(value: Double, digits: Int): Double {
        var factor = 1.0
        repeat(digits) { factor *= 10 }
        return (value * factor).roundToInt() / factor
    }
}
