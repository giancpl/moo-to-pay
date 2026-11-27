package it.bitpolito.mootopay.ui.pay

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.bitpolito.mootopay.bip321.Bip321
import it.bitpolito.mootopay.bip321.PaymentInputParser
import it.bitpolito.mootopay.bip321.PaymentTarget
import it.bitpolito.mootopay.wallet.PayWallet
import it.bitpolito.mootopay.wallet.PendingPayment
import it.bitpolito.mootopay.wallet.SendOutcome
import it.bitpolito.mootopay.wallet.WalletRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PayViewModel(private val wallet: PayWallet = WalletRepository) : ViewModel() {

    sealed interface State {
        data object Scanning : State
        data object ManualEntry : State
        data class Confirming(
            val target: PaymentTarget,
            val amountSats: ULong,
            val feeSats: ULong,
        ) : State
        data object Sending : State
        data class Sent(val amountSats: ULong) : State
        data class Pending(val payment: PendingPayment, val checking: Boolean = false) : State
        data class Error(val message: String) : State
    }

    private val _state = MutableStateFlow(idleState())
    val state = _state.asStateFlow()
    private val _readHint = MutableStateFlow<String?>(null)
    val readHint = _readHint.asStateFlow()
    private val _manualError = MutableStateFlow<String?>(null)
    val manualError = _manualError.asStateFlow()
    private val _prefilledInput = MutableStateFlow<String?>(null)
    val prefilledInput = _prefilledInput.asStateFlow()
    private val _estimating = MutableStateFlow(false)
    val estimating = _estimating.asStateFlow()
    val paymentDataStale = wallet.paymentDataStale

    fun onUriRead(uri: String) {
        if (_state.value != State.Scanning || _estimating.value) return
        wallet.pendingPayment.value?.let {
            _state.value = State.Pending(it)
            return
        }
        val parsed = try {
            PaymentInputParser.parse(uri, fallbackAmountSats = null)
        } catch (e: Bip321.InvalidUriException) {
            _readHint.value = e.message ?: "Invalid payment request"
            return
        } catch (_: Exception) {
            _readHint.value = "Could not validate the payment request"
            return
        }

        if (parsed.rail == PaymentTarget.Rail.ARK && !wallet.isValidSignetAddress(parsed.destination)) {
            _readHint.value = "Use a valid Signet Ark address"
            return
        }

        // If scanned target has no embedded amount (e.g. static address or amountless BOLT11/LN address),
        // seamlessly transition to ManualEntry with destination pre-filled so user enters integer sats!
        val amount = parsed.amountSats
        if (amount == null) {
            _readHint.value = null
            _manualError.value = null
            _prefilledInput.value = parsed.destination
            _state.value = State.ManualEntry
            return
        }

        if (amount !in 1uL..Bip321.MAX_MONEY_SATS) {
            _readHint.value = "Enter a valid payment amount"
            return
        }

        estimateAndConfirm(State.Scanning, parsed, amount)
    }

    fun onManualSubmit(input: String, amountSats: ULong?) {
        if (_state.value != State.ManualEntry || _estimating.value) return
        wallet.pendingPayment.value?.let {
            _state.value = State.Pending(it)
            return
        }
        val parsed = try {
            PaymentInputParser.parse(input, fallbackAmountSats = amountSats)
        } catch (e: Bip321.InvalidUriException) {
            _manualError.value = e.message ?: "Invalid payment request"
            return
        } catch (_: Exception) {
            _manualError.value = "Could not validate the payment request"
            return
        }

        if (parsed.rail == PaymentTarget.Rail.ARK && !wallet.isValidSignetAddress(parsed.destination)) {
            _manualError.value = "Use a valid Signet Ark address"
            return
        }
        val amount = parsed.amountSats
        if (amount == null || amount !in 1uL..Bip321.MAX_MONEY_SATS) {
            _manualError.value = "Enter a valid payment amount"
            return
        }

        estimateAndConfirm(State.ManualEntry, parsed, amount)
    }

    private fun estimateAndConfirm(source: State, target: PaymentTarget, amountSats: ULong) {
        _estimating.value = true
        viewModelScope.launch {
            try {
                val fee = wallet.estimateTargetFee(target, amountSats)
                if (_state.value == source) {
                    _state.value = State.Confirming(target, amountSats, fee)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Bip321.InvalidUriException) {
                if (_state.value == source) showInputError(source, e.message ?: "Invalid payment request")
            } catch (_: Exception) {
                if (_state.value == source) {
                    val currentBalance = (wallet as? WalletRepository)?.balanceSats?.value
                    val msg = if (currentBalance != null && currentBalance < amountSats) {
                        "Insufficient balance for this payment"
                    } else {
                        "Could not estimate the fee. Check your balance and connection."
                    }
                    showInputError(source, msg)
                }
            } finally {
                _estimating.value = false
            }
        }
    }

    fun onReadError(message: String) {
        if (_state.value == State.Scanning && !_estimating.value) _readHint.value = message
    }

    private fun showInputError(source: State, message: String) {
        if (source == State.ManualEntry) _manualError.value = message else _readHint.value = message
    }

    fun openManualEntry(prefill: String? = null) {
        if (_state.value != State.Scanning || _estimating.value) return
        _manualError.value = null
        _prefilledInput.value = prefill
        _state.value = State.ManualEntry
    }

    fun backToScanning() {
        if (_state.value == State.ManualEntry && !_estimating.value) {
            _prefilledInput.value = null
            goIdle()
        }
    }

    fun confirm() {
        val confirming = _state.value as? State.Confirming ?: return
        _state.value = State.Sending
        viewModelScope.launch {
            try {
                showOutcome(wallet.sendPayment(confirming.target, confirming.amountSats))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val pending = wallet.pendingPayment.value
                if (pending != null) {
                    _state.value = State.Pending(pending)
                } else {
                    _state.value = State.Error("Could not complete the payment. Check your balance and connection.")
                }
            }
        }
    }

    fun checkPending() {
        val pending = _state.value as? State.Pending ?: return
        if (pending.checking) return
        _state.value = pending.copy(checking = true)
        viewModelScope.launch {
            try {
                val outcome = wallet.checkPendingPayment()
                if (outcome != null) showOutcome(outcome) else goIdle()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = pending
            }
        }
    }

    fun cancel() {
        if (_state.value is State.Confirming) goIdle()
    }

    fun retry() {
        if (_state.value is State.Error) goIdle()
    }

    private fun showOutcome(outcome: SendOutcome) {
        _state.value = when (outcome) {
            is SendOutcome.Sent -> State.Sent(outcome.amountSats)
            is SendOutcome.Pending -> State.Pending(outcome.payment)
            SendOutcome.Failed -> State.Error("Bark reported that the payment did not complete.")
        }
    }

    private fun goIdle() {
        _readHint.value = null
        _state.value = idleState()
    }

    private fun idleState(): State =
        wallet.pendingPayment.value?.let { State.Pending(it) } ?: State.Scanning
}
