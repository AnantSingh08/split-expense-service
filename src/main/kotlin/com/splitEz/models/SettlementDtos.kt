package com.splitEz.models

import java.math.BigDecimal
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable

@Serializable
data class SmartSettleRequest(
    val groupId: String,
)

@Serializable
data class SettlementLineDto(
    val fromUserId: String,
    val toUserId: String,
    @Contextual val amount: BigDecimal,
)

@Serializable
data class SmartSettleResponseDto(
    val groupId: String,
    val settlements: List<SettlementLineDto>,
)

fun SmartSettlementResult.toSmartSettleResponseDto(): SmartSettleResponseDto =
    SmartSettleResponseDto(
        groupId = groupId.toString(),
        settlements =
            settlements.map { s ->
                SettlementLineDto(
                    fromUserId = s.fromUserId.toString(),
                    toUserId = s.toUserId.toString(),
                    amount = s.amount,
                )
            },
    )
