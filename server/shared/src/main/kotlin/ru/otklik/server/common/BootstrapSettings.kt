package ru.otklik.server.common

data class BootstrapSettings(
    val adminEmail: String?,
    val adminPassword: String?,
    val seedDemoData: Boolean,
    val demoPassword: String?,
) {
    override fun toString() =
        "BootstrapSettings(adminEmail=$adminEmail, adminPassword=***, seedDemoData=$seedDemoData, demoPassword=***)"
}
