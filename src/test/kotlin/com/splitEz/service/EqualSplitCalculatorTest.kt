package com.splitEz.service

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals

class EqualSplitCalculatorTest {

    @Test
    fun `equalSharesHalfUp sums to total for n equals 2`() {
        val parts = EqualSplitCalculator.equalSharesHalfUp(BigDecimal("1000"), 2)
        assertEquals(listOf(BigDecimal("500.0000"), BigDecimal("500.0000")), parts)
        assertEquals(BigDecimal("1000.0000"), parts.fold(BigDecimal.ZERO) { a, b -> a.add(b) })
    }

    @Test
    fun `equalSharesHalfUp sums to total for n equals 3`() {
        val parts = EqualSplitCalculator.equalSharesHalfUp(BigDecimal("1000"), 3)
        assertEquals(BigDecimal("1000.0000"), parts.fold(BigDecimal.ZERO) { a, b -> a.add(b) })
        assertEquals(BigDecimal("333.3333"), parts[0])
        assertEquals(BigDecimal("333.3333"), parts[1])
        assertEquals(BigDecimal("333.3334"), parts[2])
    }
}
