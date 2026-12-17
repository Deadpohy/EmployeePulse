package ru.otklik.client

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FormsTest {
    @Test
    fun loginChecksAddressAndCredentialsSeparately() {
        val invalid = loginProblems("http://user:pass@company.test", "ivan", "")
        assertEquals(setOf("server", "email", "password"), invalid.keys)
        assertTrue(loginProblems("http://10.0.2.2:8080/api/v1/", "dev1@otklik.local", "password").isEmpty())
    }

    @Test
    fun mailKeepsCopiesSeparateAndValidatesEachAddress() {
        val form = MailForm(to = "a@b.ru, c@d.ru", cc = "bad", bcc = "e@f.ru", body = "Привет")
        assertEquals(setOf("cc"), form.problems().keys)
        val message = form.copy(cc = "g@h.ru").outgoing()
        assertEquals(listOf("a@b.ru", "c@d.ru"), message.to)
        assertEquals(listOf("g@h.ru"), message.cc)
        assertEquals(listOf("e@f.ru"), message.bcc)
        assertEquals(setOf("to", "body"), MailForm().problems().keys)
    }

    @Test
    fun draftChecksOptionsAndManagerScope() {
        val choice = Question(QuestionType.SINGLE_CHOICE, "Формат", options = listOf("Онлайн", " Онлайн "))
        val form = Editor(title = "Опрос", days = "31", questions = listOf(choice))
        assertEquals(setOf("durationDays", "audienceDepartmentIds", "questions[0].options"), form.problems(false).keys)
        val fixed = form.copy(days = "1", questions = listOf(choice.copy(options = listOf("Онлайн", "Очно"))))
        assertTrue(fixed.problems(true).isEmpty())
        assertTrue(fixed.copy(audience = listOf(1L)).problems(false).isEmpty())
    }

    @Test
    fun questionsAllowZeroForEnpsAndSkipOptionalText() {
        val questions = listOf(
            Question(QuestionType.ENPS, id = 1),
            Question(QuestionType.TEXT, required = false, id = 2),
        )
        assertEquals(setOf("1"), answerProblems(questions, emptyMap()).keys)
        val valid = mapOf(1L to Answer(1, score = 0))
        assertTrue(answerProblems(questions, valid).isEmpty())
        val longText = Answer(2, text = "a".repeat(2001))
        assertEquals(setOf("2"), answerProblems(questions, valid + (2L to longText)).keys)
    }

    @Test
    fun onlyNamedResponsesRemainEditableUntilClosing() {
        val survey = Survey(1, "Опрос", "ACTIVE", isAnonymous = true, hasResponded = true)
        assertFalse(survey.editable)
        assertTrue(survey.copy(isAnonymous = false).editable)
        assertFalse(survey.copy(isAnonymous = false, status = "CLOSED").editable)
    }
}
