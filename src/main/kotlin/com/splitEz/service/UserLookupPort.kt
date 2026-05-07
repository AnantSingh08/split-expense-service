package com.splitEz.service

import java.util.UUID

/**
 * Outbound call to the user service to resolve an email to a user id.
 *
 * @return the user id when `GET {base}/users/email/{email}` returns 200 with a valid id
 * @return null when the user is not found (e.g. HTTP 404)
 * @throws UserLookupFailureException on transport errors, non-404 error responses, or invalid success payloads
 * @param requestId optional correlation id (e.g. [com.splitEz.http.RequestCorrelation]); forwarded as `X-Request-Id` to the user service when set
 */
interface UserLookupPort {
    suspend fun findUserIdByEmail(email: String, requestId: String? = null): UUID?
}
