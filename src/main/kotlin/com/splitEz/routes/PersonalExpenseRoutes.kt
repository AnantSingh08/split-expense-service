package com.splitEz.routes

import com.splitEz.auth.AuthProvider
import com.splitEz.models.ApiError
import com.splitEz.models.CreatePersonalExpenseRequest
import com.splitEz.models.PersonalExpenseListResponseDto
import com.splitEz.models.UpdatePersonalExpenseRequest
import com.splitEz.models.toResponseDto
import com.splitEz.service.PersonalExpenseService
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import org.slf4j.LoggerFactory
import java.util.UUID

private val personalExpenseLog = LoggerFactory.getLogger("PersonalExpenseRoutes")

fun Route.personalExpenseRoutes(personalExpenseService: PersonalExpenseService, authProvider: AuthProvider) {
    route("personal-expenses") {
        post {
            val auth = authProvider.resolve(call)
            val ownerId = UUID.fromString(auth.userId)

            val body = call.receive<CreatePersonalExpenseRequest>()
            val created =
                try {
                    personalExpenseService.createFromRequest(ownerId = ownerId, body = body)
                } catch (e: IllegalArgumentException) {
                    call.respond(HttpStatusCode.BadRequest, ApiError(e.message ?: "invalid request"))
                    return@post
                } catch (e: Exception) {
                    personalExpenseLog.error("create personal expense failed", e)
                    call.respond(HttpStatusCode.InternalServerError, ApiError(e.message ?: "error"))
                    return@post
                }

            call.respond(HttpStatusCode.Created, created.toResponseDto())
        }

        get {
            val auth = authProvider.resolve(call)
            val requesterId = UUID.fromString(auth.userId)

            val list =
                try {
                    personalExpenseService.listForUser(requesterId = requesterId, userId = requesterId)
                } catch (e: IllegalArgumentException) {
                    call.respond(HttpStatusCode.Forbidden, ApiError(e.message ?: "forbidden"))
                    return@get
                }

            call.respond(PersonalExpenseListResponseDto(list.map { it.toResponseDto() }))
        }

        route("expense") {
            put("{id}") {
                val auth = authProvider.resolve(call)
                val ownerId = UUID.fromString(auth.userId)

                val expenseIdRaw = call.parameters["id"]?.trim().orEmpty()
                if (expenseIdRaw.isEmpty()) {
                    call.respond(HttpStatusCode.BadRequest, ApiError("invalid expense id"))
                    return@put
                }
                val body = call.receive<UpdatePersonalExpenseRequest>()

                val updated =
                    try {
                        personalExpenseService.updateFromRequest(
                            ownerId = ownerId,
                            expenseIdRaw = expenseIdRaw,
                            body = body,
                        )
                    } catch (e: IllegalArgumentException) {
                        when (e.message) {
                            "invalid expense id", "invalid amount", "invalid date" ->
                                call.respond(HttpStatusCode.BadRequest, ApiError(e.message!!))
                            else ->
                                call.respond(HttpStatusCode.NotFound, ApiError(e.message ?: "not found"))
                        }
                        return@put
                    }

                call.respond(updated.toResponseDto())
            }

            delete("{id}") {
                val auth = authProvider.resolve(call)
                val ownerId = UUID.fromString(auth.userId)

                val expenseIdRaw = call.parameters["id"]?.trim().orEmpty()
                if (expenseIdRaw.isEmpty()) {
                    call.respond(HttpStatusCode.BadRequest, ApiError("invalid expense id"))
                    return@delete
                }

                try {
                    personalExpenseService.deleteFromRequest(ownerId = ownerId, expenseIdRaw = expenseIdRaw)
                } catch (e: IllegalArgumentException) {
                    when (e.message) {
                        "invalid expense id" ->
                            call.respond(HttpStatusCode.BadRequest, ApiError(e.message!!))
                        else ->
                            call.respond(HttpStatusCode.NotFound, ApiError(e.message ?: "not found"))
                    }
                    return@delete
                }

                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}
