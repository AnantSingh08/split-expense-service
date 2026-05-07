package com.splitEz.integration

import com.splitEz.http.RequestHeaders
import com.splitEz.service.UserLookupFailureException
import com.splitEz.service.UserLookupPort
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.appendPathSegments
import io.ktor.http.takeFrom
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import java.io.IOException
import java.util.UUID
import org.slf4j.LoggerFactory

class UserLookupHttpClient(
    private val httpClient: HttpClient,
    private val baseUrl: String,
) : UserLookupPort {

    @Serializable
    private data class UserIdResponse(val userId: String? = null, val id: String? = null)

    override suspend fun findUserIdByEmail(email: String, requestId: String?): UUID? {
        if (requestId.isNullOrBlank()) {
            log.info("Calling user service for email: {}", email)
        } else {
            log.info("[{}] Calling user service for email: {}", requestId, email)
        }
        val response =
            try {
                httpClient.get {
                    url {
                        takeFrom(baseUrl.trimEnd('/'))
                        appendPathSegments(listOf("users", "email", email))
                    }
                    requestId?.trim()?.takeIf { it.isNotEmpty() }?.let { rid ->
                        headers.append(RequestHeaders.REQUEST_ID, rid)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpRequestTimeoutException) {
                log.error("User service request failed: {}", e.message, e)
                throw UserLookupFailureException("User service unavailable", e)
            } catch (e: IOException) {
                log.error("User service request failed: {}", e.message, e)
                throw UserLookupFailureException("User service unavailable", e)
            } catch (e: Exception) {
                log.error("User service request failed: {}", e.message, e)
                throw UserLookupFailureException("User service unavailable", e)
            }

        return when (response.status) {
            HttpStatusCode.OK -> parseUserId(response, email)
            HttpStatusCode.NotFound -> null
            else -> {
                val detail =
                    runCatching { response.bodyAsText() }.getOrElse { it.message ?: "(no body)" }
                log.error(
                    "User service returned {} for email={}: {}",
                    response.status,
                    email,
                    detail,
                )
                throw UserLookupFailureException(
                    "User service returned ${response.status} for email=$email: $detail",
                )
            }
        }
    }

    private suspend fun parseUserId(response: HttpResponse, email: String): UUID {
        val body =
            try {
                response.body<UserIdResponse>()
            } catch (e: SerializationException) {
                log.error("User service response could not be parsed: {}", e.message, e)
                throw UserLookupFailureException("User service returned invalid JSON for email=$email", e)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                log.error("User service response could not be read: {}", e.message, e)
                throw UserLookupFailureException("User service response could not be read for email=$email", e)
            }
        val raw =
            body.userId?.takeIf { it.isNotBlank() } ?: body.id?.takeIf { it.isNotBlank() }
                ?: run {
                    log.error("User service returned 200 but no user id for email={}", email)
                    throw UserLookupFailureException("User service returned 200 but no user id for email=$email")
                }
        return try {
            UUID.fromString(raw)
        } catch (e: IllegalArgumentException) {
            log.error("User service returned invalid user id for email={}: {}", email, e.message, e)
            throw UserLookupFailureException("User service returned invalid user id for email=$email", e)
        }
    }

    private companion object {
        private val log = LoggerFactory.getLogger(UserLookupHttpClient::class.java)
    }
}
