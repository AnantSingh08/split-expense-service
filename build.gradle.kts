import org.gradle.api.tasks.JavaExec

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ktor)
    alias(libs.plugins.kotlin.serialization)
}

group = "com.devAnant"
version = "1.0.0-SNAPSHOT"

application {
    mainClass = "io.ktor.server.netty.EngineMain"
}

ktor {
    development = true
}

kotlin {
    jvmToolchain(21)
}

tasks.named<JavaExec>("run") {
    // Gradle’s app JVM does not always use the repo root as user.dir — point config file lookup at this project.
    systemProperty(
        "com.devAnant.projectDir",
        layout.projectDirectory.asFile.canonicalPath,
    )
    (project.findProperty("database.jdbc.url") as String?)?.trim()?.takeIf { it.isNotEmpty() }?.let { url ->
        systemProperty("database.jdbc.url", url)
    }
}

dependencies {
    implementation(ktorLibs.serialization.kotlinx.json)
    implementation(ktorLibs.client.core)
    implementation(ktorLibs.client.cio)
    implementation(ktorLibs.client.contentNegotiation)
    implementation(ktorLibs.client.serialization)
    implementation(ktorLibs.server.config.yaml)
    implementation(ktorLibs.server.contentNegotiation)
    implementation(ktorLibs.server.core)
    implementation(ktorLibs.server.cors)
    implementation(ktorLibs.server.netty)
    implementation(ktorLibs.server.statusPages)
    implementation(libs.logback.classic)

    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.javatime)
    implementation(libs.postgresql)

    implementation(kotlin("reflect"))

    testImplementation(kotlin("test"))
    testImplementation(ktorLibs.server.testHost)
}
