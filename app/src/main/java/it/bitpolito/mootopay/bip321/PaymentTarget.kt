package it.bitpolito.mootopay.bip321

import java.net.URLDecoder

/**
 * Multi-rail Signet payment parser supporting:
 * - Ark out-of-round (`tark1…` or `bitcoin:?tark=…`)
 * - BOLT 11 Signet Lightning invoices (`lntbs…`, `lightning:lntbs…`, `bitcoin:?lightning=lntbs…`)
 * - Lightning Addresses (`user@domain`)
 * - Signet on-chain Bitcoin (`tb1…` or `bitcoin:tb1…?amount=…`)
 *
 * Pure Kotlin/JVM — unit-tested without Android.
 */
data class PaymentTarget(
    val rail: Rail,
    val destination: String,
    val amountSats: ULong?,
    val label: String?,
    val invoiceHasEmbeddedAmount: Boolean = false,
) {
    enum class Rail(val badge: String) {
        ARK("ARK"),
        LIGHTNING_INVOICE("LIGHTNING"),
        LIGHTNING_ADDRESS("LIGHTNING"),
        ONCHAIN("ON-CHAIN"),
    }

    val locksAmount: Boolean
        get() = amountSats != null && (rail == Rail.LIGHTNING_INVOICE && invoiceHasEmbeddedAmount || rail == Rail.ARK || rail == Rail.ONCHAIN)
}

object PaymentInputParser {

    private val BECH32_DATA_CHARS = "qpzry9x8gf2tvdw0s3jn54khce6mua7l".toSet()
    private val LN_ADDRESS_REGEX = Regex("^[a-zA-Z0-9_.+-]+@[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)+$")

    fun parse(rawInput: String, fallbackAmountSats: ULong? = null): PaymentTarget {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) throw Bip321.InvalidUriException("Nothing to send to")

        if (trimmed.startsWith("lightning:", ignoreCase = true)) {
            val payload = trimmed.substringAfter(':').trim()
            return parseLightningPayload(payload, fallbackAmountSats)
        }

        if (trimmed.startsWith("bitcoin:", ignoreCase = true)) {
            return parseBitcoinUri(trimmed, fallbackAmountSats)
        }

        val lower = trimmed.lowercase()
        return when {
            lower.startsWith("tark1") -> PaymentTarget(
                rail = PaymentTarget.Rail.ARK,
                destination = trimmed,
                amountSats = fallbackAmountSats,
                label = null
            )
            lower.startsWith("ark1") ->
                throw Bip321.InvalidUriException("Use a valid Signet Ark address")
            lower.startsWith("lntbs") -> parseBolt11Signet(trimmed, fallbackAmountSats)
            lower.startsWith("lnbc") || lower.startsWith("lntb") ->
                throw Bip321.InvalidUriException("Use a Signet Lightning invoice (lntbs…)")
            lower.startsWith("tb1") -> {
                validateSignetBech32Onchain(lower)
                PaymentTarget(
                    rail = PaymentTarget.Rail.ONCHAIN,
                    destination = lower,
                    amountSats = fallbackAmountSats,
                    label = null
                )
            }
            lower.startsWith("bc1") || lower.startsWith("1") || lower.startsWith("3") ->
                throw Bip321.InvalidUriException("Mainnet addresses are disabled on Signet")
            LN_ADDRESS_REGEX.matches(trimmed) -> PaymentTarget(
                rail = PaymentTarget.Rail.LIGHTNING_ADDRESS,
                destination = trimmed,
                amountSats = fallbackAmountSats,
                label = null
            )
            else -> PaymentTarget(
                rail = PaymentTarget.Rail.ARK,
                destination = trimmed,
                amountSats = fallbackAmountSats,
                label = null
            )
        }
    }

    /** Peek embedded amount (if any) from a pasted URI or BOLT11 invoice without throwing. */
    fun peekLockedAmountSats(rawInput: String): ULong? =
        runCatching {
            val parsed = parse(rawInput, fallbackAmountSats = null)
            parsed.amountSats
        }.getOrNull()

    private fun parseLightningPayload(payload: String, fallbackAmountSats: ULong?): PaymentTarget {
        if (payload.isEmpty()) throw Bip321.InvalidUriException("Empty Lightning request")
        return if (LN_ADDRESS_REGEX.matches(payload)) {
            PaymentTarget(
                rail = PaymentTarget.Rail.LIGHTNING_ADDRESS,
                destination = payload,
                amountSats = fallbackAmountSats,
                label = null
            )
        } else {
            parseBolt11Signet(payload, fallbackAmountSats)
        }
    }

    private fun parseBitcoinUri(uri: String, fallbackAmountSats: ULong?): PaymentTarget {
        val rest = uri.substringAfter(':', "")
        val pathPart = rest.substringBefore('?').trim()
        val queryPart = if ('?' in rest) rest.substringAfter('?') else ""

        // Pure query URI without onchain path and with tark/ark -> delegate to strict Bip321 parser
        if (pathPart.isEmpty() && queryPart.isNotEmpty()) {
            val lowerQuery = queryPart.lowercase()
            if ("lightning=" in lowerQuery && "tark=" !in lowerQuery && "ark=" !in lowerQuery) {
                val params = decodeQueryParams(queryPart)
                val ln = params["lightning"] ?: throw Bip321.InvalidUriException("Missing Lightning invoice")
                return parseLightningPayload(ln, fallbackAmountSats)
            }
            val arkReq = Bip321.parse(uri)
            return PaymentTarget(
                rail = PaymentTarget.Rail.ARK,
                destination = arkReq.address,
                amountSats = arkReq.amountSats ?: fallbackAmountSats,
                label = arkReq.label
            )
        }

        // Unified or on-chain BIP 21/321 URI: bitcoin:<address>[?amount=...&label=...&tark=...]
        val params = if (queryPart.isNotBlank()) decodeQueryParams(queryPart) else emptyMap()
        for (key in params.keys) {
            if (key.startsWith("req-") && key != "req-tark") {
                throw Bip321.InvalidUriException("Unsupported required payment parameter")
            }
        }

        val uriAmount = params["amount"]?.let { Bip321.btcToSats(it) }
        val label = params["label"]

        // Prefer instant Ark parameter if present on unified URI
        params["tark"]?.let { tarkAddr ->
            return PaymentTarget(
                rail = PaymentTarget.Rail.ARK,
                destination = tarkAddr,
                amountSats = uriAmount ?: fallbackAmountSats,
                label = label
            )
        }
        if ("ark" in params) {
            throw Bip321.InvalidUriException("Use a valid Signet Ark address")
        }
        params["lightning"]?.let { ln ->
            return parseLightningPayload(ln, uriAmount ?: fallbackAmountSats)
        }

        if (pathPart.isEmpty()) throw Bip321.InvalidUriException("Missing payment destination")
        val lowerAddr = pathPart.lowercase()
        if (!lowerAddr.startsWith("tb1")) {
            throw Bip321.InvalidUriException("Use a valid Signet Bitcoin address (tb1…)")
        }
        validateSignetBech32Onchain(lowerAddr)
        return PaymentTarget(
            rail = PaymentTarget.Rail.ONCHAIN,
            destination = lowerAddr,
            amountSats = uriAmount ?: fallbackAmountSats,
            label = label
        )
    }

    private fun decodeQueryParams(query: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        for (pair in query.split('&')) {
            if (pair.isBlank()) continue
            val k = urlDecode(pair.substringBefore('=')).lowercase()
            val v = urlDecode(pair.substringAfter('=', ""))
            if (k in result) throw Bip321.InvalidUriException("Duplicate $k parameter")
            result[k] = v
        }
        return result
    }

    private fun urlDecode(value: String): String = try {
        URLDecoder.decode(value.replace("+", "%2B"), Charsets.UTF_8.name())
    } catch (_: IllegalArgumentException) {
        throw Bip321.InvalidUriException("Invalid payment request encoding")
    }

    internal fun parseBolt11Signet(rawInvoice: String, fallbackAmountSats: ULong?): PaymentTarget {
        val normalized = rawInvoice.trim().lowercase()
        if (!normalized.startsWith("lntbs")) {
            throw Bip321.InvalidUriException("Use a Signet Lightning invoice (lntbs…)")
        }
        val sepIndex = normalized.lastIndexOf('1')
        if (sepIndex < 5) throw Bip321.InvalidUriException("Invalid Lightning invoice")
        val dataPart = normalized.substring(sepIndex + 1)
        if (dataPart.length < 7 || dataPart.any { it !in BECH32_DATA_CHARS }) {
            throw Bip321.InvalidUriException("Invalid Lightning invoice checksum or characters")
        }

        val amountPart = normalized.substring(5, sepIndex)
        val embeddedSats = if (amountPart.isEmpty()) {
            null
        } else {
            decodeBolt11AmountSats(amountPart)
        }

        return PaymentTarget(
            rail = PaymentTarget.Rail.LIGHTNING_INVOICE,
            destination = normalized,
            amountSats = embeddedSats ?: fallbackAmountSats,
            label = null,
            invoiceHasEmbeddedAmount = embeddedSats != null
        )
    }

    private fun decodeBolt11AmountSats(amountPart: String): ULong {
        val lastChar = amountPart.last()
        val hasMultiplier = lastChar.isLetter()
        val digits = if (hasMultiplier) amountPart.dropLast(1) else amountPart
        if (digits.isEmpty() || digits.any { !it.isDigit() }) {
            throw Bip321.InvalidUriException("Invalid Lightning invoice amount")
        }
        val num = digits.toULongOrNull()
            ?: throw Bip321.InvalidUriException("Lightning invoice amount is too large")
        if (num == 0uL) throw Bip321.InvalidUriException("Invalid zero-amount Lightning invoice")

        val sats = when (if (hasMultiplier) lastChar else null) {
            null -> {
                if (num > Bip321.MAX_MONEY_SATS / 100_000_000uL) {
                    throw Bip321.InvalidUriException("Invoice amount exceeds max supply")
                }
                num * 100_000_000uL
            }
            'm' -> num * 100_000uL
            'u' -> num * 100uL
            'n' -> {
                if (num % 10uL != 0uL) {
                    throw Bip321.InvalidUriException("Sub-satoshi Lightning invoices are not supported")
                }
                num / 10uL
            }
            'p' -> {
                if (num % 10_000uL != 0uL) {
                    throw Bip321.InvalidUriException("Sub-satoshi Lightning invoices are not supported")
                }
                num / 10_000uL
            }
            else -> throw Bip321.InvalidUriException("Unknown Lightning invoice multiplier")
        }
        if (sats !in 1uL..Bip321.MAX_MONEY_SATS) {
            throw Bip321.InvalidUriException("Invalid Lightning invoice amount")
        }
        return sats
    }

    private fun validateSignetBech32Onchain(lowerAddress: String) {
        if (!lowerAddress.startsWith("tb1") || lowerAddress.length !in 14..90) {
            throw Bip321.InvalidUriException("Invalid Signet Bitcoin address")
        }
        val dataPart = lowerAddress.substring(3)
        if (dataPart.any { it !in BECH32_DATA_CHARS }) {
            throw Bip321.InvalidUriException("Invalid Signet Bitcoin address")
        }
    }
}
