package com.splitEz.service

import com.splitEz.models.CreatePersonalExpenseRequest
import com.splitEz.models.PersonalExpense
import com.splitEz.models.UpdatePersonalExpenseRequest
import com.splitEz.repository.PersonalExpenseInsert
import com.splitEz.repository.PersonalExpenseRecord
import com.splitEz.repository.PersonalExpenseRepository
import com.splitEz.repository.PersonalExpenseUpdate
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

class PersonalExpenseServiceImpl(
    private val personalExpenseRepository: PersonalExpenseRepository,
) : PersonalExpenseService {

    override suspend fun createFromRequest(ownerId: UUID, body: CreatePersonalExpenseRequest): PersonalExpense {
        val amount =
            try {
                BigDecimal(body.amount.trim())
            } catch (_: NumberFormatException) {
                throw IllegalArgumentException("invalid amount")
            }
        val date =
            try {
                LocalDate.parse(body.date.trim())
            } catch (_: Exception) {
                throw IllegalArgumentException("invalid date (use ISO-8601 yyyy-MM-dd)")
            }
        return create(ownerId = ownerId, amount = amount, note = body.note.orEmpty(), date = date)
    }

    override suspend fun updateFromRequest(
        ownerId: UUID,
        expenseIdRaw: String,
        body: UpdatePersonalExpenseRequest,
    ): PersonalExpense {
        val expenseId =
            runCatching { UUID.fromString(expenseIdRaw.trim()) }.getOrNull()
                ?: throw IllegalArgumentException("invalid expense id")
        val amount =
            try {
                BigDecimal(body.amount.trim())
            } catch (_: NumberFormatException) {
                throw IllegalArgumentException("invalid amount")
            }
        val date =
            try {
                LocalDate.parse(body.date.trim())
            } catch (_: Exception) {
                throw IllegalArgumentException("invalid date")
            }
        return update(
            ownerId = ownerId,
            expenseId = expenseId,
            amount = amount,
            note = body.note.orEmpty(),
            date = date,
        )
    }

    override suspend fun deleteFromRequest(ownerId: UUID, expenseIdRaw: String) {
        val expenseId =
            runCatching { UUID.fromString(expenseIdRaw.trim()) }.getOrNull()
                ?: throw IllegalArgumentException("invalid expense id")
        delete(ownerId = ownerId, expenseId = expenseId)
    }

    override suspend fun create(
        ownerId: UUID,
        amount: BigDecimal,
        note: String,
        date: LocalDate,
    ): PersonalExpense {
        validateAmount(amount)
        val trimmedNote = note.trim().take(MAX_NOTE_LEN)
        val id =
            personalExpenseRepository.insert(
                PersonalExpenseInsert(
                    userId = ownerId,
                    amount = amount,
                    note = trimmedNote,
                    date = date,
                ),
            )
        return PersonalExpense(
            id = id,
            userId = ownerId,
            amount = amount,
            note = trimmedNote,
            date = date,
        )
    }

    override suspend fun listForUser(
        requesterId: UUID,
        userId: UUID,
    ): List<PersonalExpense> {
        require(requesterId == userId) { "cannot list another user's personal expenses" }
        return personalExpenseRepository
            .listByUser(userId)
            .map { it.toDomain() }
    }

    override suspend fun update(
        ownerId: UUID,
        expenseId: UUID,
        amount: BigDecimal,
        note: String,
        date: LocalDate,
    ): PersonalExpense {
        validateAmount(amount)
        val trimmedNote = note.trim().take(MAX_NOTE_LEN)
        val ok =
            personalExpenseRepository.update(
                id = expenseId,
                userId = ownerId,
                update =
                    PersonalExpenseUpdate(
                        amount = amount,
                        note = trimmedNote,
                        date = date,
                    ),
            )
        require(ok) { "personal expense not found" }
        return personalExpenseRepository.findByIdAndUser(expenseId, ownerId)!!.toDomain()
    }

    override suspend fun delete(
        ownerId: UUID,
        expenseId: UUID,
    ) {
        val ok = personalExpenseRepository.delete(expenseId, ownerId)
        require(ok) { "personal expense not found" }
    }

    private fun validateAmount(amount: BigDecimal) {
        require(amount > BigDecimal.ZERO) { "amount must be greater than zero" }
    }

    private companion object {
        private const val MAX_NOTE_LEN = 4000
    }
}

private fun PersonalExpenseRecord.toDomain(): PersonalExpense =
    PersonalExpense(
        id = id,
        userId = userId,
        amount = amount,
        note = note,
        date = date,
    )
