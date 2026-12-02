plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.protobuf) apply false
    alias(libs.plugins.ktlint)
}

allprojects {
    group = "ru.otklik"
    version = "0.3.0"
}

kotlin { jvmToolchain(21) }

dependencies {
    testImplementation(project(":shared"))
    testImplementation(project(":identity"))
    testImplementation(project(":mail"))
    testImplementation(project(":surveys"))
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.kotlin.test.junit5)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.testcontainers.kafka)
}

tasks.test {
    useJUnitPlatform()
    testLogging { events("skipped", "failed") }
}
