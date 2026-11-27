package it.bitpolito.mootopay.nfc

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets

object NdefType4Codec {
    const val MAX_FILE_SIZE = 4096
    const val READ_CHUNK_SIZE = 59
    private const val SHORT_HEADER = 0xD1
    private const val LONG_HEADER = 0xC1
    private const val URI_TYPE = 0x55

    fun capabilityContainer(): ByteArray = byteArrayOf(
        0x00, 0x0F, 0x20,
        0x00, READ_CHUNK_SIZE.toByte(), 0x00, 0x34,
        0x04, 0x06, 0xE1.toByte(), 0x04,
        (MAX_FILE_SIZE shr 8).toByte(), MAX_FILE_SIZE.toByte(),
        0x00, 0xFF.toByte()
    )

    fun canEncode(uri: String): Boolean =
        fileSize(uri.toByteArray(StandardCharsets.UTF_8).size) <= MAX_FILE_SIZE

    fun ndefFileFromUri(uri: String): ByteArray {
        val uriBytes = uri.toByteArray(StandardCharsets.UTF_8)
        val size = fileSize(uriBytes.size)
        require(size <= MAX_FILE_SIZE) { "NDEF file is too large" }
        val payloadSize = 1 + uriBytes.size
        val shortRecord = payloadSize <= 255
        return ByteBuffer.allocate(size).apply {
            putShort((size - 2).toShort())
            put((if (shortRecord) SHORT_HEADER else LONG_HEADER).toByte())
            put(1)
            if (shortRecord) put(payloadSize.toByte()) else putInt(payloadSize)
            put(URI_TYPE.toByte())
            put(0)
            put(uriBytes)
        }.array()
    }

    fun uriFromNdefFile(ndefFile: ByteArray): String {
        require(ndefFile.size in 7..MAX_FILE_SIZE) { "Invalid NDEF file size" }
        val input = ByteBuffer.wrap(ndefFile)
        val messageSize = input.short.toInt() and 0xFFFF
        require(messageSize == input.remaining()) { "Invalid NDEF message length" }
        val header = input.get().toInt() and 0xFF
        require(header == SHORT_HEADER || header == LONG_HEADER) { "Unsupported NDEF header" }
        require(input.get().toInt() == 1) { "Unsupported NDEF type length" }

        val payloadSize = if (header == SHORT_HEADER) {
            input.get().toInt() and 0xFF
        } else {
            require(input.remaining() >= 6) { "Incomplete NDEF record" }
            input.int
        }
        require(payloadSize >= 1 && payloadSize == input.remaining() - 1) {
            "Invalid NDEF URI payload"
        }
        require(input.get().toInt() == URI_TYPE) { "Unsupported NDEF record type" }
        require(input.get().toInt() == 0) { "Unsupported URI prefix code" }
        return String(ndefFile, input.position(), payloadSize - 1, StandardCharsets.UTF_8)
    }

    private fun fileSize(uriSize: Int): Int = uriSize + if (uriSize < 255) 7 else 10
}
