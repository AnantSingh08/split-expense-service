package com.splitEz.http

import io.ktor.server.application.ApplicationCall
import io.ktor.util.AttributeKey
import java.util.UUID

/**
 * Stable id for the lifetime of this [ApplicationCall]: prefers [RequestHeaders.REQUEST_ID],
 * otherwise generates `req-...` once and stores it on the call.
 */
object RequestCorrelation {
    private val key = AttributeKey<String>("RequestCorrelationId")

    fun id(call: ApplicationCall): String {
        call.request.headers[RequestHeaders.REQUEST_ID]?.trim()?.takeIf { it.isNotEmpty() }?.let {
            return it
        }
        call.attributes.getOrNull(key)?.let { return it }
        val generated = "req-${UUID.randomUUID()}"
        call.attributes.put(key, generated)
        return generated
    }
}
