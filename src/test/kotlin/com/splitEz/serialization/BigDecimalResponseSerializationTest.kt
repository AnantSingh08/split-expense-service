package com.splitEz.serialization

import com.splitEz.models.BalanceLineDto
import com.splitEz.models.BalancesResponseDto
import com.splitEz.models.CreateExpenseResponse
import com.splitEz.models.SettlementLineDto
import com.splitEz.models.SmartSettleResponseDto
import com.splitEz.models.SplitAmountDto
import java.math.BigDecimal
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule

class BigDecimalResponseSerializationTest {

    private val json =
        Json {
            serializersModule =
                SerializersModule {
                    contextual(BigDecimal::class, BigDecimalAsNumberSerializer)
                }
            ignoreUnknownKeys = true
        }

    @Test
    fun createExpenseResponse_encodesAmountsAsJsonNumbers() {
        val dto =
            CreateExpenseResponse(
                expenseId = UUID.randomUUID().toString(),
                groupId = UUID.randomUUID().toString(),
                paidBy = UUID.randomUUID().toString(),
                amount = BigDecimal("800"),
                splits =
                    listOf(
                        SplitAmountDto(UUID.randomUUID().toString(), BigDecimal("400")),
                    ),
            )
        val s = json.encodeToString(CreateExpenseResponse.serializer(), dto)
        assertFalse(s.contains("\"amount\":\""), "amount must not be a JSON string")
        assertTrue(s.contains("\"amount\":800"), "root amount as number")
        assertTrue(s.contains("\"amount\":400"), "split amount as number")
    }

    @Test
    fun balancesResponse_encodesAmountAsJsonNumber() {
        val dto =
            BalancesResponseDto(
                userId = UUID.randomUUID().toString(),
                balances =
                    listOf(
                        BalanceLineDto(otherUserId = UUID.randomUUID().toString(), amount = BigDecimal("-200.5")),
                    ),
            )
        val s = json.encodeToString(BalancesResponseDto.serializer(), dto)
        assertFalse(s.contains("\"amount\":\""))
        assertTrue(s.contains("\"amount\":-200.5"))
    }

    @Test
    fun smartSettleResponse_encodesAmountAsJsonNumber() {
        val dto =
            SmartSettleResponseDto(
                groupId = UUID.randomUUID().toString(),
                settlements =
                    listOf(
                        SettlementLineDto(
                            fromUserId = UUID.randomUUID().toString(),
                            toUserId = UUID.randomUUID().toString(),
                            amount = BigDecimal("12.34"),
                        ),
                    ),
            )
        val s = json.encodeToString(SmartSettleResponseDto.serializer(), dto)
        assertFalse(s.contains("\"amount\":\""))
        assertTrue(s.contains("\"amount\":12.34"))
    }
}
