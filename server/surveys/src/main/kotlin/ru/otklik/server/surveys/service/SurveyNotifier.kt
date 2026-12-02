package ru.otklik.server.surveys.service

import ru.otklik.server.common.NotificationSink
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

class SurveyNotifier(private val mailer: NotificationSink) {
    fun invited(survey: Survey, participantIds: Collection<Long>) {
        val privacy = if (survey.isAnonymous) {
            "Опрос анонимный: ответы сохраняются без имени, а результаты показываются только по группам " +
                "от ${SurveyResultsCalculator.MIN_GROUP_SIZE} человек."
        } else {
            "Опрос именной: автор увидит, кто как ответил."
        }
        val body = listOf(
            survey.description.ifBlank { "Нам важно ваше мнение." },
            privacy,
            "Ответить можно до ${format(survey.endsAt)}.",
        ).joinToString("\n\n")
        mailer.send(participantIds, "Опрос: ${survey.title}", body, actionLink(survey))
    }

    fun reminded(survey: Survey, participantIds: Collection<Long>) {
        mailer.send(
            participantIds,
            "Напоминание: опрос «${survey.title}»",
            "Опрос закончится ${format(survey.endsAt)}. Вы ещё не ответили, а это займёт всего пару минут.",
            actionLink(survey),
        )
    }

    fun closed(survey: Survey) {
        mailer.send(
            listOf(survey.authorId),
            "Опрос «${survey.title}» завершён",
            "Опрос завершился по сроку, результаты уже доступны. Не забудьте опубликовать итоги для участников.",
            actionLink(survey),
        )
    }

    fun reportPublished(survey: Survey, participantIds: Collection<Long>, report: SurveyReport) {
        mailer.send(participantIds, "Итоги опроса «${survey.title}»", report.body, actionLink(survey))
    }

    private fun actionLink(survey: Survey) = "otklik://surveys/${survey.id}"

    private fun format(instant: Instant?): String = DATE_FORMAT.format(requireNotNull(instant))

    private companion object {
        val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter
            .ofPattern("d MMMM yyyy, HH:mm 'UTC'", Locale.forLanguageTag("ru"))
            .withZone(ZoneOffset.UTC)
    }
}
