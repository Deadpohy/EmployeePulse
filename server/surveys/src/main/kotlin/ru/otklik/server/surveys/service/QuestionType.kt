package ru.otklik.server.surveys.service

enum class QuestionType {
    SCALE,

    ENPS,
    SINGLE_CHOICE,
    MULTIPLE_CHOICE,
    TEXT,
    ;

    val isChoice: Boolean get() = this == SINGLE_CHOICE || this == MULTIPLE_CHOICE

    val scoreRange: IntRange? get() = when (this) {
        SCALE -> 1..5
        ENPS -> 0..10
        else -> null
    }
}
