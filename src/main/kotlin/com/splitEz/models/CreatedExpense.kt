package com.splitEz.models

import java.math.BigDecimal
import java.util.UUID

data class ExpenseSplit(
    val userId: UUID,
    val amount: BigDecimal,
)

data class CreatedExpense(
    val expenseId: UUID,
    val groupId: UUID,
    val paidBy: UUID,
    val amount: BigDecimal,
    val splits: List<ExpenseSplit>,
)

fun CreatedExpense.toCreateExpenseResponse(): CreateExpenseResponse =
    CreateExpenseResponse(
        expenseId = expenseId.toString(),
        groupId = groupId.toString(),
        paidBy = paidBy.toString(),
        amount = amount,
        splits =
            splits.map { s ->
                SplitAmountDto(
                    userId = s.userId.toString(),
                    amount = s.amount,
                )
            },
    )
