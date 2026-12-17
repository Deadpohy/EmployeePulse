package ru.otklik.client

enum class QuestionType(val label: String) {
    SCALE("Оценка 1–5"),
    ENPS("eNPS 0–10"),
    SINGLE_CHOICE("Один вариант"),
    MULTIPLE_CHOICE("Несколько вариантов"),
    TEXT("Текст"),
    ;

    val choice get() = this == SINGLE_CHOICE || this == MULTIPLE_CHOICE
}
