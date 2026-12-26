plugins {
    application
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktlint)
}

kotlin { jvmToolchain(21) }

application { mainClass.set("io.ktor.server.netty.EngineMain") }

dependencies {
    implementation(project(":shared"))
    implementation(libs.kafka.clients)
}
