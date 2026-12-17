package dev.csyverse.seatassistant.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class PageZoomTest {
    @Test
    fun defaultZoomShrinksThePageWithoutBecomingTiny() {
        assertEquals(80, DEFAULT_PAGE_ZOOM_PERCENT)
    }

    @Test
    fun zoomPercentIsClampedToSupportedRange() {
        assertEquals(MIN_PAGE_ZOOM_PERCENT, normalizePageZoomPercent(10))
        assertEquals(MAX_PAGE_ZOOM_PERCENT, normalizePageZoomPercent(500))
        assertEquals(85, normalizePageZoomPercent(85))
    }
}
