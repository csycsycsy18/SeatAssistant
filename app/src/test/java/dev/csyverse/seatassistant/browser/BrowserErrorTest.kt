package dev.csyverse.seatassistant.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class BrowserErrorTest {
    @Test
    fun timeoutHasDedicatedKind() {
        assertEquals(BrowserErrorKind.TIMEOUT, browserErrorKindForCode(-8))
    }

    @Test
    fun sslHandshakeFailureIsTls() {
        assertEquals(BrowserErrorKind.TLS, browserErrorKindForCode(-11))
    }

    @Test
    fun connectivityFailuresAreNetworkErrors() {
        listOf(-2, -5, -6, -7).forEach { code ->
            assertEquals(BrowserErrorKind.NETWORK, browserErrorKindForCode(code))
        }
    }

    @Test
    fun otherFailuresAreUnknown() {
        listOf(-1, -3, -4, -9, -10, -12, -14).forEach { code ->
            assertEquals(BrowserErrorKind.UNKNOWN, browserErrorKindForCode(code))
        }
    }
}
