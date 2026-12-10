package com.example.smartwallet.domain.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs

/**
 * Currency amounts are stored as integer cents so addition and subtraction
 * do not drift the way binary floating point does.
 */
object Money {
    const val MAX_CENTS: Long = 100_000_000L

    private val COMPLETE_AMOUNT = Regex("""(?:\d{1,7}(?:\.\d{1,2})?|\.\d{1,2})""")
    private val TYPING_AMOUNT = Regex("""(?:\d{0,7}(?:\.\d{0,2})?|\.\d{0,2})""")

    fun isAmountInput(raw: String): Boolean = raw.isEmpty() || TYPING_AMOUNT.matches(raw)

    fun acceptsAmountChange(current: String, proposed: String): Boolean =
        isAmountInput(proposed) || proposed.length < current.length

    fun parsePositive(raw: String): Long {
        val text = raw.trim()
        if (!COMPLETE_AMOUNT.matches(text)) {
            throw IllegalArgumentException("Enter a positive amount with at most two decimal places")
        }
        val cents = try {
            BigDecimal(text).multiply(BigDecimal(100)).setScale(0, RoundingMode.UNNECESSARY).longValueExact()
        } catch (e: ArithmeticException) {
            throw IllegalArgumentException("Enter a positive amount with at most two decimal places")
        }
        if (cents <= 0L) {
            throw IllegalArgumentException("Amount must be greater than zero")
        }
        if (cents > MAX_CENTS) {
            throw IllegalArgumentException("Amount is too large")
        }
        return cents
    }

    fun requirePositive(amount: Double): Long {
        val cents = toCents(amount)
        if (cents <= 0L) {
            throw IllegalArgumentException("Amount must be greater than zero")
        }
        return cents
    }

    fun toCents(amount: Double): Long {
        if (!amount.isFinite()) {
            throw IllegalArgumentException("Amount must be a finite number")
        }
        val cents = try {
            BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
        } catch (e: ArithmeticException) {
            throw IllegalArgumentException("Amount is too large")
        }
        if (abs(cents) > MAX_CENTS) {
            throw IllegalArgumentException("Amount is too large")
        }
        return cents
    }

    fun fromCents(cents: Long): Double = BigDecimal.valueOf(cents, 2).toDouble()

    fun subtract(balance: Double, debit: Double): Double {
        val balanceCents = toCents(balance)
        val debitCents = requirePositive(debit)
        if (balanceCents < debitCents) {
            throw IllegalArgumentException("Insufficient funds")
        }
        return fromCents(balanceCents - debitCents)
    }

    fun sum(amounts: Iterable<Double>): Double =
        fromCents(amounts.fold(0L) { total, amount -> total + toCents(amount) })

    fun formatUsd(amount: Double): String {
        val cents = try {
            toCents(amount)
        } catch (e: IllegalArgumentException) {
            return "—"
        }
        return signed(cents, dollar = true)
    }

    fun formatPlain(cents: Long): String = signed(cents, dollar = false)

    private fun signed(cents: Long, dollar: Boolean): String {
        val body = String.format(Locale.US, "%d.%02d", abs(cents) / 100, abs(cents) % 100)
        val prefix = if (dollar) "$" else ""
        return if (cents < 0) "-$prefix$body" else "$prefix$body"
    }
}
