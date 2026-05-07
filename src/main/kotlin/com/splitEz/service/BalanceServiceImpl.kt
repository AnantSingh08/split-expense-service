package com.splitEz.service

import com.splitEz.models.BalanceEntry
import com.splitEz.models.DataIntegrityException
import com.splitEz.models.SmartSettlementResult
import com.splitEz.models.UserBalances
import com.splitEz.repository.BalanceRepository
import com.splitEz.repository.ExpenseLedgerRow
import com.splitEz.repository.GroupReadRepository
import java.math.BigDecimal
import java.util.UUID

class BalanceServiceImpl(
    private val balanceRepository: BalanceRepository,
    private val groupReadRepository: GroupReadRepository,
) : BalanceService {

    override suspend fun getBalancesForUser(userId: UUID): UserBalances {
        val expenses = balanceRepository.loadExpensesTouchingUser(userId)
        validateLedgerConsistency(expenses)
        // Net cash with each *other* user from viewer's perspective: positive ⇒ they owe viewer; negative ⇒ viewer owes them.
        val netByOther = mutableMapOf<UUID, BigDecimal>()

        for (expense in expenses) {
            val payer = expense.paidBy
            when {
                payer == userId -> {
                    // Viewer paid: every other splitter owes them that split amount (skip self — no net edge to self).
                    for (split in expense.splits) {
                        if (split.userId == userId) continue
                        netByOther.merge(split.userId, split.amount, BigDecimal::add)
                    }
                }
                else -> {
                    // Someone else paid: viewer owes payer for their split row(s) only (sum all rows for this user).
                    val owedByViewer =
                        expense.splits
                            .filter { it.userId == userId }
                            .fold(BigDecimal.ZERO) { acc, s -> acc.add(s.amount) }
                    if (owedByViewer.compareTo(BigDecimal.ZERO) != 0) {
                        netByOther.merge(payer, owedByViewer.negate(), BigDecimal::add)
                    }
                }
            }
        }

        val balances =
            netByOther
                .filterValues { it.compareTo(BigDecimal.ZERO) != 0 }
                .map { (other, amount) -> BalanceEntry(otherUserId = other, amount = amount) }
                .sortedBy { it.otherUserId }

        return UserBalances(userId = userId, balances = balances)
    }

    override suspend fun computeNetBalancesForGroup(groupId: UUID): Map<UUID, BigDecimal> {
        val expenses = balanceRepository.loadExpensesInGroup(groupId)
        validateLedgerConsistency(expenses)
        return aggregateSignedNetFromLedger(expenses)
    }

    override suspend fun getPairwiseBalancesForGroup(requesterId: UUID, groupId: UUID): SmartSettlementResult {
        require(groupReadRepository.groupExists(groupId)) { "group does not exist" }
        if (!groupReadRepository.userIsActiveMemberOfGroup(groupId, requesterId)) {
            throw NotGroupMemberException()
        }
        val net = computeNetBalancesForGroup(groupId)
        val settlements = GreedySettlementCalculator.settle(net)
        return SmartSettlementResult(groupId = groupId, settlements = settlements)
    }

    override suspend fun getPairwiseBalancesForGroupFromRequest(
        requesterId: UUID,
        groupIdRaw: String,
    ): SmartSettlementResult {
        val groupId =
            runCatching { UUID.fromString(groupIdRaw.trim()) }.getOrNull()
                ?: throw IllegalArgumentException("invalid groupId")
        return getPairwiseBalancesForGroup(requesterId, groupId)
    }

    private fun validateLedgerConsistency(expenses: List<ExpenseLedgerRow>) {
        for (expense in expenses) {
            val splitSum = expense.splits.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.amount) }
            if (splitSum.compareTo(expense.totalAmount) != 0) {
                throw DataIntegrityException(
                    "inconsistent ledger for expense ${expense.expenseId}: splits sum to $splitSum but expense amount is ${expense.totalAmount}",
                )
            }
        }
    }

    /** Group-wide signed net: payer is credited each split amount, each splitter debited (double-entry; nets to zero). */
    private fun aggregateSignedNetFromLedger(expenses: List<ExpenseLedgerRow>): Map<UUID, BigDecimal> {
        val net = mutableMapOf<UUID, BigDecimal>()
        for (expense in expenses) {
            val payer = expense.paidBy
            for (split in expense.splits) {
                net.merge(payer, split.amount, BigDecimal::add)
                net.merge(split.userId, split.amount.negate(), BigDecimal::add)
            }
        }
        return net
    }
}
