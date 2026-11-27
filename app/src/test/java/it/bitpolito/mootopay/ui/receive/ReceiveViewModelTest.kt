package it.bitpolito.mootopay.ui.receive

import it.bitpolito.mootopay.wallet.LightningInvoiceInfo
import it.bitpolito.mootopay.wallet.Receipt
import it.bitpolito.mootopay.wallet.ReceiveWallet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReceiveViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val address = "tark1testdestination"

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun onlyMatchingReceiptCompletesRequest() = runTest(dispatcher) {
        val wallet = object : ReceiveWallet {
            override val receipts = MutableStateFlow<List<Receipt>>(emptyList())
            override suspend fun newAddress() = address
            override suspend fun sync() = Unit
        }
        val vm = ReceiveViewModel(wallet)
        vm.arm(1000uL, null)
        runCurrent()
        wallet.receipts.value = listOf(Receipt(listOf(address), 500), Receipt(listOf("tark1other"), 1000))
        runCurrent()
        assertTrue(vm.state.value is ReceiveViewModel.State.Active)
        wallet.receipts.value = listOf(Receipt(listOf(address), 1000))
        runCurrent()
        assertEquals(ReceiveViewModel.State.Received(1000), vm.state.value)
    }

    @Test
    fun lightningInvoiceCompletesWhenClaimed() = runTest(dispatcher) {
        var claimedSats: Long? = null
        val wallet = object : ReceiveWallet {
            override val receipts = MutableStateFlow<List<Receipt>>(emptyList())
            override suspend fun newAddress() = address
            override suspend fun sync() = Unit
            override suspend fun createLightningInvoice(amountSats: ULong, description: String?) =
                LightningInvoiceInfo("lntbs25u1ptest", "hash123", amountSats, 10uL)
            override suspend fun checkLightningReceiveClaimed(paymentHash: String): Long? =
                if (paymentHash == "hash123") claimedSats else null
        }
        val vm = ReceiveViewModel(wallet)
        vm.createLightning(2_500uL, "Espresso")
        runCurrent()
        assertTrue(vm.state.value is ReceiveViewModel.State.Lightning)
        claimedSats = 2_500L
        advanceTimeBy(2_100)
        runCurrent()
        assertEquals(ReceiveViewModel.State.Received(2_500L), vm.state.value)
    }
}
