package com.ramazanflow.core.common

import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FixedPointMathTest {
    @Test fun normalTrade() = assertEquals(67_421_500L, FixedPointMath.quoteMicros(67_421_500_000L, 100_000L))

    @Test fun whaleTradeUsesSafePath() = assertEquals(
        67_421_500_000_000L,
        FixedPointMath.quoteMicros(67_421_500_000L, 100_000_000_000L),
    )

    @Test fun fallbackMatchesBigInteger() {
        val left = Long.MAX_VALUE / 2
        val right = 2L
        val expected = BigInteger.valueOf(left).multiply(BigInteger.valueOf(right)).divide(BigInteger.valueOf(3)).toLong()
        assertEquals(expected, FixedPointMath.mulDivFloor(left, right, 3L))
    }

    @Test fun decimalParserRejectsInvalidValues() {
        listOf("", ".", "12.3.4", "+12", "1e-8", " 12").forEach { raw ->
            assertThrows(ExactParseException::class.java) { ExactDecimalParser.priceMicros(raw) }
        }
    }

    @Test fun decimalParserIsExact() {
        assertEquals(67_421_500_000L, ExactDecimalParser.priceMicros("67421.50"))
        assertEquals(1L, ExactDecimalParser.quantitySats("0.00000001"))
        assertEquals(123_456L, ExactDecimalParser.parseUnsigned("0.1234567", 6))
    }
}
