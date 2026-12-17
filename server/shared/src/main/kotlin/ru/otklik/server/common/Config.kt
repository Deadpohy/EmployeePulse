package ru.otklik.server.common

import io.ktor.server.config.ApplicationConfig
import java.time.Duration

fun ApplicationConfig.databaseSettings() = DatabaseSettings(
    property("database.url").getString(),
    property("database.user").getString(),
    property("database.password").getString(),
    property("database.maxPoolSize").getString().toInt(),
)

fun ApplicationConfig.jobSettings() = JobSettings(
    property("jobs.enabled").getString().toBooleanStrict(),
    Duration.ofSeconds(property("jobs.intervalSeconds").getString().toLong()).also { require(it > Duration.ZERO) },
)
