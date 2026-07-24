package com.simploid.runtime.data

import java.math.BigDecimal
import java.math.RoundingMode

object CurrencyMath {
    fun multiply(amount: Long, factor: Double): Long =
        BigDecimal(amount)
            .multiply(BigDecimal.valueOf(factor))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()

    fun divide(amount: Long, divisor: Double): Long =
        BigDecimal(amount)
            .divide(BigDecimal.valueOf(divisor), 0, RoundingMode.HALF_UP)
            .longValueExact()

    fun add(a: Long, b: Long): Long = a + b
    fun subtract(a: Long, b: Long): Long = a - b
    fun toDecimal(a: Long, b: Long): Double = a.toDouble() / b.toDouble()
    fun sum(values: List<Long>): Long = values.sumOf { it }
    fun avg(values: List<Long>): Long =
        if (values.isEmpty()) 0L
        else BigDecimal(values.sumOf { it })
            .divide(BigDecimal(values.size), 0, RoundingMode.HALF_UP)
            .longValueExact()
}