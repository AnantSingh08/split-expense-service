package com.splitEz

import com.splitEz.db.DatabaseConfig
import com.splitEz.plugins.configureDatabase
import com.splitEz.plugins.configureHttp
import com.splitEz.plugins.configureSerialization
import com.splitEz.plugins.configureStatusPages
import com.splitEz.repository.BalanceRepositoryImpl
import com.splitEz.repository.ExpenseRepositoryImpl
import com.splitEz.repository.PersonalExpenseRepositoryImpl
import com.splitEz.integration.UserLookupHttpClient
import com.splitEz.integration.createUserLookupHttpClient
import com.splitEz.auth.AuthProvider
import com.splitEz.auth.EmailHeaderAuthProvider
import com.splitEz.repository.GroupReadRepositoryImpl
import com.splitEz.repository.GroupRepositoryImpl
import com.splitEz.routes.configureRouting
import com.splitEz.service.BalanceService
import com.splitEz.service.BalanceServiceImpl
import com.splitEz.service.PersonalExpenseService
import com.splitEz.service.PersonalExpenseServiceImpl
import com.splitEz.service.SettlementService
import com.splitEz.service.SettlementServiceImpl
import com.splitEz.service.ExpenseService
import com.splitEz.service.ExpenseServiceImpl
import com.splitEz.service.GroupService
import com.splitEz.service.GroupServiceImpl
import com.splitEz.service.UserLookupPort
import io.ktor.server.application.Application

fun Application.module() {
    configureHttp()
    configureSerialization()
    configureStatusPages()
    if (isDatabaseEnabled()) {
        configureDatabase()
    }

    val authProvider: AuthProvider?
    val groupService: GroupService?
    val expenseService: ExpenseService?
    val balanceService: BalanceService?
    val settlementService: SettlementService?
    val personalExpenseService: PersonalExpenseService?
    if (isDatabaseEnabled()) {
        val userLookup: UserLookupPort =
            UserLookupHttpClient(
                httpClient = createUserLookupHttpClient(),
                baseUrl = resolveUserServiceBaseUrl(),
            )
        authProvider = EmailHeaderAuthProvider(userLookup = userLookup)
        val groupReadRepository = GroupReadRepositoryImpl()
        groupService =
            GroupServiceImpl(
                groupRepository = GroupRepositoryImpl(),
                groupReadRepository = groupReadRepository,
                userLookup = userLookup,
            )
        val balanceRepository = BalanceRepositoryImpl()
        expenseService =
            ExpenseServiceImpl(
                expenseRepository = ExpenseRepositoryImpl(),
                groupReadRepository = groupReadRepository,
                userLookup = userLookup,
            )
        balanceService =
            BalanceServiceImpl(
                balanceRepository = balanceRepository,
                groupReadRepository = groupReadRepository,
            )
        settlementService =
            SettlementServiceImpl(
                balanceService = balanceService,
                groupReadRepository = groupReadRepository,
            )
        personalExpenseService =
            PersonalExpenseServiceImpl(
                personalExpenseRepository = PersonalExpenseRepositoryImpl(),
            )
    } else {
        authProvider = null
        groupService = null
        expenseService = null
        balanceService = null
        settlementService = null
        personalExpenseService = null
    }

    configureRouting(
        authProvider = authProvider,
        groupService = groupService,
        expenseService = expenseService,
        balanceService = balanceService,
        settlementService = settlementService,
        personalExpenseService = personalExpenseService,
    )
}

private fun Application.isDatabaseEnabled(): Boolean =
    environment.config
        .propertyOrNull("database.enabled")
        ?.getString()
        ?.toBooleanStrictOrNull() ?: true

/** Base URL of the user service (no trailing path). `GET {base}/users/email/{email}` must return user id JSON or 404. */
private fun Application.resolveUserServiceBaseUrl(): String {
    val fromEnv = System.getenv("USER_SERVICE_BASE_URL")?.trim()?.takeIf { it.isNotEmpty() }
    if (fromEnv != null) return fromEnv
    val fromDotEnv =
        DatabaseConfig.dotEnvFromProjectRoot()["USER_SERVICE_BASE_URL"]?.trim()?.takeIf {
            it.isNotEmpty()
        }
    if (fromDotEnv != null) return fromDotEnv
    val fromConfig =
        environment.config
            .propertyOrNull("userService.baseUrl")
            ?.getString()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    return fromConfig
        ?: error(
            "Set USER_SERVICE_BASE_URL (OS env or .env) or userService.baseUrl " +
                "(required when database.enabled is true for group creation).",
        )
}
