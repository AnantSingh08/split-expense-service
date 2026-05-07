package com.splitEz.service

import com.splitEz.models.SmartSettlementResult
import com.splitEz.models.UserBalances
import java.math.BigDecimal
import java.util.UUID

/**
 * Derives balances from expenses/splits (read-only projection). No persistence.
 * Also exposes signed net cashflow per user for a group (input to settlement).
 */
interface BalanceService {
    /**
     * Per-other-user net from [userId]'s view: paid expenses credit splitters (they owe userId); being on a split
     * when someone else paid debits against the payer (userId owes them). Values merge across all expenses.
     */
    suspend fun getBalancesForUser(userId: UUID): UserBalances

    /** Signed net per user in [groupId] (payer +split, splitters −split); sums to zero when books are consistent. */
    suspend fun computeNetBalancesForGroup(groupId: UUID): Map<UUID, BigDecimal>

    /**
     * Pairwise who-owes-whom inside [groupId], aggregated from all expenses (same net + greedy settle as settlement).
     * [requesterId] must be an **ACTIVE** member or [NotGroupMemberException] is thrown.
     */
    suspend fun getPairwiseBalancesForGroup(requesterId: UUID, groupId: UUID): SmartSettlementResult

    /** Parses [groupIdRaw] as UUID then delegates to [getPairwiseBalancesForGroup]. */
    suspend fun getPairwiseBalancesForGroupFromRequest(requesterId: UUID, groupIdRaw: String): SmartSettlementResult
}
