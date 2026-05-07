package com.splitEz.auth

/** Resolved caller identity after authentication (see [AuthProvider]). */
data class AuthContext(
    val userId: String,
    val email: String,
)
