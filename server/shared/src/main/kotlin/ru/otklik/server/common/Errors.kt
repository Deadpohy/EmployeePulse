package ru.otklik.server.common

fun notFound(code: String, message: String) = DomainException(ErrorKind.NOT_FOUND, code, message)

fun forbidden(code: String, message: String) = DomainException(ErrorKind.FORBIDDEN, code, message)

fun conflict(code: String, message: String) = DomainException(ErrorKind.CONFLICT, code, message)

fun unauthorized(code: String, message: String) = DomainException(ErrorKind.UNAUTHORIZED, code, message)

fun invalidField(field: String, message: String) = validationFailed(listOf(FieldError(field, message)))

fun validationFailed(details: List<FieldError>) =
    DomainException(ErrorKind.VALIDATION, "VALIDATION_FAILED", "Данные запроса не прошли проверку", details)
