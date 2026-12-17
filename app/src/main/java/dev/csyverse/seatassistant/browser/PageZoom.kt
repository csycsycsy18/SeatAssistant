package dev.csyverse.seatassistant.browser

/** Browser-like page zoom applied by adjusting the layout viewport, not pinch magnification. */
internal const val DEFAULT_PAGE_ZOOM_PERCENT = 80
internal const val MIN_PAGE_ZOOM_PERCENT = 50
internal const val MAX_PAGE_ZOOM_PERCENT = 150

internal fun normalizePageZoomPercent(percent: Int): Int =
    percent.coerceIn(MIN_PAGE_ZOOM_PERCENT, MAX_PAGE_ZOOM_PERCENT)
