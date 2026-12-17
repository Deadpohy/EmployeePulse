package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
internal data class Session(val accessToken: String)
