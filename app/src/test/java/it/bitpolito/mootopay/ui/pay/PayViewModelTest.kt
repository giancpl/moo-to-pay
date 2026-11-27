package it.bitpolito.mootopay.ui.pay

import it.bitpolito.mootopay.bip321.PaymentTarget
import it.bitpolito.mootopay.wallet.PayWallet
import it.bitpolito.mootopay.wallet.PendingPayment
import it.bitpolito.mootopay.wallet.SendOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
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
class PayViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val wallet = FakeWallet()
    private val address = "tark1testdestination"
    private val uri = "bitcoin:?tark=$address&amount=0.0001"

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun scannedRequestRequiresConfirmationAndGuardsRepeatedCallbacks() = runTest(dispatcher) {
        val vm = PayViewModel(wallet)
        vm.onUriRead(uri)
        vm.onUriRead(uri)
        runCurrent()
        assertTrue(vm.state.value is PayViewModel.State.Confirming)
        assertEquals(1, wallet.feeCalls)
        assertEquals(0, wallet.sends)
        vm.confirm()
        vm.confirm()
        runCurrent()
        assertEquals(1, wallet.sends)
        assertEquals(PayViewModel.State.Sent(10_000uL), vm.state.value)
        assertTrue(vm.paymentDataStale.value)
    }

    @Test
    fun scannedLightningInvoiceRequiresConfirmation() = runTest(dispatcher) {
        val vm = PayViewModel(wallet)
        vm.onUriRead("lntbs50u1p9x8gf2tvdw")
        runCurrent()
        val confirming = vm.state.value as PayViewModel.State.Confirming
        assertEquals(PaymentTarget.Rail.LIGHTNING_INVOICE, confirming.target.rail)
        assertEquals(5_000uL, confirming.amountSats)
        assertEquals(0, wallet.sends)
        vm.confirm()
        runCurrent()
        assertEquals(1, wallet.sends)
        assertEquals(PayViewModel.State.Sent(5_000uL), vm.state.value)
    }

    @Test
    fun scannedAmountlessAddressOpensPrefilledManualEntry() = runTest(dispatcher) {
        val vm = PayViewModel(wallet)
        vm.onUriRead(address)
        runCurrent()
        assertEquals(PayViewModel.State.ManualEntry, vm.state.value)
        assertEquals(address, vm.prefilledInput.value)
    }

    @Test
    fun manualRequestCanBeCanceledBeforeSending() = runTest(dispatcher) {
        val vm = PayViewModel(wallet)
        vm.openManualEntry()
        vm.onManualSubmit(address, 10_000uL)
        runCurrent()
        assertTrue(vm.state.value is PayViewModel.State.Confirming)
        vm.cancel()
        vm.confirm()
        runCurrent()
        assertEquals(0, wallet.sends)
    }

    @Test
    fun rejectsZeroAndNonSignetBeforeEstimating() = runTest(dispatcher) {
        val vm = PayViewModel(wallet)
        vm.onUriRead("bitcoin:?ark=ark1testdestination&amount=1")
        vm.onUriRead("bitcoin:?tark=$address&amount=0")
        runCurrent()
        assertEquals(0, wallet.feeCalls)
        assertEquals(PayViewModel.State.Scanning, vm.state.value)
    }

    @Test
    fun uncertainPaymentRequiresStatusCheckBeforeRetry() = runTest(dispatcher) {
        val pending = PendingPayment(address, 10_000uL)
        wallet.pendingPayment.value = pending
        val vm = PayViewModel(wallet)
        vm.retry()
        vm.onUriRead(uri)
        assertEquals(PayViewModel.State.Pending(pending), vm.state.value)
        vm.checkPending()
        runCurrent()
        assertTrue(vm.state.value is PayViewModel.State.Error)
        assertEquals(0, wallet.sends)
    }

    private class FakeWallet : PayWallet {
        override val paymentDataStale = MutableStateFlow(false)
        override val pendingPayment = MutableStateFlow<PendingPayment?>(null)
        var feeCalls = 0
        var sends = 0
        override fun isValidSignetAddress(address: String) = address.startsWith("tark1")
        override suspend fun estimateFee(address: String, amountSats: ULong): ULong {
            feeCalls++
            return 25uL
        }
        override suspend fun estimateTargetFee(target: PaymentTarget, amountSats: ULong): ULong {
            feeCalls++
            return 25uL
        }
        override suspend fun sendArkoor(address: String, amountSats: ULong): SendOutcome {
            sends++
            paymentDataStale.value = true
            return SendOutcome.Sent(amountSats)
        }
        override suspend fun sendPayment(target: PaymentTarget, amountSats: ULong): SendOutcome {
            sends++
            paymentDataStale.value = true
            return SendOutcome.Sent(amountSats)
        }
        override suspend fun checkPendingPayment(): SendOutcome {
            pendingPayment.value = null
            return SendOutcome.Failed
        }
    }
}
