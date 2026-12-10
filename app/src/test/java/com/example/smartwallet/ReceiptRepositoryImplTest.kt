package com.example.smartwallet

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.smartwallet.data.local.SmartWalletDatabase
import com.example.smartwallet.data.repository.ReceiptRepositoryImpl
import com.example.smartwallet.domain.model.Receipt
import com.example.smartwallet.domain.money.Money
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = Application::class)
class ReceiptRepositoryImplTest {
    private lateinit var database: SmartWalletDatabase
    private lateinit var repository: ReceiptRepositoryImpl

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        database = Room.inMemoryDatabaseBuilder(context, SmartWalletDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ReceiptRepositoryImpl(database.receiptDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertAndRetrieveReceipt() = runTest {
        val saved = repository.upsert(sample("Test Store", 10.0))
        val stored = repository.observeReceipts().first().first { it.merchantName == "Test Store" }
        assertThat(stored.merchantName).isEqualTo("Test Store")
        assertThat(Money.toCents(stored.amount)).isEqualTo(1000)
        assertThat(saved.id).isGreaterThan(0)
    }

    @Test
    fun roundsReceiptAmountToCents() = runTest {
        val saved = repository.upsert(sample("Market", 10.126))
        assertThat(Money.toCents(saved.amount)).isEqualTo(1013)
    }

    @Test
    fun rejectsBlankMerchantAndNonPositiveAmount() = runTest {
        assertRejected { repository.upsert(sample("   ", 4.0)) }
        assertRejected { repository.upsert(sample("Shop", 0.0)) }
        assertRejected { repository.upsert(sample("Shop", -2.5)) }
        assertRejected { repository.upsert(sample("Shop", Double.NaN)) }
        val names = repository.observeReceipts().first().map { it.merchantName }
        assertThat(names).doesNotContain("Shop")
    }

    @Test
    fun searchTreatsLikeWildcardsAsLiterals() = runTest {
        repository.upsert(sample("100% Juice", 3.0))
        repository.upsert(sample("A_B Market", 4.0))
        repository.upsert(sample("Plain Grocery", 5.0))
        assertThat(repository.search("%").map { it.merchantName }).containsExactly("100% Juice")
        assertThat(repository.search("_").map { it.merchantName }).containsExactly("A_B Market")
        assertThat(repository.search("100%").map { it.merchantName }).containsExactly("100% Juice")
        assertThat(repository.search("Juice").map { it.merchantName }).containsExactly("100% Juice")
        assertThat(repository.search("Grocery").map { it.merchantName }).contains("Plain Grocery")
    }

    private fun sample(merchant: String, amount: Double) = Receipt(
        merchantName = merchant,
        date = System.currentTimeMillis(),
        amount = amount,
        currency = "USD",
        category = "General",
        paymentMethod = "Card",
        imageUri = null,
        notes = null,
        createdAt = System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis()
    )

    private suspend fun assertRejected(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected rejection")
        } catch (e: IllegalArgumentException) {
            assertThat(e.message).isNotEmpty()
        }
    }
}
