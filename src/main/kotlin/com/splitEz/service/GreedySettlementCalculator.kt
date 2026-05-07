package com.splitEz.service

import com.splitEz.models.DataIntegrityException
import com.splitEz.models.SettlementTransfer
import java.math.BigDecimal
import java.util.UUID

/**
 * Greedy settlement: sort creditors and debtors by magnitude, repeatedly match
 * the current largest creditor with the current largest debtor until cleared.
 * Operates only on signed net balance maps (produced by [BalanceService]).
 */
internal object GreedySettlementCalculator {

    fun settle(net: Map<UUID, BigDecimal>): List<SettlementTransfer> {
        val totalCredits = sumPositiveBalances(net)
        val totalDebits = sumDebitMagnitudes(net)
        if (totalCredits.compareTo(totalDebits) != 0) {
            throw DataIntegrityException(
                "settlement precondition failed: total credits ($totalCredits) must equal total debits ($totalDebits)",
            )
        }

        val creditors =
            net
                .filter { it.value.compareTo(BigDecimal.ZERO) > 0 }
                .map { MutableBalance(it.key, it.value) }
                .sortedByDescending { it.remaining }
                .toMutableList()

        val debtors =
            net
                .filter { it.value.compareTo(BigDecimal.ZERO) < 0 }
                .map { MutableBalance(it.key, it.value.negate()) }
                .sortedByDescending { it.remaining }
                .toMutableList()

        val settlements = mutableListOf<SettlementTransfer>()
        var i = 0
        var j = 0
        while (i < creditors.size && j < debtors.size) {
            val c = creditors[i]
            val d = debtors[j]
            val pay = c.remaining.min(d.remaining)
            if (pay.compareTo(BigDecimal.ZERO) <= 0) {
                throw DataIntegrityException(
                    "settlement stalled: expected positive payment between debtor=${d.userId} and creditor=${c.userId}, got $pay",
                )
            }
            settlements +=
                SettlementTransfer(
                    fromUserId = d.userId,
                    toUserId = c.userId,
                    amount = pay,
                )
            c.remaining = c.remaining.subtract(pay)
            d.remaining = d.remaining.subtract(pay)
            if (c.remaining.compareTo(BigDecimal.ZERO) == 0) i++
            if (d.remaining.compareTo(BigDecimal.ZERO) == 0) j++
        }

        val unclearedCreditors =
            creditors.filter { it.remaining.compareTo(BigDecimal.ZERO) != 0 }
        if (unclearedCreditors.isNotEmpty()) {
            throw DataIntegrityException(
                "settlement incomplete: unsettled creditor residual total ${unclearedCreditors.sumRemaining()}; all balances must be cleared",
            )
        }
        val unclearedDebtors =
            debtors.filter { it.remaining.compareTo(BigDecimal.ZERO) != 0 }
        if (unclearedDebtors.isNotEmpty()) {
            throw DataIntegrityException(
                "settlement incomplete: unsettled debtor residual total ${unclearedDebtors.sumRemaining()}; all balances must be cleared",
            )
        }

        val totalSettled =
            settlements.fold(BigDecimal.ZERO) { acc, t -> acc.add(t.amount) }
        if (totalSettled.compareTo(totalCredits) != 0) {
            throw DataIntegrityException(
                "settlement integrity check failed: sum of transfer amounts ($totalSettled) must equal total credits ($totalCredits)",
            )
        }

        return settlements
    }

    private fun sumPositiveBalances(net: Map<UUID, BigDecimal>): BigDecimal =
        net.values.fold(BigDecimal.ZERO) { acc, v ->
            if (v.compareTo(BigDecimal.ZERO) > 0) acc.add(v) else acc
        }

    private fun sumDebitMagnitudes(net: Map<UUID, BigDecimal>): BigDecimal =
        net.values.fold(BigDecimal.ZERO) { acc, v ->
            if (v.compareTo(BigDecimal.ZERO) < 0) acc.add(v.negate()) else acc
        }

    private fun List<MutableBalance>.sumRemaining(): BigDecimal =
        fold(BigDecimal.ZERO) { acc, b -> acc.add(b.remaining) }

    private class MutableBalance(
        val userId: UUID,
        var remaining: BigDecimal,
    )
}
