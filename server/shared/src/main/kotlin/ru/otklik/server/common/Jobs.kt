package ru.otklik.server.common

import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("ru.otklik.server.common.Jobs")

fun Application.worker(name: String, work: suspend CoroutineScope.() -> Unit) {
    val job = launch(Dispatchers.IO) {
        var backoff = 250L
        while (isActive) {
            try {
                work()
                backoff = 250
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.error("Сбой задачи {}, повтор через {} мс", name, backoff, e)
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(5000)
            }
        }
    }
    monitor.subscribe(ApplicationStopping) { runBlocking { job.cancelAndJoin() } }
}

fun Application.launchBackgroundJobs(settings: JobSettings, jobs: List<PeriodicJob>) {
    if (settings.enabled) {
        jobs.forEach { job ->
            worker(job.name) {
                job.run()
                delay(settings.interval.toMillis())
            }
        }
    }
}

interface PeriodicJob {
    val name: String
    fun run()
}
