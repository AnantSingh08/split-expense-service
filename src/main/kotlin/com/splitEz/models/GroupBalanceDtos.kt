package com.splitEz.models

import java.math.BigDecimal
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable

@Serializable
data class GroupBalanceLineDto(
    val fromUserId: String,
    val toUserId: String,
    @Contextual val amount: BigDecimal,
)

@Serializable
data class GroupBalancesResponseDto(
    val groupId: String,
    val balances: List<GroupBalanceLineDto>,
)

fun SmartSettlementResult.toGroupBalancesResponseDto(): GroupBalancesResponseDto =
    GroupBalancesResponseDto(
        groupId = groupId.toString(),
        balances =
            settlements
                .filter { it.amount.compareTo(BigDecimal.ZERO) != 0 }
                .map { s ->
                    GroupBalanceLineDto(
                        fromUserId = s.fromUserId.toString(),
                        toUserId = s.toUserId.toString(),
                        amount = s.amount,
                    )
                },
    )
