import com.google.protobuf.gradle.id

plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.protobuf)
    alias(libs.plugins.ktlint)
}

kotlin { jvmToolchain(21) }

dependencies {
    api(libs.bundles.ktor.server)
    api(libs.bundles.exposed)
    api(libs.bundles.database)
    api(libs.logback.classic)
    api(libs.grpc.stub)
    api(libs.grpc.protobuf)
    api(libs.protobuf.java)
    runtimeOnly(libs.grpc.netty)
}

protobuf {
    protoc { artifact = "com.google.protobuf:protoc:${libs.versions.protobuf.get()}" }
    plugins {
        id("grpc") { artifact = "io.grpc:protoc-gen-grpc-java:${libs.versions.grpc.get()}" }
    }
    generateProtoTasks {
        all().configureEach { plugins { id("grpc") { option("@generated=omit") } } }
    }
}
