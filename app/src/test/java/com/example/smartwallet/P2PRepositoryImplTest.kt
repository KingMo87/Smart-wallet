package com.example.smartwallet

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.smartwallet.data.local.SmartWalletDatabase
import com.example.smartwallet.data.remote.FakeP2PApiService
import com.example.smartwallet.data.repository.P2PRepositoryImpl
import com.example.smartwallet.domain.model.TransactionStatus
import com.example.smartwallet.domain.money.Money
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
class P2PRepositoryImplTest {
    private lateinit var database: SmartWalletDatabase
    private lateinit var repository: P2PRepositoryImpl

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        database = Room.inMemoryDatabaseBuilder(context, SmartWalletDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = newRepository()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun sendMoneyCreatesTransactionAndDebitsCents() = runTest {
        repository.sendMoney("user_2", 12.0, "USD", "Coffee")
        val transactions = repository.observeTransactions().first()
        val coffee = transactions.first { it.description == "Coffee" }
        assertThat(coffee.amount).isEqualTo(12.0)
        assertThat(coffee.status).isEqualTo(TransactionStatus.COMPLETED)
        assertThat(Money.toCents(repository.currentUser.first().balance)).isEqualTo(165000L - 1200L)
    }

    @Test
    fun sendMoneyRoundsBinaryFractionsBeforeDebiting() = runTest {
        val before = Money.toCents(repository.currentUser.first().balance)
        repository.sendMoney("user_2", 0.1 + 0.2, "USD", "float")
        val after = Money.toCents(repository.currentUser.first().balance)
        assertThat(before - after).isEqualTo(30)
    }

    @Test
    fun negativeZeroAndOverdraftDoNotChangeBalance() = runTest {
        repository.awaitReady()
        val before = repository.currentUser.first().balance
        val count = repository.observeTransactions().first().size
        assertRejected { repository.sendMoney("user_2", -5.0, "USD", null) }
        assertRejected { repository.sendMoney("user_2", 0.0, "USD", null) }
        assertRejected { repository.sendMoney("user_2", Double.NaN, "USD", null) }
        assertRejected { repository.sendMoney("user_2", Double.POSITIVE_INFINITY, "USD", null) }
        assertRejected { repository.sendMoney("user_2", 2000.0, "USD", null) }
        assertRejected { repository.sendMoney(" ", 1.0, "USD", null) }
        assertRejected { repository.sendMoney("missing", 1.0, "USD", null) }
        assertThat(repository.currentUser.first().balance).isEqualTo(before)
        assertThat(repository.observeTransactions().first()).hasSize(count)
    }

    @Test
    fun requestMoneyDoesNotChangeBalance() = runTest {
        repository.requestMoney("user_2", 20.0, "USD", "IOU")
        assertThat(Money.toCents(repository.currentUser.first().balance)).isEqualTo(165000)
        val pending = repository.observeTransactions().first().filter { it.description == "IOU" }
        assertThat(pending).hasSize(1)
        assertThat(pending.first().status).isEqualTo(TransactionStatus.PENDING)
        assertThat(pending.first().fromUserId).isEqualTo("user_2")
        assertRejected { repository.requestMoney("user_2", -1.0, "USD", null) }
        assertRejected { repository.requestMoney("user_2", 0.0, "USD", null) }
    }

    @Test
    fun balanceSurvivesANewRepository() = runTest {
        repository.sendMoney("user_2", 10.0, "USD", "Persist")
        val expected = Money.toCents(repository.currentUser.first().balance)
        val reloaded = newRepository()
        reloaded.awaitReady()
        assertThat(Money.toCents(reloaded.currentUser.first().balance)).isEqualTo(expected)
    }

    @Test
    fun concurrentSendsCannotOverdraw() = runTest {
        repository.awaitReady()
        val results = coroutineScope {
            listOf(
                async { runCatching { repository.sendMoney("user_2", 1000.0, "USD", "a") } },
                async { runCatching { repository.sendMoney("user_1", 1000.0, "USD", "b") } }
            ).awaitAll()
        }
        assertThat(results.count { it.isSuccess }).isEqualTo(1)
        assertThat(Money.toCents(repository.currentUser.first().balance)).isEqualTo(165000L - 100000L)
        val notes = repository.observeTransactions().first().map { it.description }
        assertThat(notes.count { it == "a" || it == "b" }).isEqualTo(1)
    }

    private fun newRepository() = P2PRepositoryImpl(database, FakeP2PApiService(), Dispatchers.IO)

    private suspend fun assertRejected(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected rejection")
        } catch (e: IllegalArgumentException) {
            assertThat(e.message).isNotEmpty()
        }
    }
}
