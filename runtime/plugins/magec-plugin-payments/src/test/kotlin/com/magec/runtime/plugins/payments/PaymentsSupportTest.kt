package com.magec.runtime.plugins.payments

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PaymentsSupportTest {

    @Test
    fun `placeholders are substituted and url-encoded`() {
        val url = PaymentsSupport.buildCheckoutUrl(
            "https://buy.example.com/x?ref={reference}&amount={amount}&desc={description}",
            mapOf("reference" to "abc 123", "amount" to "19.99", "description" to "Café & tostada"),
        ).getOrThrow()
        assertEquals(
            "https://buy.example.com/x?ref=abc+123&amount=19.99&desc=Caf%C3%A9+%26+tostada",
            url,
        )
    }

    @Test
    fun `templates without placeholders pass through`() {
        val url = "https://buy.example.com/fixed"
        assertEquals(url, PaymentsSupport.buildCheckoutUrl(url, emptyMap()).getOrThrow())
    }

    @Test
    fun `missing placeholder values fail listing every key`() {
        val result = PaymentsSupport.buildCheckoutUrl(
            "https://x.com?ref={reference}&amount={amount}",
            mapOf("reference" to "r1"),
        )
        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()!!.message!!
        assertTrue(message.contains("{amount}"), "got: $message")
        assertFalse(message.contains("{reference}"), "only the missing key is listed: $message")
    }

    @Test
    fun `blank template fails instead of opening nothing`() {
        assertTrue(PaymentsSupport.buildCheckoutUrl("   ", emptyMap()).isFailure)
    }

    @Test
    fun `host and usability checks`() {
        assertEquals("buy.stripe.com", PaymentsSupport.hostOf("https://buy.stripe.com/abc?x=1"))
        assertEquals("paypal.me", PaymentsSupport.hostOf("https://paypal.me/user"))
        assertTrue(PaymentsSupport.isUsableCheckoutUrl("https://x.com/pay"))
        assertTrue(PaymentsSupport.isUsableCheckoutUrl("http://x.com/pay"))
        assertFalse(PaymentsSupport.isUsableCheckoutUrl("myapp://pay"))
        assertFalse(PaymentsSupport.isUsableCheckoutUrl(""))
    }

    @Test
    fun `config defaults and normalization`() {
        assertEquals(PaymentsConfig("https://x.com", "EUR"), PaymentsConfig.from(mapOf("checkoutUrl" to " https://x.com ")))
        assertEquals(
            PaymentsConfig("https://x.com", "USD"),
            PaymentsConfig.from(mapOf("checkoutUrl" to "https://x.com", "currency" to "usd")),
        )
    }
}
