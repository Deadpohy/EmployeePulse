package ru.otklik.server.surveys.service

data class ParticipationStats(val invited: Long, val responded: Long) {
    val rate: Double get() = if (invited == 0L) 0.0 else responded.toDouble() / invited
}
