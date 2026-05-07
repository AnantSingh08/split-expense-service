package com.splitEz.service

import java.math.BigDecimal
import java.math.RoundingMode

internal object EqualSplitCalculator {
    private const val MONEY_SCALE = 4

    /**
     * Equal split of [total] across [count] slots using [RoundingMode.DOWN] for each base share,
     * then assigns the remainder to the **last** slot so the parts sum exactly to [total].
     */
    fun equalAmounts(total: BigDecimal, count: Int): List<BigDecimal> {
        require(count > 0) { "participants must not be empty" }
        val n = count.toLong()
        val base = total.divide(BigDecimal.valueOf(n), MONEY_SCALE, RoundingMode.DOWN) // keep in sync with DB decimal scale
        val amounts = MutableList(count) { base }
        val assigned = base.multiply(BigDecimal.valueOf(n))
        val remainder = total.subtract(assigned)
        amounts[count - 1] = amounts[count - 1].add(remainder)
        return amounts
    }

    /**
     * Equal split across [count] people in `participants` order (the payer **may** be one of them, e.g. 3-way).
     * `total / count` at [MONEY_SCALE] with [RoundingMode.HALF_UP]; remainder on the **last** person so parts sum to [total].
     */
    fun equalSharesHalfUp(total: BigDecimal, count: Int): List<BigDecimal> {
        require(count > 0) { "participants must not be empty" }
        val n = BigDecimal.valueOf(count.toLong())
        val share = total.divide(n, MONEY_SCALE, RoundingMode.HALF_UP)
        val amounts = MutableList(count) { share }
        val assigned = share.multiply(n)
        val remainder = total.subtract(assigned)
        if (remainder.compareTo(BigDecimal.ZERO) != 0) {
            amounts[count - 1] = amounts[count - 1].add(remainder)
        }
        return amounts
    }
}
