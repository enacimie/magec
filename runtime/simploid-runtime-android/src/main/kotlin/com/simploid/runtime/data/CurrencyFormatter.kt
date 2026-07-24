package com.simploid.runtime.data

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object CurrencyFormatter {

    private var locale: Locale = Locale.getDefault()
    private var currency: Currency = Currency.getInstance("EUR")

    fun configure(locale: Locale, currencyCode: String) {
        this.locale = locale
        this.currency = Currency.getInstance(currencyCode)
    }

    fun format(amount: Long): String {
        val format = NumberFormat.getCurrencyInstance(locale)
        format.currency = currency
        return format.format(amount / 100.0)
    }

    fun formatPlain(amount: Long): String {
        val format = NumberFormat.getNumberInstance(locale)
        format.minimumFractionDigits = 2
        format.maximumFractionDigits = 2
        return format.format(amount / 100.0)
    }

    fun parse(input: String): Long {
        val cleaned = input.replace(Regex("[^0-9.,-]"), "").replace(",", ".")
        val value = cleaned.toDoubleOrNull() ?: 0.0
        return (value * 100).toLong()
    }
}
