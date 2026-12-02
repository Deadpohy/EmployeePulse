package ru.otklik.server.surveys

import ru.otklik.server.common.DomainException
import ru.otklik.server.surveys.service.QuestionDraft
import ru.otklik.server.surveys.service.QuestionType
import ru.otklik.server.surveys.service.SurveyDraft
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SurveyDraftTest {
    private val valid = SurveyDraft(
        title = "  Нагрузка в октябре  ",
        description = "",
        isAnonymous = true,
        durationDays = 7,
        audienceDepartmentIds = emptySet(),
        questions = listOf(
            QuestionDraft(QuestionType.SCALE, "Как нагрузка?", required = true, options = emptyList()),
            QuestionDraft(
                QuestionType.SINGLE_CHOICE,
                "Нужны дежурства?",
                required = false,
                options = listOf(" Да ", "Нет"),
            ),
        ),
    )

    @Test
    fun `valid draft is normalized`() {
        val result = valid.validated()
        assertEquals("Нагрузка в октябре", result.title)
        assertEquals(listOf("Да", "Нет"), result.questions[1].options)
    }

    @Test
    fun `all violations are reported at once`() {
        val draft = valid.copy(
            title = " ",
            durationDays = 31,
            questions = listOf(
                QuestionDraft(QuestionType.SINGLE_CHOICE, "Один вариант", required = true, options = listOf("Да")),
                QuestionDraft(QuestionType.TEXT, "", required = true, options = listOf("лишнее")),
            ),
        )
        val error = assertFailsWith<DomainException> { draft.validated() }
        val fields = error.details.map { it.field }.toSet()
        assertEquals(
            setOf("title", "durationDays", "questions[0].options", "questions[1].text", "questions[1].options"),
            fields,
        )
    }

    @Test
    fun `survey without questions is rejected`() {
        val error = assertFailsWith<DomainException> { valid.copy(questions = emptyList()).validated() }
        assertTrue(error.details.any { it.field == "questions" })
    }

    @Test
    fun `duplicate options are rejected`() {
        val draft = valid.copy(
            questions = listOf(
                QuestionDraft(QuestionType.MULTIPLE_CHOICE, "Что улучшить?", true, listOf("Офис", "офис ", "Офис")),
            ),
        )
        val error = assertFailsWith<DomainException> { draft.validated() }
        assertEquals("questions[0].options", error.details.single().field)
    }
}
