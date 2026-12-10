package com.example.smartwallet

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.smartwallet.core.SmartWalletTheme
import com.example.smartwallet.domain.model.Receipt
import com.example.smartwallet.domain.model.Transaction
import com.example.smartwallet.domain.model.TransactionStatus
import com.example.smartwallet.domain.model.User
import com.example.smartwallet.domain.repository.P2PRepository
import com.example.smartwallet.domain.repository.ReceiptRepository
import com.example.smartwallet.domain.usecase.GetContactsUseCase
import com.example.smartwallet.domain.usecase.GetReceiptUseCase
import com.example.smartwallet.domain.usecase.GetReceiptsUseCase
import com.example.smartwallet.domain.usecase.ObserveCurrentUserUseCase
import com.example.smartwallet.domain.usecase.ObserveTransactionsUseCase
import com.example.smartwallet.domain.usecase.RequestMoneyUseCase
import com.example.smartwallet.domain.usecase.SaveReceiptUseCase
import com.example.smartwallet.domain.usecase.SearchReceiptsUseCase
import com.example.smartwallet.domain.usecase.SendMoneyUseCase
import com.example.smartwallet.presentation.home.HomeScreen
import com.example.smartwallet.presentation.home.HomeViewModel
import com.example.smartwallet.presentation.p2p.P2PHomeScreen
import com.example.smartwallet.presentation.p2p.P2PHomeViewModel
import com.example.smartwallet.presentation.receipts.ReceiptDetailScreen
import com.example.smartwallet.presentation.receipts.ReceiptDetailViewModel
import com.example.smartwallet.presentation.receipts.ReceiptFormScreen
import com.example.smartwallet.presentation.receipts.ReceiptFormViewModel
import com.example.smartwallet.presentation.receipts.ReceiptListScreen
import com.example.smartwallet.presentation.receipts.ReceiptListViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h914dp-480dpi")
class ScreenPreviewTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val now = System.currentTimeMillis()
    private val user = User("user_0", "You", "+1 555 000 0000", null, 1650.0)
    private val contacts = listOf(
        User("user_1", "Avery Chen", "+1 555 100 1000", null, 1250.0),
        User("user_2", "Jordan Lee", "+1 555 200 1000", null, 800.0),
        User("user_3", "Priya Patel", "+1 555 300 1000", null, 450.0)
    )
    private val receipts = listOf(
        sampleReceipt(1, "Whole Foods", 82.45, "Groceries", now),
        sampleReceipt(2, "Uber", 23.10, "Transport", now - 86_400_000L)
    )
    private val transactions = listOf(
        Transaction(1, "user_0", "user_2", 35.0, "USD", TransactionStatus.COMPLETED, now - 3_600_000, "Lunch split"),
        Transaction(2, "user_3", "user_0", 58.0, "USD", TransactionStatus.PENDING, now - 7_200_000, "Utilities")
    )

    @Test
    fun homeShowsBalanceSpendingAndTransactions() {
        show {
            HomeScreen(
                onViewReceipts = {},
                onAddReceipt = {},
                onSendMoney = {},
                onRequestMoney = {},
                viewModel = HomeViewModel(
                    GetReceiptsUseCase(receiptRepository()),
                    ObserveCurrentUserUseCase(p2pRepository()),
                    ObserveTransactionsUseCase(p2pRepository())
                )
            )
        }
        compose.onNodeWithText("Wallet Balance").assertIsDisplayed()
        compose.onNodeWithText("$1650.00").assertIsDisplayed()
        compose.onNodeWithText("$105.55").assertIsDisplayed()
        compose.onNodeWithText("Groceries").assertIsDisplayed()
        compose.onNodeWithText("Lunch split").assertIsDisplayed()
        compose.onNodeWithText("Sent · COMPLETED").assertIsDisplayed()
        save("home")
    }

    @Test
    fun receiptListShowsSavedReceipts() {
        show {
            ReceiptListScreen(
                viewModel = ReceiptListViewModel(
                    GetReceiptsUseCase(receiptRepository()),
                    SearchReceiptsUseCase(receiptRepository())
                ),
                onAddReceipt = {},
                onReceiptSelected = {}
            )
        }
        compose.onNodeWithText("Whole Foods").assertIsDisplayed()
        compose.onNodeWithText("Uber").assertIsDisplayed()
        save("receipts")
    }

    @Test
    fun emptyReceiptIsRejected() {
        show {
            ReceiptFormScreen(
                receiptId = null,
                onDone = {},
                viewModel = ReceiptFormViewModel(
                    GetReceiptUseCase(receiptRepository()),
                    SaveReceiptUseCase(receiptRepository())
                )
            )
        }
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Merchant name is required").assertIsDisplayed()
        save("receipt-validation")
    }

    @Test
    fun receiptDetailShowsAmountAndActions() {
        show {
            ReceiptDetailScreen(
                receiptId = 1,
                onBack = {},
                onEdit = {},
                viewModel = ReceiptDetailViewModel(
                    GetReceiptUseCase(receiptRepository()),
                    com.example.smartwallet.domain.usecase.DeleteReceiptUseCase(receiptRepository())
                )
            )
        }
        compose.onNodeWithText("Whole Foods").assertIsDisplayed()
        compose.onNodeWithText("Amount: $82.45").assertIsDisplayed()
        compose.onNodeWithText("Delete").assertIsDisplayed()
        save("receipt-detail")
    }

    @Test
    fun sendTabBlocksAmountAboveBalance() {
        show {
            P2PHomeScreen(onBack = {}, initialTab = 0, viewModel = p2pViewModel())
        }
        compose.onNodeWithText("Jordan Lee").performClick()
        compose.onNodeWithText("Amount").performTextInput("2000")
        compose.onNodeWithText("Insufficient funds").assertIsDisplayed()
        compose.onNodeWithText("To Jordan Lee").assertIsDisplayed()
        save("p2p-send")
    }

    @Test
    fun requestTabListsContacts() {
        show {
            P2PHomeScreen(onBack = {}, initialTab = 1, viewModel = p2pViewModel())
        }
        compose.onNodeWithText("Avery Chen").assertIsDisplayed()
        compose.onNodeWithText("Priya Patel").assertIsDisplayed()
        save("p2p-request")
    }

    @Test
    fun historyTabShowsDirection() {
        show {
            P2PHomeScreen(onBack = {}, initialTab = 2, viewModel = p2pViewModel())
        }
        compose.onNodeWithText("Sent · $35.00").assertIsDisplayed()
        compose.onNodeWithText("Requested · $58.00").assertIsDisplayed()
        save("p2p-history")
    }

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            SmartWalletTheme(darkTheme = false) { content() }
        }
        compose.waitForIdle()
    }

    private fun save(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val width = view.width.takeIf { it > 0 } ?: 1080
        val height = view.height.takeIf { it > 0 } ?: 2400
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val dir = File(System.getProperty("user.dir"), "build/screenshots")
        dir.mkdirs()
        FileOutputStream(File(dir, "$name.png")).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun p2pViewModel() = P2PHomeViewModel(
        ObserveCurrentUserUseCase(p2pRepository()),
        ObserveTransactionsUseCase(p2pRepository()),
        GetContactsUseCase(p2pRepository()),
        SendMoneyUseCase(p2pRepository()),
        RequestMoneyUseCase(p2pRepository())
    )

    private fun receiptRepository() = object : ReceiptRepository {
        override fun observeReceipts(): Flow<List<Receipt>> = MutableStateFlow(receipts)
        override suspend fun getReceipt(id: Long): Receipt? = receipts.firstOrNull { it.id == id }
        override suspend fun upsert(receipt: Receipt): Receipt = receipt
        override suspend fun delete(receipt: Receipt) {}
        override suspend fun search(query: String): List<Receipt> =
            receipts.filter {
                it.merchantName.contains(query, ignoreCase = true) ||
                    (it.notes?.contains(query, ignoreCase = true) == true)
            }
    }

    private fun p2pRepository() = object : P2PRepository {
        override val currentUser = MutableStateFlow(user)
        override fun observeTransactions(): Flow<List<Transaction>> = MutableStateFlow(transactions)
        override suspend fun refreshTransactions() {}
        override suspend fun sendMoney(toUserId: String, amount: Double, currency: String, note: String?) {}
        override suspend fun requestMoney(fromUserId: String, amount: Double, currency: String, note: String?) {}
        override suspend fun getContacts(): List<User> = contacts
    }

    private fun sampleReceipt(id: Long, merchant: String, amount: Double, category: String, date: Long) = Receipt(
        id = id,
        merchantName = merchant,
        date = date,
        amount = amount,
        currency = "USD",
        category = category,
        paymentMethod = "Card",
        imageUri = null,
        notes = null,
        createdAt = date,
        updatedAt = date
    )
}
