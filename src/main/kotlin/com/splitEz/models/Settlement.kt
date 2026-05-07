package com.splitEz.models

import java.math.BigDecimal
import java.util.UUID

data class SettlementTransfer(
    val fromUserId: UUID,
    val toUserId: UUID,
    val amount: BigDecimal,
)

data class SmartSettlementResult(
    val groupId: UUID,
    val settlements: List<SettlementTransfer>,
)
