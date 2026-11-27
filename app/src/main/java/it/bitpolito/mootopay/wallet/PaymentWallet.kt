package it.bitpolito.mootopay.wallet

import it.bitpolito.mootopay.bip321.PaymentTarget
import kotlinx.coroutines.flow.StateFlow

data class Receipt(val addresses: List<String>, val amountSats: Long) {
    fun matches(address: String, requestedAmountSats: ULong?): Boolean =
        amountSats > 0 && addresses.distinct().singleOrNull()?.equals(address, ignoreCase = true) == true &&
            (requestedAmountSats == null || amountSats.toULong() == requestedAmountSats)
}

data class PendingPayment(val address: String, val amountSats: ULong)

sealed interface SendOutcome {
    data class Sent(val amountSats: ULong) : SendOutcome
    data class Pending(val payment: PendingPayment) : SendOutcome
    data object Failed : SendOutcome
}

data class BalanceSummary(
    val spendableSats: ULong = 0uL,
    val pendingInRoundSats: ULong = 0uL,
    val pendingBoardSats: ULong = 0uL,
    val pendingLightningSendSats: ULong = 0uL,
    val claimableLightningReceiveSats: ULong = 0uL,
    val pendingExitSats: ULong = 0uL,
) {
    val totalPendingSats: ULong
        get() = pendingInRoundSats + pendingBoardSats + pendingLightningSendSats +
            claimableLightningReceiveSats + pendingExitSats
}

data class VtxoItem(
    val id: String,
    val amountSats: ULong,
    val expiryHeight: UInt,
    val kind: String,
    val stateLabel: String,
    val isSpendable: Boolean,
    val needsRefresh: Boolean,
)

data class VtxoHealth(
    val spendableCount: Int = 0,
    val refreshNeededCount: Int = 0,
    val nextRefreshHeight: UInt? = null,
    val firstExpiryHeight: UInt? = null,
)

data class ServerInfo(
    val walletFingerprint: String,
    val serverPubkey: String,
    val roundIntervalSecs: ULong,
    val vtxoLifetimeBlocks: UInt,
    val vtxoExitDeltaBlocks: UInt,
)

data class LightningInvoiceInfo(
    val invoice: String,
    val paymentHash: String,
    val amountSats: ULong,
    val feeSats: ULong,
)

interface PayWallet {
    val paymentDataStale: StateFlow<Boolean>
    val pendingPayment: StateFlow<PendingPayment?>
    fun isValidSignetAddress(address: String): Boolean
    suspend fun estimateFee(address: String, amountSats: ULong): ULong
    suspend fun sendArkoor(address: String, amountSats: ULong): SendOutcome
    suspend fun checkPendingPayment(): SendOutcome?

    suspend fun estimateTargetFee(target: PaymentTarget, amountSats: ULong): ULong =
        when (target.rail) {
            PaymentTarget.Rail.ARK -> estimateFee(target.destination, amountSats)
            else -> throw UnsupportedOperationException("Rail not supported by this wallet")
        }

    suspend fun sendPayment(target: PaymentTarget, amountSats: ULong): SendOutcome =
        when (target.rail) {
            PaymentTarget.Rail.ARK -> sendArkoor(target.destination, amountSats)
            else -> throw UnsupportedOperationException("Rail not supported by this wallet")
        }
}

interface ReceiveWallet {
    val receipts: StateFlow<List<Receipt>>
    suspend fun newAddress(): String
    suspend fun sync()

    suspend fun createLightningInvoice(amountSats: ULong, description: String?): LightningInvoiceInfo =
        throw UnsupportedOperationException("Lightning receive not supported")

    suspend fun checkLightningReceiveClaimed(paymentHash: String): Long? = null
}
