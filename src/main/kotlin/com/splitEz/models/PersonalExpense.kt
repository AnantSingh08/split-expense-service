package com.splitEz.models

import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class PersonalExpense(
    val id: UUID,
    val userId: UUID,
    val amount: BigDecimal,
    val note: String,
    val date: LocalDate,
)
