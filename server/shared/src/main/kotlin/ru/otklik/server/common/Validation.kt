package ru.otklik.server.common

class Validation {
    private val errors = mutableListOf<FieldError>()

    fun rule(condition: Boolean, field: String, message: String) {
        if (!condition) errors += FieldError(field, message)
    }

    fun error(field: String, message: String) {
        errors += FieldError(field, message)
    }

    fun text(value: String?, field: String, max: Int, required: Boolean = true) {
        when {
            value.isNullOrBlank() -> if (required) errors += FieldError(field, "Обязательное поле")
            value.length > max -> errors += FieldError(field, "Не длиннее $max символов")
        }
    }

    fun errors(): List<FieldError> = errors.toList()
}

fun validate(block: Validation.() -> Unit) {
    val errors = Validation().apply(block).errors()
    if (errors.isNotEmpty()) throw validationFailed(errors)
}
