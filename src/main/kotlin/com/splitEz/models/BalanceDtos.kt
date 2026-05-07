package com.splitEz.models

import java.math.BigDecimal
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable

@Serializable
data class BalanceLineDto(
    val otherUserId: String,
    @Contextual val amount: BigDecimal,
)

@Serializable
data class BalancesResponseDto(
    val userId: String,
    val balances: List<BalanceLineDto>,
)

fun UserBalances.toBalancesResponseDto(): BalancesResponseDto =
    BalancesResponseDto(
        userId = userId.toString(),
        balances =
            balances.map { b ->
                BalanceLineDto(
                    otherUserId = b.otherUserId.toString(),
                    amount = b.amount,
                )
            },
    )
