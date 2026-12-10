package com.example.smartwallet

import com.example.smartwallet.domain.model.Transaction
import com.example.smartwallet.domain.model.TransactionStatus
import com.example.smartwallet.domain.model.directionLabel
import com.example.smartwallet.domain.money.Money
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.fail
import org.junit.Test

class MoneyTest {
    @Test
    fun parsesPositiveAmountsToCents() {
        assertThat(Money.parsePositive("10")).isEqualTo(1000)
        assertThat(Money.parsePositive("10.5")).isEqualTo(1050)
        assertThat(Money.parsePositive("10.50")).isEqualTo(1050)
        assertThat(Money.parsePositive("0.50")).isEqualTo(50)
        assertThat(Money.parsePositive("0.01")).isEqualTo(1)
        assertThat(Money.parsePositive(".5")).isEqualTo(50)
        assertThat(Money.parsePositive(" 12.30 ")).isEqualTo(1230)
    }

    @Test
    fun rejectsEmptyNegativeAndNonFiniteText() {
        assertRejected("")
        assertRejected("   ")
        assertRejected("0")
        assertRejected("0.00")
        assertRejected("-1")
        assertRejected("-0.01")
        assertRejected("NaN")
        assertRejected("Infinity")
        assertRejected("1.234")
        assertRejected("abc")
        assertRejected("10.")
    }

    @Test
    fun rejectsAmountsAboveOneMillion() {
        assertRejected("1000000.01")
        assertRejected("9999999")
    }

    @Test
    fun typingAllowsCentsButNotAThirdDecimal() {
        assertThat(Money.acceptsAmountChange("", "0")).isTrue()
        assertThat(Money.acceptsAmountChange("0", "0.")).isTrue()
        assertThat(Money.acceptsAmountChange("0.", "0.50")).isTrue()
        assertThat(Money.acceptsAmountChange("0.50", "0.505")).isFalse()
        assertThat(Money.acceptsAmountChange("-5.00", "-5.0")).isTrue()
    }

    @Test
    fun roundsBinaryFractionsToCents() {
        assertThat(Money.toCents(10.10)).isEqualTo(1010)
        assertThat(Money.toCents(0.1)).isEqualTo(10)
        assertThat(Money.toCents(0.2)).isEqualTo(20)
        assertThat(Money.toCents(Money.sum(listOf(0.1, 0.2)))).isEqualTo(30)
        assertThat(Money.toCents(Money.subtract(10.10, 10.00))).isEqualTo(10)
    }

    @Test
    fun centValuesRoundTrip() {
        for (cents in 0L..20_000L) {
            assertThat(Money.toCents(Money.fromCents(cents))).isEqualTo(cents)
        }
        assertThat(Money.toCents(Money.fromCents(165_000))).isEqualTo(165_000)
    }

    @Test
    fun subtractRejectsInsufficientZeroAndNegative() {
        try {
            Money.subtract(20.0, 20.01)
            fail("Expected insufficient funds")
        } catch (e: IllegalArgumentException) {
            assertThat(e.message).isEqualTo("Insufficient funds")
        }
        assertRejectedAmount { Money.requirePositive(0.0) }
        assertRejectedAmount { Money.requirePositive(-5.0) }
        assertRejectedAmount { Money.requirePositive(Double.NaN) }
        assertRejectedAmount { Money.requirePositive(Double.POSITIVE_INFINITY) }
    }

    @Test
    fun formatsUsdWithALeadingMinus() {
        assertThat(Money.formatUsd(1650.0)).isEqualTo("$1650.00")
        assertThat(Money.formatUsd(-1.2)).isEqualTo("-$1.20")
        assertThat(Money.formatPlain(50)).isEqualTo("0.50")
        val total = Money.sum(listOf(600_000.0, 600_000.0))
        assertThat(Money.toCents(total)).isEqualTo(120_000_000L)
        assertThat(Money.formatUsd(total)).isEqualTo("$1200000.00")
    }

    @Test
    fun directionLabelUsesTheCurrentUser() {
        val sent = sample(from = "user_0", to = "user_2")
        val received = sample(from = "user_3", to = "user_0")
        assertThat(sent.directionLabel("user_0")).isEqualTo("Sent")
        assertThat(received.directionLabel("user_0")).isEqualTo("Received")
        assertThat(sent.directionLabel(null)).isEqualTo("Transfer")
        val requested = received.copy(status = TransactionStatus.PENDING)
        assertThat(requested.directionLabel("user_0")).isEqualTo("Requested")
    }

    private fun sample(from: String, to: String) = Transaction(
        id = 1,
        fromUserId = from,
        toUserId = to,
        amount = 1.0,
        currency = "USD",
        status = TransactionStatus.COMPLETED,
        createdAt = 0,
        description = null
    )

    private fun assertRejected(raw: String) {
        try {
            Money.parsePositive(raw)
            fail("Expected rejection for [$raw]")
        } catch (e: IllegalArgumentException) {
            assertThat(e.message).isNotEmpty()
        }
    }

    private fun assertRejectedAmount(block: () -> Unit) {
        try {
            block()
            fail("Expected rejection")
        } catch (e: IllegalArgumentException) {
            assertThat(e.message).isNotEmpty()
        }
    }
}
