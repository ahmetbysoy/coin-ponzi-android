package com.ramazanflow.core.common

class ExactParseException(message: String) : IllegalArgumentException(message)

object ExactDecimalParser {
    enum class FractionPolicy { TRUNCATE, REJECT }

    fun parseUnsigned(
        raw: String,
        scale: Int,
        policy: FractionPolicy = FractionPolicy.TRUNCATE,
    ): Long {
        require(scale in 0..18) { "scale must be between 0 and 18" }
        validate(raw)

        val dotIndex = raw.indexOf('.')
        val integerPart = if (dotIndex < 0) raw else raw.substring(0, dotIndex)
        val fractionalPart = if (dotIndex < 0) "" else raw.substring(dotIndex + 1)

        val integer = if (integerPart.isEmpty()) 0L else integerPart.toLongOrNull()
            ?: throw ExactParseException("Invalid integer part: $raw")
        val integerScaled = try {
            Math.multiplyExact(integer, POW10[scale])
        } catch (_: ArithmeticException) {
            throw ExactParseException("Integer overflow: $raw")
        }

        val fractionScaled = when {
            fractionalPart.isEmpty() -> 0L
            scale == 0 && policy == FractionPolicy.TRUNCATE -> 0L
            scale == 0 -> throw ExactParseException("Fraction not allowed at scale 0: $raw")
            fractionalPart.length > scale && policy == FractionPolicy.REJECT ->
                throw ExactParseException("Too many fraction digits: $raw")
            fractionalPart.length > scale -> fractionalPart.substring(0, scale).toLong()
            else -> fractionalPart.toLong() * POW10[scale - fractionalPart.length]
        }

        return try {
            Math.addExact(integerScaled, fractionScaled)
        } catch (_: ArithmeticException) {
            throw ExactParseException("Result overflow: $raw")
        }
    }

    fun priceMicros(raw: String): Long = parseUnsigned(raw, 6)
    fun quantitySats(raw: String): Long = parseUnsigned(raw, 8)

    private fun validate(raw: String) {
        if (raw.isEmpty()) throw ExactParseException("Empty value")
        var dotSeen = false
        var digitCount = 0
        raw.forEach { char ->
            when {
                char in '0'..'9' -> digitCount++
                char == '.' && !dotSeen -> dotSeen = true
                else -> throw ExactParseException("Invalid character '$char': $raw")
            }
        }
        if (digitCount == 0) throw ExactParseException("At least one digit is required: $raw")
    }

    private val POW10 = longArrayOf(
        1L, 10L, 100L, 1_000L, 10_000L, 100_000L, 1_000_000L,
        10_000_000L, 100_000_000L, 1_000_000_000L, 10_000_000_000L,
        100_000_000_000L, 1_000_000_000_000L, 10_000_000_000_000L,
        100_000_000_000_000L, 1_000_000_000_000_000L,
        10_000_000_000_000_000L, 100_000_000_000_000_000L,
        1_000_000_000_000_000_000L,
    )
}
