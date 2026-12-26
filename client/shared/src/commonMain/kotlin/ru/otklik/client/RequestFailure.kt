package ru.otklik.client

class RequestFailure(
    override val message: String,
    val fields: Map<String, String> = emptyMap(),
    val expired: Boolean = false,
    val uncertain: Boolean = false,
) : Exception(message)
