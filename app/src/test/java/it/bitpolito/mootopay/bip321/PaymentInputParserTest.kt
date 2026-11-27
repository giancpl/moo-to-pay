package it.bitpolito.mootopay.bip321

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentInputParserTest {

    @Test
    fun parsesSignetBolt11InvoicesInIntegerSats() {
        // 10u = 1,000 sats
        val t1 = PaymentInputParser.parse("LNTBS10U1P9X8GF2TVDW")
        assertEquals(PaymentTarget.Rail.LIGHTNING_INVOICE, t1.rail)
        assertEquals(1_000uL, t1.amountSats)
        assertTrue(t1.invoiceHasEmbeddedAmount)

        // 25000n = 2,500 sats
        val t2 = PaymentInputParser.parse("lightning:lntbs25000n1p9x8gf2tvdw")
        assertEquals(PaymentTarget.Rail.LIGHTNING_INVOICE, t2.rail)
        assertEquals(2_500uL, t2.amountSats)

        // Amountless invoice uses fallback
        val t3 = PaymentInputParser.parse("lntbs1p9x8gf2tvdw", fallbackAmountSats = 4_200uL)
        assertEquals(4_200uL, t3.amountSats)
    }

    @Test(expected = Bip321.InvalidUriException::class)
    fun rejectsMainnetBolt11Invoice() {
        PaymentInputParser.parse("lnbc10u1p9x8gf2tvdw")
    }

    @Test(expected = Bip321.InvalidUriException::class)
    fun rejectsSubSatoshiBolt11Invoice() {
        PaymentInputParser.parse("lntbs15n1p9x8gf2tvdw")
    }

    @Test
    fun parsesLightningAddress() {
        val target = PaymentInputParser.parse("cow@signet.2nd.dev", fallbackAmountSats = 5_000uL)
        assertEquals(PaymentTarget.Rail.LIGHTNING_ADDRESS, target.rail)
        assertEquals("cow@signet.2nd.dev", target.destination)
        assertEquals(5_000uL, target.amountSats)
    }

    @Test
    fun parsesSignetOnchainUriAndPrefersArkWhenUnified() {
        val onchain = PaymentInputParser.parse("bitcoin:tb1qw508d6qejxtdg4y5r3zarvary0c5xw7kxpjzsx?amount=0.00025&label=Coffee")
        assertEquals(PaymentTarget.Rail.ONCHAIN, onchain.rail)
        assertEquals(25_000uL, onchain.amountSats)
        assertEquals("Coffee", onchain.label)

        val unified = PaymentInputParser.parse(
            "bitcoin:tb1qw508d6qejxtdg4y5r3zarvary0c5xw7kxpjzsx?tark=tark1testdestination&amount=0.0001"
        )
        assertEquals(PaymentTarget.Rail.ARK, unified.rail)
        assertEquals("tark1testdestination", unified.destination)
        assertEquals(10_000uL, unified.amountSats)
    }

    @Test(expected = Bip321.InvalidUriException::class)
    fun rejectsMainnetOnchainAddress() {
        PaymentInputParser.parse("bc1qw508d6qejxtdg4y5r3zarvary0c5xw7kv8f3t4", fallbackAmountSats = 1_000uL)
    }

    @Test
    fun scannedAmountlessTargetReturnsNullAmountForManualPrompt() {
        val target = PaymentInputParser.parse("tb1qw508d6qejxtdg4y5r3zarvary0c5xw7kxpjzsx", fallbackAmountSats = null)
        assertEquals(PaymentTarget.Rail.ONCHAIN, target.rail)
        assertNull(target.amountSats)
    }
}
