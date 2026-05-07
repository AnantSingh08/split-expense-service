package com.splitEz.db

import java.io.File
import java.util.Properties

/**
 * JDBC settings for the app process.
 *
 * **JDBC URL** is resolved in order (first non-blank wins):
 * 1. OS environment: `DATABASE_JDBC_URL`, `DATABASE_URL`, `NEON_DATABASE_URL`
 * 2. JVM system property: `database.jdbc.url` (e.g. IDE VM options, or `-P` via Gradle `run` → `jvmArgs`)
 * 3. Project files (**files do not override OS env**):
 *    - Directory: JVM property **`com.devAnant.projectDir`** if set (Gradle `run` sets this to the repo root),
 *      otherwise **`user.dir`**.
 *    - **`.env`** in that directory (`KEY=value` lines)
 *    - `local.properties` key `database.jdbc.url`
 *
 * Files are read **inside the running Ktor JVM** so `./gradlew run` finds **`.env`** next to `build.gradle.kts`
 * even when `user.dir` is not the project root.
 *
 * Use a **single connection string** (for example [Neon](https://neon.tech)): user, password, host, database,
 * and options such as `sslmode=require`. You may paste Neon’s **`postgresql://...`** string as-is; the **`jdbc:`**
 * prefix is added automatically. Example:
 * `postgresql://USER:PASSWORD@ep-xxx.region.aws.neon.tech/neondb?sslmode=require`
 *
 * Optional driver: `DATABASE_DRIVER` / `database.driver`, or `DATABASE_DRIVER` in `.env`.
 */
data class DatabaseConfig(
    val jdbcUrl: String,
    val driverClassName: String = DEFAULT_DRIVER,
) {
    companion object {
        const val DEFAULT_DRIVER: String = "org.postgresql.Driver"

        private val jdbcUrlEnvNames =
            listOf("DATABASE_JDBC_URL", "DATABASE_URL", "NEON_DATABASE_URL")

        fun fromEnvironment(): DatabaseConfig {
            val jdbcUrl = resolveJdbcUrl()
            val driver = resolveDriver()

            val missing =
                buildList {
                    if (jdbcUrl == null) {
                        add(
                            "DATABASE_JDBC_URL or DATABASE_URL or NEON_DATABASE_URL " +
                                "(e.g. jdbc:postgresql://user:pass@host/db?sslmode=require), " +
                                "or JVM -Ddatabase.jdbc.url=..., or project .env / local.properties " +
                                "(see README.md).",
                        )
                    }
                }
            require(missing.isEmpty()) {
                "Missing database configuration: ${missing.joinToString("; ")} " +
                    "(checked env, -Ddatabase.jdbc.url, and files under ${projectRoot().absolutePath})"
            }

            return DatabaseConfig(
                jdbcUrl = PostgresJdbcUrlNormalizer.normalize(jdbcUrl!!),
                driverClassName = driver,
            )
        }

        private const val PROJECT_DIR_PROPERTY: String = "com.devAnant.projectDir"

        private fun projectRoot(): File {
            System.getProperty(PROJECT_DIR_PROPERTY)?.trim()?.takeIf { it.isNotEmpty() }?.let { path ->
                val dir = File(path)
                if (dir.isDirectory) return dir
            }
            return File(System.getProperty("user.dir", "."))
        }

        private fun parseDotEnvFile(file: File): Map<String, String> {
            if (!file.exists() || !file.isFile) return emptyMap()
            val out = linkedMapOf<String, String>()
            val text = file.readText().removePrefix("\uFEFF")
            text.lineSequence().forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEach
                val eq = line.indexOf('=')
                if (eq <= 0) return@forEach
                val key = line.substring(0, eq).trim()
                var value = line.substring(eq + 1).trim()
                if (value.length >= 2) {
                    val q = value.first()
                    if ((q == '"' || q == '\'') && value.last() == q) {
                        value = value.substring(1, value.length - 1)
                    }
                }
                out[key] = value
            }
            return out
        }

        /** Key/value pairs from project root `.env` only (gitignored; see `.env.example` in the repo). */
        fun dotEnvFromProjectRoot(): Map<String, String> =
            parseDotEnvFile(File(projectRoot(), ".env"))

        private fun jdbcUrlFromLocalProperties(): String? {
            val f = File(projectRoot(), "local.properties")
            if (!f.exists() || !f.isFile) return null
            return runCatching {
                    Properties().apply { f.inputStream().use { load(it) } }
                        .getProperty("database.jdbc.url")
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                }
                .getOrNull()
        }

        private fun resolveJdbcUrl(): String? {
            for (name in jdbcUrlEnvNames) {
                System.getenv(name)?.takeIf { it.isNotBlank() }?.let { return it }
            }
            System.getProperty("database.jdbc.url")?.takeIf { it.isNotBlank() }?.let { return it }
            val fromFiles = dotEnvFromProjectRoot()
            for (name in jdbcUrlEnvNames) {
                fromFiles[name]?.takeIf { it.isNotBlank() }?.let { return it }
            }
            return jdbcUrlFromLocalProperties()
        }

        private fun resolveDriver(): String {
            System.getenv("DATABASE_DRIVER")?.takeIf { it.isNotBlank() }?.let { return it }
            System.getProperty("database.driver")?.takeIf { it.isNotBlank() }?.let { return it }
            dotEnvFromProjectRoot()["DATABASE_DRIVER"]?.takeIf { it.isNotBlank() }?.let { return it }
            return DEFAULT_DRIVER
        }
    }
}
