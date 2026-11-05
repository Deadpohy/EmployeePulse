package ru.otklik.server.common

import io.ktor.server.application.Application
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("ru.otklik.server.common.Jobs")

fun Application.launchBackgroundJobs(settings: JobSettings, jobs: List<PeriodicJob>) {
    if (!settings.enabled) {
        log.info("Фоновые задачи отключены (JOBS_ENABLED=false)")
        return
    }
    jobs.forEach { job ->
        launch(Dispatchers.IO) {
            log.info("Фоновая задача {} запущена, интервал {}", job.name, settings.interval)
            while (isActive) {
                try {
                    job.run()
                } catch (e: Exception) {
                    log.error("Фоновая задача ${job.name} завершилась с ошибкой", e)
                }
                delay(settings.interval.toMillis())
            }
        }
    }
}

interface PeriodicJob {
    val name: String

    fun run()
}
