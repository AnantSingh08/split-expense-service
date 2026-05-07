package com.splitEz.service

/** Thrown when the outbound user service is unavailable or returns an unusable response (maps to HTTP 502). */
class UserLookupFailureException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
