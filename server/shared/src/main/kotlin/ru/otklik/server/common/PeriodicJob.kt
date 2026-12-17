package ru.otklik.server.common

interface PeriodicJob {
    val name: String
    fun run()
}
