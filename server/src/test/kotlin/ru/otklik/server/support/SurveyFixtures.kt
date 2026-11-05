package ru.otklik.server.support

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

fun surveyBody(
    title: String,
    anonymous: Boolean,
    audience: List<Long>,
    durationDays: Int = 7,
    version: Long? = null,
): JsonObject = buildJsonObject {
    put("title", title)
    put("description", "Короткий опрос о работе команды")
    put("isAnonymous", anonymous)
    put("durationDays", durationDays)
    putJsonArray("audienceDepartmentIds") { audience.forEach { add(it) } }
    putJsonArray("questions") {
        addJsonObject {
            put("type", "SCALE")
            put("text", "Оцените нагрузку")
        }
        addJsonObject {
            put("type", "ENPS")
            put("text", "Порекомендуете ли вы компанию друзьям?")
        }
        addJsonObject {
            put("type", "MULTIPLE_CHOICE")
            put("text", "Что улучшить?")
            put("required", false)
            putJsonArray("options") {
                add("Процессы")
                add("Офис")
                add("Обучение")
            }
        }
        addJsonObject {
            put("type", "TEXT")
            put("text", "Комментарий")
            put("required", false)
        }
    }
    if (version != null) put("version", version)
}

fun answersBody(
    questionIds: List<Long>,
    scale: Int,
    enps: Int,
    options: List<Int>? = null,
    comment: String? = null,
): JsonObject = buildJsonObject {
    putJsonArray("answers") {
        addJsonObject {
            put("questionId", questionIds[0])
            put("score", scale)
        }
        addJsonObject {
            put("questionId", questionIds[1])
            put("score", enps)
        }
        if (options != null) {
            addJsonObject {
                put("questionId", questionIds[2])
                putJsonArray("selectedOptions") { options.forEach { add(it) } }
            }
        }
        if (comment != null) {
            addJsonObject {
                put("questionId", questionIds[3])
                put("text", comment)
            }
        }
    }
}
