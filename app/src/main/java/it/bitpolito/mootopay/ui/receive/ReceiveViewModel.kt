package it.bitpolito.mootopay.ui.receive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.bitpolito.mootopay.bip321.Bip321
import it.bitpolito.mootopay.wallet.ReceiveWallet
import it.bitpolito.mootopay.wallet.WalletRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReceiveViewModel(private val wallet: ReceiveWallet = WalletRepository) : ViewModel() {

    sealed interface State {
        data object Editing : State
        data object Generating : State
        data class Active(val uri: String, val amountSats: ULong, val label: String?) : State
        data class Address(val uri: String, val address: String, val amountSats: ULong?, val label: String?) : State
        data class Lightning(
            val invoice: String,
            val paymentHash: String,
            val amountSats: ULong,
            val feeSats: ULong,
            val description: String?,
        ) : State
        data class Received(val amountSats: Long) : State
        data class Error(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Editing)
    val state = _state.asStateFlow()

    private var watchJob: Job? = null
    private var pulseJob: Job? = null

    fun arm(amountSats: ULong, label: String?) = generateArk(amountSats, label, tap = true)

    fun showAddress(amountSats: ULong?, label: String?) = generateArk(amountSats, label, tap = false)

    fun createLightning(amountSats: ULong, description: String?) {
        if (_state.value != State.Editing) return
        _state.value = State.Generating
        viewModelScope.launch {
            try {
                val info = wallet.createLightningInvoice(amountSats, description)
                _state.value = State.Lightning(
                    invoice = info.invoice,
                    paymentHash = info.paymentHash,
                    amountSats = info.amountSats,
                    feeSats = info.feeSats,
                    description = description
                )
                watchLightningIncoming(info.paymentHash, info.amountSats)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = State.Error("Could not create a Lightning invoice. Check connection and try again.")
            }
        }
    }

    private fun generateArk(amountSats: ULong?, label: String?, tap: Boolean) {
        if (_state.value != State.Editing) return
        _state.value = State.Generating
        viewModelScope.launch {
            try {
                val address = wallet.newAddress()
                val uri = Bip321.build(address, amountSats, label)
                _state.value = if (tap) {
                    State.Active(uri, checkNotNull(amountSats), label)
                } else {
                    State.Address(uri, address, amountSats, label)
                }
                watchArkIncoming(address, amountSats)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = State.Error("Could not create a payment request. Check your wallet and try again.")
            }
        }
    }

    fun backToEditing() {
        watchJob?.cancel()
        pulseJob?.cancel()
        _state.value = State.Editing
    }

    private fun watchArkIncoming(address: String, amountSats: ULong?) {
        pulseJob = viewModelScope.launch {
            while (true) {
                try {
                    wallet.sync()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Retry on next pulse.
                }
                delay(2_000)
            }
        }
        watchJob = viewModelScope.launch {
            val receipts = wallet.receipts.first { list -> list.any { it.matches(address, amountSats) } }
            val receipt = receipts.first { it.matches(address, amountSats) }
            pulseJob?.cancel()
            _state.value = State.Received(receipt.amountSats)
        }
    }

    private fun watchLightningIncoming(paymentHash: String, fallbackAmountSats: ULong) {
        watchJob = viewModelScope.launch {
            while (true) {
                val claimedSats = try {
                    wallet.checkLightningReceiveClaimed(paymentHash)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (claimedSats != null) {
                    val effective = if (claimedSats > 0) claimedSats else fallbackAmountSats.toLong()
                    _state.value = State.Received(effective)
                    return@launch
                }
                delay(2_000)
            }
        }
    }
}
