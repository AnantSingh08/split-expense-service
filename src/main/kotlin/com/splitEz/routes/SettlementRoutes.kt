package com.splitEz.routes

import com.splitEz.auth.AuthProvider
import com.splitEz.models.ApiError
import com.splitEz.models.DataIntegrityException
import com.splitEz.models.SmartSettleRequest
import com.splitEz.models.toSmartSettleResponseDto
import com.splitEz.service.NotGroupMemberException
import com.splitEz.service.SettlementService
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import org.slf4j.LoggerFactory
import java.util.UUID

private val settlementRouteLog = LoggerFactory.getLogger("SettlementRoutes")

fun Route.settlementRoutes(settlementService: SettlementService, authProvider: AuthProvider) {
    route("settle") {
        post("smart") {
            val auth = authProvider.resolve(call)
            val requesterId = UUID.fromString(auth.userId)

            val body = call.receive<SmartSettleRequest>()

            val result =
                try {
                    settlementService.smartSettleFromRequest(requesterId = requesterId, body = body)
                } catch (e: NotGroupMemberException) {
                    throw e
                } catch (e: IllegalArgumentException) {
                    call.respond(HttpStatusCode.BadRequest, ApiError(e.message ?: "invalid request"))
                    return@post
                } catch (e: DataIntegrityException) {
                    throw e
                } catch (e: Exception) {
                    settlementRouteLog.error("smart settle failed", e)
                    call.respond(
                        HttpStatusCode.InternalServerError,
                        ApiError(e.message ?: "internal error"),
                    )
                    return@post
                }

            call.respond(HttpStatusCode.OK, result.toSmartSettleResponseDto())
        }
    }
}
