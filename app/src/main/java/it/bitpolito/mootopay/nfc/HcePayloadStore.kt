package it.bitpolito.mootopay.nfc

/** The default Android process hosts both the foreground receive screen and the HCE service. */
object HcePayloadStore {
    @Volatile
    private var currentUri: String? = null

    fun publish(uri: String) {
        currentUri = uri.takeIf(NdefType4Codec::canEncode)
    }

    fun read(): String? = currentUri

    fun clear() {
        currentUri = null
    }
}
