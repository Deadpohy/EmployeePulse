package ru.otklik.server.surveys.service

data class EnpsStats(
    val score: Int,
    val promoters: Int,
    val passives: Int,
    val detractors: Int,
    val distribution: List<ValueCount>,
) : QuestionStats
