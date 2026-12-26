package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class Enps(val score: Int, val promoters: Int, val passives: Int, val detractors: Int)
