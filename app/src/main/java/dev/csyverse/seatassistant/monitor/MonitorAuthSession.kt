package dev.csyverse.seatassistant.monitor

/**
 * Transient in-process copy of the site token that already lives in WebView localStorage.
 * It is never written to preferences, task JSON, logs, notifications, or any external service.
 */
internal object MonitorAuthSession {
    const val READ_TOKEN_SCRIPT =
        "(function(){try{return localStorage.getItem('token')||''}catch(e){return ''}})()"

    @Volatile
    private var token: String? = null

    fun updateFromEvaluation(rawEvaluation: String?) {
        val parsed = runCatching { SimpleJson.parse(rawEvaluation.orEmpty()) as? String }.getOrNull()
        token = parsed?.takeIf { it.isNotBlank() }
    }

    fun currentToken(): String? = token

    fun clear() {
        token = null
    }
}
