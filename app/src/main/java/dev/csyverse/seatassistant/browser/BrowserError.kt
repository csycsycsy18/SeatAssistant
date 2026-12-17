package dev.csyverse.seatassistant.browser

import android.webkit.WebViewClient

internal enum class BrowserErrorKind {
    NETWORK,
    TIMEOUT,
    TLS,
    HTTP,
    RENDERER,
    UNKNOWN,
}

internal fun browserErrorKindForCode(code: Int): BrowserErrorKind = when (code) {
    WebViewClient.ERROR_TIMEOUT -> BrowserErrorKind.TIMEOUT
    WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> BrowserErrorKind.TLS
    WebViewClient.ERROR_HOST_LOOKUP,
    WebViewClient.ERROR_CONNECT,
    WebViewClient.ERROR_IO,
    WebViewClient.ERROR_PROXY_AUTHENTICATION,
    -> BrowserErrorKind.NETWORK

    else -> BrowserErrorKind.UNKNOWN
}
