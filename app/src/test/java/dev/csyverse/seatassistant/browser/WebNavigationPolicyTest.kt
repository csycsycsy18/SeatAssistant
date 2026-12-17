package dev.csyverse.seatassistant.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebNavigationPolicyTest {
    @Test
    fun targetSiteUsesHttpsAndIsAllowed() {
        assertTrue(isAllowedInApp("https://zw.cqupt.edu.cn/"))
        assertTrue(isAllowedInApp("https://zw.cqupt.edu.cn/seat?date=2026-12-17"))
    }

    @Test
    fun httpsRedirectsOnOtherHostsStayInWebViewForSso() {
        assertTrue(isAllowedInApp("https://ids.example.edu.cn/auth/login"))
        assertTrue(isAllowedInApp("HTTPS://zw.cqupt.edu.cn/"))
        assertTrue(isTargetSite("https://zw.cqupt.edu.cn/#/reserve-seat"))
        assertFalse(isTargetSite("https://ids.example.edu.cn/auth/login"))
    }

    @Test
    fun casHttpCallbackIsUpgradedToHttpsWithoutChangingQueryEncoding() {
        val legacy =
            "http://zw.cqupt.edu.cn/api/auth/cas/callback?client=mobile&ticket=ST-123%2Babc%2Fdef%3D"

        assertEquals(
            "https://zw.cqupt.edu.cn/api/auth/cas/callback?client=mobile&ticket=ST-123%2Babc%2Fdef%3D",
            (navigationDecisionFor(legacy) as NavigationDecision.RewriteToHttps).url,
        )
    }

    @Test
    fun frontendAuthHashRouteIsUpgradedAndFragmentIsPreserved() {
        val legacy =
            "http://zw.cqupt.edu.cn/#/auth/callback?code=one-time-code%2Babc&client=mobile"

        assertEquals(
            "https://zw.cqupt.edu.cn/#/auth/callback?code=one-time-code%2Babc&client=mobile",
            (navigationDecisionFor(legacy) as NavigationDecision.RewriteToHttps).url,
        )
    }

    @Test
    fun httpRewriteAcceptsUppercaseHostAndDefaultPort() {
        val legacy = "HTTP://ZW.CQUPT.EDU.CN:80/api/auth/cas/callback?client=mobile"

        assertEquals(
            "https://zw.cqupt.edu.cn/api/auth/cas/callback?client=mobile",
            (navigationDecisionFor(legacy) as NavigationDecision.RewriteToHttps).url,
        )
    }

    @Test
    fun otherUrlsOnTargetHostAreStillBlockedOverHttp() {
        listOf(
            "http://zw.cqupt.edu.cn/",
            "http://zw.cqupt.edu.cn/api/other?ticket=secret",
            "http://zw.cqupt.edu.cn/api/auth/cas/callback/extra",
            "http://zw.cqupt.edu.cn/#/other?code=abc",
            "http://zw.cqupt.edu.cn:8080/api/auth/cas/callback?client=mobile",
            "http://user:pass@zw.cqupt.edu.cn/api/auth/cas/callback?client=mobile",
        ).forEach { url ->
            assertEquals(url, NavigationDecision.Block, navigationDecisionFor(url))
        }
    }

    @Test
    fun cleartextAndNonWebSchemesAreBlocked() {
        assertFalse(isAllowedInApp("http://zw.cqupt.edu.cn/"))
        assertFalse(isAllowedInApp("http://ids.cqupt.edu.cn/authserver/login"))
        assertFalse(isAllowedInApp("http://zw.cqupt.edu.cn.evil.example/#/auth/callback?code=1"))
        assertFalse(isAllowedInApp("javascript:alert(1)"))
        assertFalse(isAllowedInApp("file:///sdcard/secret.txt"))
        assertFalse(isAllowedInApp("content://example/data"))
        assertFalse(isAllowedInApp("intent://scan/#Intent;scheme=zxing;end"))
    }

    @Test
    fun malformedOrIncompleteUrlsAreBlocked() {
        assertFalse(isAllowedInApp(null))
        assertFalse(isAllowedInApp(""))
        assertFalse(isAllowedInApp("   "))
        assertFalse(isAllowedInApp("https:///missing-host"))
        assertFalse(isAllowedInApp("https://user:pass@zw.cqupt.edu.cn/"))
        assertFalse(isAllowedInApp("not a url"))
    }
}
