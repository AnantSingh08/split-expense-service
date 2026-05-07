package com.splitEz.repository

import com.splitEz.models.DataIntegrityException
import java.util.UUID

/**
 * Thrown when inserting a split would violate the unique constraint on (expense_id, user_id).
 */
class DuplicateSplitException(
    val expenseId: UUID,
    val userId: UUID,
    cause: Throwable? = null,
) : DataIntegrityException(
        "Duplicate split: expense_id=$expenseId and user_id=$userId already exist (unique constraint).",
    ) {
    init {
        if (cause != null) initCause(cause)
    }
}
