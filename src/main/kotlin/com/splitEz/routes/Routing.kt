package com.splitEz.routes

import com.splitEz.auth.AuthProvider
import com.splitEz.service.BalanceService
import com.splitEz.service.ExpenseService
import com.splitEz.service.GroupService
import com.splitEz.service.PersonalExpenseService
import com.splitEz.service.SettlementService
import io.ktor.server.application.Application
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing

fun Application.configureRouting(
    authProvider: AuthProvider? = null,
    groupService: GroupService? = null,
    expenseService: ExpenseService? = null,
    balanceService: BalanceService? = null,
    settlementService: SettlementService? = null,
    personalExpenseService: PersonalExpenseService? = null,
) {
    routing {
        get("/") {
            call.respondText("SplitEZ expense service")
        }
        val auth = authProvider
        if (auth != null) {
            if (groupService != null) {
                groupRoutes(groupService, balanceService, auth)
            }
            if (expenseService != null) {
                expenseRoutes(expenseService, auth)
            }
            if (balanceService != null) {
                balanceRoutes(balanceService, auth)
            }
            if (settlementService != null) {
                settlementRoutes(settlementService, auth)
            }
            if (personalExpenseService != null) {
                personalExpenseRoutes(personalExpenseService, auth)
            }
        }
    }
}
