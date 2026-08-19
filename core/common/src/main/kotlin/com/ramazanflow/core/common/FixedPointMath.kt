package com.ramazanflow.core.common

import java.math.BigInteger

object FixedPointMath {
    const val MICRO_SCALE = 1_000_000L
    const val SAT_SCALE = 100_000_000L

    fun mulDivFloor(left: Long, right: Long, divisor: Long): Long {
        require(left >= 0L) { "left must be non-negative" }
        require(right >= 0L) { "right must be non-negative" }
        require(divisor > 0L) { "divisor must be positive" }
        if (left == 0L || right == 0L) return 0L
        if (left <= Long.MAX_VALUE / right) return left * right / divisor
        return BigInteger.valueOf(left)
            .multiply(BigInteger.valueOf(right))
            .divide(BigInteger.valueOf(divisor))
            .longValueExact()
    }

    fun quoteMicros(priceMicros: Long, quantitySats: Long): Long =
        mulDivFloor(priceMicros, quantitySats, SAT_SCALE)

    fun vwapMicros(totalQuoteMicros: Long, totalQuantitySats: Long): Long =
        if (totalQuantitySats == 0L) 0L
        else mulDivFloor(totalQuoteMicros, SAT_SCALE, totalQuantitySats)
}
