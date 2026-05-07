package com.splitEz.repository

import com.splitEz.db.dbSuspendTransaction
import com.splitEz.db.tables.Expenses
import com.splitEz.db.tables.Groups
import com.splitEz.db.tables.Splits
import org.jetbrains.exposed.dao.id.EntityID
import org.jetbrains.exposed.sql.insert
import java.math.BigDecimal
import java.sql.SQLException
import java.util.UUID

data class ExpenseInsertRow(
    val groupId: UUID,
    val paidBy: UUID,
    val amount: BigDecimal,
    val description: String,
)

data class SplitInsertRow(
    val userId: UUID,
    val amount: BigDecimal,
)

interface ExpenseRepository {
    /**
     * Inserts one expense and its split rows in a single transaction.
     * Callers must enforce membership, amounts, and ledger rules in the service layer.
     */
    suspend fun insertExpenseWithSplits(
        expense: ExpenseInsertRow,
        splits: List<SplitInsertRow>,
    ): UUID
}

class ExpenseRepositoryImpl : ExpenseRepository {
    override suspend fun insertExpenseWithSplits(
        expense: ExpenseInsertRow,
        splits: List<SplitInsertRow>,
    ): UUID =
        dbSuspendTransaction {
            val expenseId = UUID.randomUUID()
            Expenses.insert {
                it[Expenses.id] = EntityID(expenseId, Expenses)
                it[Expenses.groupId] = EntityID(expense.groupId, Groups)
                it[Expenses.paidBy] = expense.paidBy
                it[Expenses.amount] = expense.amount
                it[Expenses.description] = expense.description
            }
            for (s in splits) {
                try {
                    Splits.insert {
                        it[Splits.id] = EntityID(UUID.randomUUID(), Splits)
                        it[Splits.expenseId] = EntityID(expenseId, Expenses)
                        it[Splits.userId] = s.userId
                        it[Splits.amount] = s.amount
                    }
                } catch (e: Exception) {
                    if (e.isPostgresUniqueViolation()) {
                        throw DuplicateSplitException(expenseId, s.userId, e)
                    }
                    throw e
                }
            }
            expenseId
        }
}

private fun Throwable.isPostgresUniqueViolation(): Boolean {
    var t: Throwable? = this
    while (t != null) {
        if (t is SQLException && t.sqlState == "23505") return true
        t = t.cause
    }
    return false
}
