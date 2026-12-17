package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class ValueCount(val value: Int, val count: Int)
