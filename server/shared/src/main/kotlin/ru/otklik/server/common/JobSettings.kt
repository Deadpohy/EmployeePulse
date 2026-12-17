package ru.otklik.server.common

import java.time.Duration

data class JobSettings(val enabled: Boolean, val interval: Duration)
