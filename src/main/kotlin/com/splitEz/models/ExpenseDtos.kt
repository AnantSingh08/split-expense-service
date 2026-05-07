package com.splitEz.models

import java.math.BigDecimal
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable

/**
 * POST /expenses body.
 * [paidByEmail] is who paid (resolved server-side to a user id); may differ from the authenticated user.
 * [participants] are everyone sharing the expense **equally** (may include the payer, e.g. 3-way with A, B, C where A paid).
 */
@Serializable
data class CreateExpenseRequest(
    val groupId: String,
    /** Email of the member who paid; must be on the group and resolve via user service. */
    val paidByEmail: String,
    @Contextual val amount: BigDecimal,
    /** Emails of everyone splitting equally (normalized in service); may include [paidByEmail]. */
    val participants: List<String>,
    val splitType: String,
)

@Serializable
data class SplitAmountDto(
    val userId: String,
    @Contextual val amount: BigDecimal,
)

@Serializable
data class CreateExpenseResponse(
    val expenseId: String,
    val groupId: String,
    val paidBy: String,
    @Contextual val amount: BigDecimal,
    val splits: List<SplitAmountDto>,
)
