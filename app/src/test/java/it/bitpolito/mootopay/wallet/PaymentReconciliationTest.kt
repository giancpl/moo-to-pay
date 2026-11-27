package it.bitpolito.mootopay.wallet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentReconciliationTest {
    private val payment = PendingPayment("tark1address", 10_000uL)
    private val movement = OutgoingMovement(
        8u, listOf(payment.address), -10_000L, -10_050L, 50uL, "successful"
    )

    @Test
    fun recognizesOnlyNewUnambiguousSuccessWithMatchingAmount() {
        assertEquals(SendOutcome.Sent(payment.amountSats), reconcile(listOf(movement)))
        assertEquals(SendOutcome.Pending(payment), reconcile(listOf(movement), setOf(movement.id)))
        assertEquals(SendOutcome.Pending(payment), reconcile(listOf(movement.copy(effectiveBalanceSats = -10_049L))))
        assertEquals(SendOutcome.Pending(payment), reconcile(listOf(movement, movement.copy(id = 9u))))
    }

    @Test
    fun onlyExplicitFailureWithNoDebitAllowsRetry() {
        assertEquals(
            SendOutcome.Failed,
            reconcile(listOf(movement.copy(status = "failed", effectiveBalanceSats = 0)))
        )
        assertEquals(SendOutcome.Pending(payment), reconcile(listOf(movement.copy(status = "failed"))))
        assertEquals(SendOutcome.Pending(payment), reconcile(emptyList()))
    }

    @Test
    fun receiptRequiresMatchingAddressAndAmount() {
        val receipt = Receipt(listOf(payment.address), 10_000)
        assertTrue(receipt.matches(payment.address, payment.amountSats))
        assertTrue(receipt.matches(payment.address, null))
        assertFalse(receipt.matches("tark1different", payment.amountSats))
        assertFalse(receipt.matches(payment.address, 9_999uL))
        assertFalse(receipt.copy(addresses = listOf(payment.address, "tark1different")).matches(payment.address, null))
    }

    private fun reconcile(movements: List<OutgoingMovement>, seen: Set<UInt> = emptySet()): SendOutcome =
        reconcilePendingPayment(payment, seen, movements)
}
