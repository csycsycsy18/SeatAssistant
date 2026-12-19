package dev.csyverse.seatassistant.ui.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.view.View
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.csyverse.seatassistant.R
import dev.csyverse.seatassistant.browser.BrowserErrorKind
import dev.csyverse.seatassistant.browser.DEFAULT_PAGE_ZOOM_PERCENT
import dev.csyverse.seatassistant.browser.HOME_URL
import dev.csyverse.seatassistant.browser.NavigationDecision
import dev.csyverse.seatassistant.browser.browserErrorKindForCode
import dev.csyverse.seatassistant.browser.isAllowedInApp
import dev.csyverse.seatassistant.browser.isTargetSite
import dev.csyverse.seatassistant.browser.navigationDecisionFor
import dev.csyverse.seatassistant.browser.normalizePageZoomPercent
import dev.csyverse.seatassistant.monitor.MonitorAuthSession
import kotlinx.coroutines.launch

// Target-site only compatibility shim applied after each page load:
// 1. Browser-like page zoom: change the layout viewport width and scale together so the page lays
//    out as if the browser window were wider/narrower and then rescales the whole page. Pinch zoom
//    stays disabled. This reflows text instead of just magnifying the rendered surface.
// 2. This device's WebView reports CSS 100vh/dvh as 0 despite window.innerHeight being valid, which
//    collapses the seat-map flex area to 0px. Mirror the real viewport height in a CSS variable and
//    use it only for the affected full-height layout rules.
private fun buildPageCompatibilityScript(zoomPercent: Int): String {
    val safeZoomPercent = normalizePageZoomPercent(zoomPercent)
    return """
    (function () {
      var root = document.documentElement;
      var pageZoomPercent = $safeZoomPercent;
      var meta = document.querySelector('meta[name="viewport"]');
      if (!meta) {
        meta = document.createElement('meta');
        meta.setAttribute('name', 'viewport');
        (document.head || root).appendChild(meta);
      }
      var lastBaseWidth = 0;
      function physicalLayoutWidth() {
        var vv = window.visualViewport;
        if (vv && vv.scale > 0) return Math.round(vv.width * vv.scale);
        return Math.round(window.outerWidth || window.innerWidth || 360);
      }
      function applyViewportHeight() {
        var h = window.innerHeight;
        if (!(h > 0)) return;
        root.style.setProperty('--seat-assistant-vh', h + 'px');
        if (!document.getElementById('seat-assistant-viewport-fix')) {
          var style = document.createElement('style');
          style.id = 'seat-assistant-viewport-fix';
          style.textContent =
            'body{min-height:var(--seat-assistant-vh)!important}' +
            '.mobile-shell{min-height:var(--seat-assistant-vh)!important}' +
            '.reserve-seat-page .reserve-step-content{min-height:calc(var(--seat-assistant-vh) - 64px)!important}';
          (document.head || root).appendChild(style);
        }
      }
      function applyPageZoom() {
        var baseWidth = physicalLayoutWidth();
        if (!(baseWidth > 0)) return;
        lastBaseWidth = baseWidth;
        var scale = pageZoomPercent / 100;
        var layoutWidth = Math.max(1, Math.round(baseWidth / scale));
        meta.setAttribute(
          'content',
          'width=' + layoutWidth +
          ', initial-scale=' + scale +
          ', minimum-scale=' + scale +
          ', maximum-scale=' + scale +
          ', user-scalable=no'
        );
        window.requestAnimationFrame(applyViewportHeight);
        window.setTimeout(applyViewportHeight, 80);
      }
      function handleResize() {
        var baseWidth = physicalLayoutWidth();
        if (!lastBaseWidth || Math.abs(baseWidth - lastBaseWidth) >= 1) {
          applyPageZoom();
        } else {
          applyViewportHeight();
        }
      }
      window.__seatAssistantSetPageZoom = function (percent) {
        var value = Number(percent);
        if (!isFinite(value)) value = $safeZoomPercent;
        pageZoomPercent = Math.min(150, Math.max(50, Math.round(value)));
        applyPageZoom();
      };
      window.__seatAssistantGetPageZoom = function () {
        return pageZoomPercent;
      };
      applyPageZoom();
      applyViewportHeight();
      if (!window.__seatAssistantCompatHooked) {
        window.__seatAssistantCompatHooked = true;
        window.addEventListener('resize', handleResize);
        window.addEventListener('orientationchange', handleResize);
        document.addEventListener('visibilitychange', applyViewportHeight);
      }
    })();
""".trimIndent()
}

private sealed interface BrowserLoadState {
    data object Loading : BrowserLoadState
    data object Content : BrowserLoadState
    data class Error(
        val kind: BrowserErrorKind,
        val httpStatus: Int? = null,
    ) : BrowserLoadState
}

@Composable
fun SeatWebScreen(
    modifier: Modifier = Modifier,
    backEnabled: Boolean = true,
    webViewActive: Boolean = true,
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var webViewKey by remember { mutableIntStateOf(0) }
    var loadState by remember { mutableStateOf<BrowserLoadState>(BrowserLoadState.Loading) }
    var canGoBack by remember { mutableStateOf(false) }
    var lastAllowedUrl by remember { mutableStateOf(HOME_URL) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val httpsOnlyMessage = stringResource(R.string.browser_https_only)
    val lifecycleOwner = LocalLifecycleOwner.current

    BackHandler(enabled = backEnabled && canGoBack && webView != null) {
        webView?.goBack()
    }

    DisposableEffect(lifecycleOwner, webView) {
        val view = webView
        if (view == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        view.onResume()
                        captureSessionToken(view)
                        view.postDelayed({ captureSessionToken(view) }, 1_000L)
                    }

                    Lifecycle.Event.ON_PAUSE -> view.onPause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    fun showHttpsOnlyNotice() {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(httpsOnlyMessage)
        }
    }

    fun retry() {
        val errorKind = (loadState as? BrowserLoadState.Error)?.kind
        loadState = BrowserLoadState.Loading
        if (errorKind == BrowserErrorKind.RENDERER || webView == null) {
            canGoBack = false
            webViewKey += 1
        } else {
            webView?.loadUrl(lastAllowedUrl)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        key(webViewKey) {
            AndroidView(
                factory = { context ->
                    createSeatWebView(
                        context = context,
                        startUrl = lastAllowedUrl,
                        onWebViewCreated = { webView = it },
                        onLoadStateChanged = { loadState = it },
                        onHistoryChanged = { canGoBack = it },
                        onAllowedUrlChanged = { lastAllowedUrl = it },
                        onBlockedNavigation = ::showHttpsOnlyNotice,
                        isLoadError = { loadState is BrowserLoadState.Error },
                    ).also { webView = it }
                },
                modifier = Modifier.fillMaxSize(),
                update = { view ->
                    view.visibility = if (!webViewActive || loadState is BrowserLoadState.Error) {
                        View.INVISIBLE
                    } else {
                        View.VISIBLE
                    }
                },
                onRelease = { view ->
                    if (webView === view) {
                        webView = null
                    }
                    view.stopLoading()
                    view.destroy()
                },
            )
        }

        if (loadState is BrowserLoadState.Loading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
            )
        }

        when (val state = loadState) {
            is BrowserLoadState.Error -> BrowserErrorView(
                kind = state.kind,
                httpStatus = state.httpStatus,
                onRetry = ::retry,
            )

            else -> Unit
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
private fun createSeatWebView(
    context: android.content.Context,
    startUrl: String,
    onWebViewCreated: (WebView) -> Unit,
    onLoadStateChanged: (BrowserLoadState) -> Unit,
    onHistoryChanged: (Boolean) -> Unit,
    onAllowedUrlChanged: (String) -> Unit,
    onBlockedNavigation: () -> Unit,
    isLoadError: () -> Boolean,
): WebView = WebView(context).apply {
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        javaScriptCanOpenWindowsAutomatically = false
        setSupportMultipleWindows(false)
        allowFileAccess = false
        allowContentAccess = false
        allowFileAccessFromFileURLs = false
        allowUniversalAccessFromFileURLs = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        safeBrowsingEnabled = true
        mediaPlaybackRequiresUserGesture = true
        useWideViewPort = true
        loadWithOverviewMode = true
        // Page zoom is implemented by the layout-viewport shim, not by pinch magnification.
        setSupportZoom(false)
        builtInZoomControls = false
        displayZoomControls = false
    }

    CookieManager.getInstance().setAcceptCookie(true)
    webChromeClient = WebChromeClient()
    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(
            view: WebView,
            request: WebResourceRequest,
        ): Boolean {
            return when (val decision = navigationDecisionFor(request.url?.toString())) {
                is NavigationDecision.Allow -> false
                is NavigationDecision.RewriteToHttps -> {
                    if (request.isForMainFrame) {
                        // The school's CAS chain returns to HTTP; upgrade before any cleartext load.
                        view.loadUrl(decision.url)
                    }
                    true
                }

                is NavigationDecision.Block -> {
                    if (request.isForMainFrame) onBlockedNavigation()
                    true
                }
            }
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            url?.takeIf(::isAllowedInApp)?.let(onAllowedUrlChanged)
            onHistoryChanged(view?.canGoBack() == true)
            onLoadStateChanged(BrowserLoadState.Loading)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            if (view != null && isTargetSite(url)) {
                view.evaluateJavascript(
                    buildPageCompatibilityScript(DEFAULT_PAGE_ZOOM_PERCENT),
                    null,
                )
                captureSessionToken(view)
                view.postDelayed({ captureSessionToken(view) }, 1_500L)
                view.postDelayed({ captureSessionToken(view) }, 5_000L)
            }
            onHistoryChanged(view?.canGoBack() == true)
            if (!isLoadError()) {
                onLoadStateChanged(BrowserLoadState.Content)
            }
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            onHistoryChanged(view?.canGoBack() == true)
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest,
            error: WebResourceError,
        ) {
            if (!request.isForMainFrame) return
            onHistoryChanged(view?.canGoBack() == true)
            onLoadStateChanged(
                BrowserLoadState.Error(browserErrorKindForCode(error.errorCode)),
            )
        }

        override fun onReceivedHttpError(
            view: WebView?,
            request: WebResourceRequest,
            errorResponse: WebResourceResponse,
        ) {
            if (!request.isForMainFrame) return
            val statusCode = errorResponse.statusCode
            if (statusCode >= 400) {
                onHistoryChanged(view?.canGoBack() == true)
                onLoadStateChanged(
                    BrowserLoadState.Error(
                        kind = BrowserErrorKind.HTTP,
                        httpStatus = statusCode,
                    ),
                )
            }
        }

        override fun onReceivedSslError(
            view: WebView?,
            handler: SslErrorHandler,
            error: SslError?,
        ) {
            // Never proceed past certificate errors.
            handler.cancel()
            onLoadStateChanged(BrowserLoadState.Error(BrowserErrorKind.TLS))
        }

        override fun onRenderProcessGone(
            view: WebView?,
            detail: RenderProcessGoneDetail?,
        ): Boolean {
            onHistoryChanged(false)
            onLoadStateChanged(BrowserLoadState.Error(BrowserErrorKind.RENDERER))
            return true
        }
    }

    onWebViewCreated(this)
    var initialLoadStarted = false
    fun loadInitialUrlAfterLayout() {
        if (initialLoadStarted || !isAttachedToWindow || width <= 0 || height <= 0) return
        initialLoadStarted = true
        loadUrl(startUrl)
    }
    doOnLayout {
        // Do not navigate from the factory before the native WebView is attached and measured.
        post { loadInitialUrlAfterLayout() }
    }
}

private fun captureSessionToken(view: WebView?) {
    if (view == null || !view.isAttachedToWindow) return
    view.evaluateJavascript(MonitorAuthSession.READ_TOKEN_SCRIPT) { raw ->
        if (view.isAttachedToWindow) {
            MonitorAuthSession.updateFromEvaluation(raw)
        }
    }
}

@Composable
private fun BrowserErrorView(
    kind: BrowserErrorKind,
    httpStatus: Int?,
    onRetry: () -> Unit,
) {
    val message = when (kind) {
        BrowserErrorKind.NETWORK -> stringResource(R.string.browser_error_network)
        BrowserErrorKind.TIMEOUT -> stringResource(R.string.browser_error_timeout)
        BrowserErrorKind.TLS -> stringResource(R.string.browser_error_tls)
        BrowserErrorKind.HTTP -> if (httpStatus != null) {
            stringResource(R.string.browser_error_http, httpStatus)
        } else {
            stringResource(R.string.browser_error_unknown)
        }

        BrowserErrorKind.RENDERER -> stringResource(R.string.browser_error_renderer)
        BrowserErrorKind.UNKNOWN -> stringResource(R.string.browser_error_unknown)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.browser_error_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onRetry) {
            Text(text = stringResource(R.string.browser_retry))
        }
    }
}
