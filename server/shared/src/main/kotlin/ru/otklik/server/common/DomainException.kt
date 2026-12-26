package ru.otklik.server.common

open class DomainException(
    val kind: ErrorKind,
    val code: String,
    override val message: String,
    val details: List<FieldError> = emptyList(),
) : RuntimeException(message)
