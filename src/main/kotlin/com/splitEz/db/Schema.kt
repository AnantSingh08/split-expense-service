package com.splitEz.db

import com.splitEz.db.tables.Expenses
import com.splitEz.db.tables.GroupMembers
import com.splitEz.db.tables.Groups
import com.splitEz.db.tables.PersonalExpenses
import com.splitEz.db.tables.Splits
import org.jetbrains.exposed.sql.SchemaUtils

object ExpenseSchema {
    /**
     * Creates missing tables and columns (bootstrap for local/dev).
     * For production history and rollbacks, prefer a migration tool (e.g. Flyway) later.
     */
    @Suppress("DEPRECATION")
    fun ensureInstalled() {
        dbTransaction {
            SchemaUtils.createMissingTablesAndColumns(
                Groups,
                GroupMembers,
                Expenses,
                Splits,
                PersonalExpenses,
            )
        }
    }
}
