package com.splitEz.auth

import io.ktor.server.application.ApplicationCall

/** Resolves [AuthContext] from the incoming request. Replaceable (email header today, JWT/Firebase later). */
fun interface AuthProvider {
    suspend fun resolve(call: ApplicationCall): AuthContext
}
