package dev.csyverse.seatassistant

import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.csyverse.seatassistant.ui.browser.SeatWebScreen
import dev.csyverse.seatassistant.ui.theme.SeatAssistantTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            // Enables DevTools only for debug builds; release builds never expose a WebView debugging socket.
            WebView.setWebContentsDebuggingEnabled(true)
        }
        CookieManager.getInstance().setAcceptCookie(true)
        enableEdgeToEdge()
        setContent {
            SeatAssistantTheme {
                SeatWebScreen()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Persist only the WebView's own cookie store so a manually signed-in session survives restart.
        CookieManager.getInstance().flush()
    }
}
