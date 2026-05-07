package com.splitEz.models

import java.math.BigDecimal
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable

@Serializable
data class CreatePersonalExpenseRequest(
    val amount: String,
    val note: String? = null,
    val date: String,
)

@Serializable
data class UpdatePersonalExpenseRequest(
    val amount: String,
    val note: String? = null,
    val date: String,
)

@Serializable
data class PersonalExpenseResponseDto(
    val id: String,
    val userId: String,
    @Contextual val amount: BigDecimal,
    val note: String,
    val date: String,
)

@Serializable
data class PersonalExpenseListResponseDto(
    val expenses: List<PersonalExpenseResponseDto>,
)

fun PersonalExpense.toResponseDto(): PersonalExpenseResponseDto =
    PersonalExpenseResponseDto(
        id = id.toString(),
        userId = userId.toString(),
        amount = amount,
        note = note,
        date = date.toString(),
    )
