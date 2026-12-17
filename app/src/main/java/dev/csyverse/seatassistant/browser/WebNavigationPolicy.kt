package dev.csyverse.seatassistant.browser

import java.net.URI

const val HOME_URL = "https://zw.cqupt.edu.cn/"

private const val TARGET_HOST = "zw.cqupt.edu.cn"
private const val CAS_CALLBACK_PATH = "/api/auth/cas/callback"

internal sealed interface NavigationDecision {
    data object Allow : NavigationDecision
    data class RewriteToHttps(val url: String) : NavigationDecision
    data object Block : NavigationDecision
}

/**
 * Keeps navigation HTTPS-only while accommodating the school's legacy CAS redirect chain.
 *
 * HTTPS navigation is allowed, including SSO hosts other than the target site. The target site's
 * CAS callback and its hash-route frontend callback are configured with cleartext HTTP URLs; they
 * are upgraded in memory to the same HTTPS URL before WebView loads them. Query and fragment data
 * are kept byte-for-byte so one-time tickets/codes are not re-encoded. All other HTTP and custom
 * scheme navigations are blocked, and the manifest still disallows cleartext traffic.
 */
internal fun navigationDecisionFor(rawUrl: String?): NavigationDecision {
    val candidate = rawUrl?.trim().orEmpty()
    if (candidate.isEmpty()) return NavigationDecision.Block
    val uri = runCatching { URI(candidate) }.getOrNull() ?: return NavigationDecision.Block
    val scheme = uri.scheme ?: return NavigationDecision.Block

    if (scheme.equals("https", ignoreCase = true)) {
        return if (!uri.host.isNullOrBlank() && uri.userInfo.isNullOrBlank()) {
            NavigationDecision.Allow
        } else {
            NavigationDecision.Block
        }
    }

    if (!scheme.equals("http", ignoreCase = true)) return NavigationDecision.Block
    if (!uri.host.equals(TARGET_HOST, ignoreCase = true)) return NavigationDecision.Block
    if (!uri.userInfo.isNullOrBlank()) return NavigationDecision.Block
    if (uri.port != -1 && uri.port != 80) return NavigationDecision.Block
    if (!isAuthCallback(uri)) return NavigationDecision.Block

    return NavigationDecision.RewriteToHttps(buildHttpsUrl(uri))
}

internal fun isAllowedInApp(rawUrl: String?): Boolean =
    navigationDecisionFor(rawUrl) is NavigationDecision.Allow

internal fun isTargetSite(rawUrl: String?): Boolean {
    val uri = runCatching { URI(rawUrl?.trim().orEmpty()) }.getOrNull() ?: return false
    return uri.host.equals(TARGET_HOST, ignoreCase = true)
}

private fun isAuthCallback(uri: URI): Boolean {
    val path = uri.rawPath.orEmpty()
    if (path == CAS_CALLBACK_PATH) return true
    if (path.isNotEmpty() && path != "/" && path != "/index.html") return false

    // After CAS ticket validation the site redirects to /#/auth/callback?code=... (or cas_error=...).
    val fragmentRoute = uri.rawFragment.orEmpty().substringBefore('?')
    return fragmentRoute == "/auth/callback" || fragmentRoute == "/auth/callback/"
}

private fun buildHttpsUrl(uri: URI): String = buildString {
    append("https://")
    append(TARGET_HOST)
    append(uri.rawPath.orEmpty())
    uri.rawQuery?.let { append('?').append(it) }
    uri.rawFragment?.let { append('#').append(it) }
}
