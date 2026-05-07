package com.splitEz.repository

import com.splitEz.db.dbSuspendTransaction
import com.splitEz.db.tables.Expenses
import com.splitEz.db.tables.Groups
import com.splitEz.db.tables.Splits
import org.jetbrains.exposed.dao.id.EntityID
import org.jetbrains.exposed.sql.selectAll
import java.math.BigDecimal
import java.util.UUID

data class SplitLedgerRow(
    val userId: UUID,
    val amount: BigDecimal,
)

data class ExpenseLedgerRow(
    val expenseId: UUID,
    val paidBy: UUID,
    /** Total charged on the expense row (must equal sum of split rows for a consistent ledger). */
    val totalAmount: BigDecimal,
    val splits: List<SplitLedgerRow>,
)

interface BalanceRepository {
    /** Expenses where [userId] is payer or appears on a split row, with all splits for that expense. */
    suspend fun loadExpensesTouchingUser(userId: UUID): List<ExpenseLedgerRow>

    /** All expenses in [groupId] with their splits (for group-wide settlement). */
    suspend fun loadExpensesInGroup(groupId: UUID): List<ExpenseLedgerRow>
}

class BalanceRepositoryImpl : BalanceRepository {
    override suspend fun loadExpensesTouchingUser(userId: UUID): List<ExpenseLedgerRow> =
        dbSuspendTransaction {
            val paidIds =
                Expenses
                    .selectAll()
                    .where { Expenses.paidBy eq userId }
                    .map { it[Expenses.id].value }
                    .toSet()

            val splitIds =
                Splits
                    .selectAll()
                    .where { Splits.userId eq userId }
                    .map { it[Splits.expenseId].value }
                    .toSet()

            val expenseIds = paidIds + splitIds

            expenseIds.map { expenseId -> loadExpenseLedgerRow(expenseId) }
        }

    override suspend fun loadExpensesInGroup(groupId: UUID): List<ExpenseLedgerRow> =
        dbSuspendTransaction {
            val expenseIds =
                Expenses
                    .selectAll()
                    .where { Expenses.groupId eq EntityID(groupId, Groups) }
                    .map { it[Expenses.id].value }

            expenseIds.map { expenseId -> loadExpenseLedgerRow(expenseId) }
        }

    private fun loadExpenseLedgerRow(expenseId: UUID): ExpenseLedgerRow {
        val expenseRow =
            Expenses
                .selectAll()
                .where { Expenses.id eq EntityID(expenseId, Expenses) }
                .single()
        val paidBy = expenseRow[Expenses.paidBy]
        val totalAmount = expenseRow[Expenses.amount]
        val splits =
            Splits
                .selectAll()
                .where { Splits.expenseId eq EntityID(expenseId, Expenses) }
                .map { row ->
                    SplitLedgerRow(
                        userId = row[Splits.userId],
                        amount = row[Splits.amount],
                    )
                }
        return ExpenseLedgerRow(
            expenseId = expenseId,
            paidBy = paidBy,
            totalAmount = totalAmount,
            splits = splits,
        )
    }
}
