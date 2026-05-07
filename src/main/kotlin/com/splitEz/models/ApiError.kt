package com.splitEz.models

import kotlinx.serialization.Serializable

/** Stable machine-readable codes for clients; omit from JSON when null. */
object ApiErrorCode {
    const val USER_SERVICE_UNAVAILABLE = "USER_SERVICE_UNAVAILABLE"
}

@Serializable
data class ApiError(
    val message: String,
    val code: String? = null,
)
