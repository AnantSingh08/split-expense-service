package com.splitEz.service

import com.splitEz.models.CreatePersonalExpenseRequest
import com.splitEz.models.PersonalExpense
import com.splitEz.models.UpdatePersonalExpenseRequest
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

interface PersonalExpenseService {
    suspend fun create(
        ownerId: UUID,
        amount: BigDecimal,
        note: String,
        date: LocalDate,
    ): PersonalExpense

    suspend fun listForUser(
        requesterId: UUID,
        userId: UUID,
    ): List<PersonalExpense>

    suspend fun update(
        ownerId: UUID,
        expenseId: UUID,
        amount: BigDecimal,
        note: String,
        date: LocalDate,
    ): PersonalExpense

    suspend fun delete(
        ownerId: UUID,
        expenseId: UUID,
    )

    suspend fun createFromRequest(ownerId: UUID, body: CreatePersonalExpenseRequest): PersonalExpense

    suspend fun updateFromRequest(
        ownerId: UUID,
        expenseIdRaw: String,
        body: UpdatePersonalExpenseRequest,
    ): PersonalExpense

    suspend fun deleteFromRequest(ownerId: UUID, expenseIdRaw: String)
}
