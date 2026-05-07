package com.splitEz.http

/** Lowercase custom request header names (HTTP treats header names as case-insensitive). */
object RequestHeaders {
    const val USER_EMAIL = "x-user-email"
    /** Optional client-supplied id for log correlation across services. */
    const val REQUEST_ID = "x-request-id"
}
