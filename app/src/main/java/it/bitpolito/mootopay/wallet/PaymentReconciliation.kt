package it.bitpolito.mootopay.wallet

internal data class OutgoingMovement(
    val id: UInt,
    val destinations: List<String>,
    val intendedBalanceSats: Long,
    val effectiveBalanceSats: Long,
    val feeSats: ULong,
    val status: String
)

internal fun reconcilePendingPayment(
    payment: PendingPayment,
    seenMovementIds: Set<UInt>,
    movements: List<OutgoingMovement>
): SendOutcome {
    val candidates = movements.filter {
        it.id !in seenMovementIds &&
            it.destinations.singleOrNull()?.equals(payment.address, ignoreCase = true) == true
    }
    val movement = candidates.singleOrNull() ?: return SendOutcome.Pending(payment)
    val intendedMatch = movement.intendedBalanceSats == -payment.amountSats.toLong()
    val debit = if (movement.effectiveBalanceSats < 0) {
        (-(movement.effectiveBalanceSats + 1)).toULong() + 1uL
    } else {
        0uL
    }
    return when (movement.status.lowercase()) {
        "successful" -> if (debit >= movement.feeSats && debit - movement.feeSats == payment.amountSats) {
            SendOutcome.Sent(payment.amountSats)
        } else {
            SendOutcome.Pending(payment)
        }
        "failed", "canceled" -> if (intendedMatch && movement.effectiveBalanceSats == 0L) {
            SendOutcome.Failed
        } else {
            SendOutcome.Pending(payment)
        }
        else -> SendOutcome.Pending(payment)
    }
}
