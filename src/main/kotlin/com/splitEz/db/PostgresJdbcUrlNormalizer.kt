package com.splitEz.db

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets.UTF_8

/**
 * - Neon often copies **`postgresql://...`** (libpq). JDBC needs **`jdbc:postgresql://...`** — we add the `jdbc:`
 *   prefix automatically when missing.
 * - pgjdbc sometimes mis-parses `user:password@host` in the authority; we rewrite to `?user=…&password=…`.
 */
internal object PostgresJdbcUrlNormalizer {

    fun normalize(jdbcUrl: String): String {
        val trimmed = jdbcUrl.trim()
        val jdbcForm =
            when {
                trimmed.startsWith("jdbc:postgresql://", ignoreCase = true) -> trimmed
                trimmed.startsWith("postgresql://", ignoreCase = true) -> "jdbc:$trimmed"
                else -> trimmed
            }

        val match =
            Regex("""^jdbc:postgresql://(.*)$""", RegexOption.IGNORE_CASE).find(jdbcForm)
                ?: return fixSslMode(jdbcForm)

        val afterScheme = match.groupValues[1]
        val lower = jdbcForm.lowercase()
        val qIdx = lower.indexOf('?')
        if (qIdx >= 0 && lower.substring(qIdx).contains("user=")) {
            return fixSslMode(jdbcForm)
        }

        val forUri = "postgresql://$afterScheme"
        return runCatching {
                val uri = URI(forUri)
                val userInfo = uri.userInfo
                if (userInfo.isNullOrBlank()) {
                    return fixSslMode(jdbcForm)
                }

                val colon = userInfo.indexOf(':')
                val user = if (colon >= 0) userInfo.substring(0, colon) else userInfo
                val pass = if (colon >= 0) userInfo.substring(colon + 1) else ""
                val host = uri.host ?: return fixSslMode(jdbcForm)
                val port = if (uri.port >= 0) uri.port else 5432
                val path = uri.path.ifBlank { "/" }
                val rawQuery = uri.query

                val userEnc = URLEncoder.encode(user, UTF_8)
                val passEnc = URLEncoder.encode(pass, UTF_8)
                val merged =
                    buildString {
                        append("user=").append(userEnc).append("&password=").append(passEnc)
                        if (!rawQuery.isNullOrBlank()) {
                            append('&').append(rawQuery)
                        }
                    }
                val query = fixSslModeInQuery(merged)
                "jdbc:postgresql://$host:$port$path?$query"
            }
            .getOrElse { fixSslMode(jdbcForm) }
    }

    private fun fixSslMode(url: String): String =
        url.replace(Regex("(?i)sslmode=req(?!uire)"), "sslmode=require")

    private fun fixSslModeInQuery(query: String): String =
        query.replace(Regex("(?i)sslmode=req(?!uire)"), "sslmode=require")
}
