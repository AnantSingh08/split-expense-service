package com.splitEz.routes

import com.splitEz.auth.AuthProvider
import com.splitEz.models.ApiError
import com.splitEz.models.DataIntegrityException
import com.splitEz.models.CreateExpenseRequest
import com.splitEz.models.toCreateExpenseResponse
import com.splitEz.service.ExpenseService
import com.splitEz.service.NotGroupMemberException
import com.splitEz.service.UserLookupFailureException
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import org.slf4j.LoggerFactory

private val expenseRouteLog = LoggerFactory.getLogger("ExpenseRoutes")

fun Route.expenseRoutes(expenseService: ExpenseService, authProvider: AuthProvider) {
    route("/expenses") {
        post {
            val auth = authProvider.resolve(call)

            val body = call.receive<CreateExpenseRequest>()

            val created =
                try {
                    expenseService.addExpenseFromRequest(
                        requesterEmail = auth.email,
                        body = body,
                    )
                } catch (e: UserLookupFailureException) {
                    throw e
                } catch (e: NotGroupMemberException) {
                    throw e
                } catch (e: IllegalArgumentException) {
                    call.respond(HttpStatusCode.BadRequest, ApiError(e.message ?: "invalid request"))
                    return@post
                } catch (e: DataIntegrityException) {
                    throw e
                } catch (e: Exception) {
                    expenseRouteLog.error("add expense failed", e)
                    call.respond(
                        HttpStatusCode.InternalServerError,
                        ApiError(e.message ?: "internal error"),
                    )
                    return@post
                }

            call.respond(HttpStatusCode.Created, created.toCreateExpenseResponse())
        }
    }
}
