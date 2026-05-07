package com.splitEz.service

import com.splitEz.models.CreateExpenseRequest
import com.splitEz.models.CreatedExpense

/** Adds expenses, validates group membership, resolves participant emails, and owns equal-split math. */
interface ExpenseService {
    /**
     * [requesterEmail] identifies who submits (auth); must be on the group.
     * [body.paidByEmail] identifies who paid; resolved to [CreatedExpense.paidBy] via user service.
     */
    suspend fun addExpenseFromRequest(
        requesterEmail: String,
        body: CreateExpenseRequest,
    ): CreatedExpense
}
