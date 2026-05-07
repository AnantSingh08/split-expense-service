package com.splitEz.plugins

import com.splitEz.models.ApiError
import com.splitEz.models.ApiErrorCode
import com.splitEz.models.DataIntegrityException
import com.splitEz.service.NotGroupMemberException
import com.splitEz.service.UserLookupFailureException
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import kotlinx.serialization.SerializationException
import org.slf4j.LoggerFactory

private val statusPagesLog = LoggerFactory.getLogger("StatusPages")

fun Application.configureStatusPages() {
    install(StatusPages) {
        exception<DataIntegrityException> { call, cause ->
            statusPagesLog.error(
                "Data integrity violation: {}",
                cause.message,
                cause,
            )
            call.respond(
                HttpStatusCode.UnprocessableEntity,
                ApiError(cause.message ?: "data integrity error"),
            )
        }
        exception<SerializationException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiError("invalid JSON body: ${cause.message ?: "could not decode request"}"),
            )
        }
        exception<BadRequestException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiError(cause.message ?: "bad request"),
            )
        }
        exception<IllegalArgumentException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiError(cause.message ?: "bad request"),
            )
        }
        exception<NotGroupMemberException> { call, cause ->
            call.respond(
                HttpStatusCode.Forbidden,
                ApiError(cause.message ?: "forbidden"),
            )
        }
        exception<UserLookupFailureException> { call, cause ->
            statusPagesLog.error(
                "User service dependency failed: {}",
                cause.message,
                cause,
            )
            call.respond(
                HttpStatusCode.BadGateway,
                ApiError(
                    message = cause.message ?: "user service unavailable",
                    code = ApiErrorCode.USER_SERVICE_UNAVAILABLE,
                ),
            )
        }
        exception<IllegalStateException> { call, cause ->
            statusPagesLog.error(cause.message, cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ApiError(cause.message ?: "internal error"),
            )
        }
        exception<Throwable> { call, cause ->
            statusPagesLog.error(cause.message, cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ApiError(cause.message ?: "internal error"),
            )
        }
    }
}
