package com.splitEz.plugins

import com.splitEz.db.DatabaseConfig
import com.splitEz.db.DatabaseFactory
import com.splitEz.db.ExpenseSchema
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped

fun Application.configureDatabase() {
    DatabaseFactory.init(DatabaseConfig.fromEnvironment())
    ExpenseSchema.ensureInstalled()
    monitor.subscribe(ApplicationStopped) {
        DatabaseFactory.shutdown()
    }
}
