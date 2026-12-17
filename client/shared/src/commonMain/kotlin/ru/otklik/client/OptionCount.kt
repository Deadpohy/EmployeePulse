package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class OptionCount(val option: String, val count: Int, val percent: Double)
