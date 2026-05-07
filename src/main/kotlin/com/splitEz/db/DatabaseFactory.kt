package com.splitEz.db

import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.transactions.TransactionManager

object DatabaseFactory {
    private var database: Database? = null

    fun databaseOrNull(): Database? = database

    fun requireDatabase(): Database =
        database ?: error("Database is not initialized. Call DatabaseFactory.init() during application startup.")

    fun init(config: DatabaseConfig = DatabaseConfig.fromEnvironment()) {
        check(database == null) { "Database is already initialized" }
        database =
            Database.connect(
                url = config.jdbcUrl,
                driver = config.driverClassName,
            )
    }

    fun shutdown() {
        val db = database ?: return
        TransactionManager.closeAndUnregister(db)
        database = null
    }
}
