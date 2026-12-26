package ru.otklik.server.surveys.service

data class ResponseRecord(val departmentId: Long?, val answers: Map<Long, AnswerValue>)
