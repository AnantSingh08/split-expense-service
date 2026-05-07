package com.splitEz.models

import java.math.BigDecimal
import java.util.UUID

/** Positive [amount]: [otherUserId] owes the viewer. Negative: the viewer owes [otherUserId]. */
data class BalanceEntry(
    val otherUserId: UUID,
    val amount: BigDecimal,
)

data class UserBalances(
    val userId: UUID,
    val balances: List<BalanceEntry>,
)
