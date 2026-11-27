package it.bitpolito.mootopay.wallet

import android.content.Context

/** Records one outstanding send before dispatch, so restarting cannot silently retry it. */
internal class PendingPaymentStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    data class Entry(val payment: PendingPayment, val seenMovementIds: Set<UInt>)

    fun read(): Entry? {
        val address = prefs.getString("address", null) ?: return null
        val amount = checkNotNull(prefs.getString("amount", null)).toULong()
        val ids = prefs.getStringSet("movements", emptySet()).orEmpty().map(String::toUInt).toSet()
        return Entry(PendingPayment(address, amount), ids)
    }

    fun write(entry: Entry) {
        check(prefs.edit()
            .putString("address", entry.payment.address)
            .putString("amount", entry.payment.amountSats.toString())
            .putStringSet("movements", entry.seenMovementIds.map(UInt::toString).toSet())
            .commit()) { "Could not record pending payment" }
    }

    fun clear() {
        check(prefs.edit().clear().commit()) { "Could not clear pending payment" }
    }

    companion object {
        private const val FILE_NAME = "pending_payment"
    }
}
