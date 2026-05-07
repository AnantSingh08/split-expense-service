package com.splitEz.auth

import com.splitEz.http.RequestCorrelation
import com.splitEz.http.RequestHeaders
import com.splitEz.service.UserLookupFailureException
import com.splitEz.service.UserLookupPort
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.BadRequestException
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.slf4j.LoggerFactory

/**
 * Resolves [AuthContext] from [RequestHeaders.USER_EMAIL] via [UserLookupPort].
 *
 * TODO: Replace email header with token-based auth
 * - Verify JWT / Firebase ID token
 * - Extract userId/email from token instead of user-service call
 * - Add [JwtAuthProvider] / [FirebaseAuthProvider] and wire in [com.splitEz.Application]
 */
class EmailHeaderAuthProvider(
    private val userLookup: UserLookupPort,
) : AuthProvider {

    override suspend fun resolve(call: ApplicationCall): AuthContext {
        val raw = call.request.headers[RequestHeaders.USER_EMAIL]
        val normalizedEmail = raw?.trim()?.lowercase() ?: ""
        if (normalizedEmail.isEmpty()) {
            throw BadRequestException("missing or invalid X-User-Email header")
        }

        val reqId = RequestCorrelation.id(call)

        getCached(normalizedEmail)?.let { userId ->
            log.info("[{}] User resolved (cached): {}", reqId, userId)
            return AuthContext(userId = userId.toString(), email = normalizedEmail)
        }

        val stripe = stripeFor(normalizedEmail)
        return stripe.withLock {
            getCached(normalizedEmail)?.let { userId ->
                log.info("[{}] User resolved (cached after lock): {}", reqId, userId)
                return@withLock AuthContext(userId = userId.toString(), email = normalizedEmail)
            }

            log.info("[{}] Resolving user for email: {}", reqId, normalizedEmail)

            val resolved: UUID? =
                try {
                    userLookup.findUserIdByEmail(normalizedEmail, reqId)
                } catch (e: UserLookupFailureException) {
                    log.error("[{}] User lookup failed for email={}: {}", reqId, normalizedEmail, e.message, e)
                    throw e
                }
            val userId = resolved ?: throw BadRequestException("no user registered for this email")

            putCached(normalizedEmail, userId)
            log.info("[{}] User resolved: {}", reqId, userId)
            AuthContext(userId = userId.toString(), email = normalizedEmail)
        }
    }

    private companion object {
        private const val MAX_CACHE_ENTRIES = 1000
        /** 64 stripes = balance between contention and memory (avoid 1 or 1000 without thought). */
        private const val STRIPE_COUNT = 64

        private val log = LoggerFactory.getLogger(EmailHeaderAuthProvider::class.java)
        private val cacheTtl: Duration = Duration.ofMinutes(3)
        private val cache = ConcurrentHashMap<String, CachedUser>()
        private val stripeMutexes = Array(STRIPE_COUNT) { Mutex() }

        private data class CachedUser(
            val userId: UUID,
            val expiresAt: Instant,
        )

        private fun stripeFor(email: String): Mutex {
            val h = email.hashCode()
            return stripeMutexes[(h and 0x7FFFFFFF) % STRIPE_COUNT]
        }

        private fun getCached(email: String): UUID? {
            val entry = cache[email] ?: return null
            if (Instant.now().isBefore(entry.expiresAt)) {
                return entry.userId
            }
            cache.remove(email, entry)
            return null
        }

        private fun putCached(email: String, userId: UUID) {
            evictExpiredAndTrimIfNeeded()
            cache[email] = CachedUser(userId = userId, expiresAt = Instant.now().plus(cacheTtl))
        }

        /** Drop expired rows first; if still over capacity, remove ~15% of remaining keys (no full clear). */
        private fun evictExpiredAndTrimIfNeeded() {
            val now = Instant.now()
            cache.filterValues { !it.expiresAt.isAfter(now) }.keys.toList().forEach { cache.remove(it) }

            if (cache.size <= MAX_CACHE_ENTRIES) return

            val targetSize = (MAX_CACHE_ENTRIES * 0.85).toInt().coerceIn(1, MAX_CACHE_ENTRIES)
            val excess = cache.size - targetSize
            if (excess <= 0) return
            cache.keys.take(excess).forEach { cache.remove(it) }
        }
    }
}
