package ru.otklik.server.surveys.service

data class ScaleStats(val average: Double, val distribution: List<ValueCount>) : QuestionStats
