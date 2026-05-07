package com.splitEz.routes

import com.splitEz.auth.AuthProvider
import com.splitEz.models.toBalancesResponseDto
import com.splitEz.service.BalanceService
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import java.util.UUID

fun Route.balanceRoutes(balanceService: BalanceService, authProvider: AuthProvider) {
    route("/balances") {
        get {
            val auth = authProvider.resolve(call)
            val userId = UUID.fromString(auth.userId)
            val balances = balanceService.getBalancesForUser(userId)
            call.respond(balances.toBalancesResponseDto())
        }
    }
}
