package ru.otklik.server.surveys.service

import org.slf4j.LoggerFactory
import ru.otklik.server.common.PeriodicJob
import ru.otklik.server.common.TransactionRunner
import java.time.Clock
import java.time.Duration

class SurveyLifecycleJob(
    private val tx: TransactionRunner,
    private val surveys: SurveyRepository,
    private val participation: ParticipationRepository,
    private val notifier: SurveyNotifier,
    private val clock: Clock,
) : PeriodicJob {
    private val log = LoggerFactory.getLogger(SurveyLifecycleJob::class.java)

    override val name = "survey-lifecycle"

    override fun run() {
        closeExpired()
        sendReminders()
    }

    fun closeExpired(): Int {
        val closed = tx.inTransaction {
            surveys.closeExpired(clock.instant())
                .mapNotNull { surveys.findById(it) }
                .onEach { notifier.closed(it) }
        }
        closed.forEach { log.info("Опрос id={} завершён по сроку", it.id) }
        return closed.size
    }

    fun sendReminders(): Int {
        val now = clock.instant()
        return tx.inTransaction {
            surveys.findActiveEndingBetween(now, now.plus(REMIND_BEFORE_END)).sumOf { survey ->
                val userIds = participation.claimReminders(survey.id, now)
                if (userIds.isNotEmpty()) {
                    notifier.reminded(survey, userIds)
                    log.info("Опрос id={}: отправлено напоминаний {}", survey.id, userIds.size)
                }
                userIds.size
            }
        }
    }

    private companion object {
        val REMIND_BEFORE_END: Duration = Duration.ofHours(24)
    }
}
