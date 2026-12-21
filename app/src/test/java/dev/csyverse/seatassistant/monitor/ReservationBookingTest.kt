package dev.csyverse.seatassistant.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReservationBookingTest {
    private val config = MonitorConfig(
        venueId = 1,
        venueName = "文峰图书馆",
        regionId = 12,
        regionName = "2F / 2FA",
        seatId = 1234,
        seatNumber = "W-Z2062",
        date = LocalDate.of(2026, 12, 19),
        startMinutes = 9 * 60,
        endMinutes = 12 * 60,
        intervalSeconds = 60,
    )

    @Test
    fun requestBodyMatchesOfficialReservationPayload() {
        assertEquals(
            """{"seat_id":1234,"reserve_date":"2026-12-19","start_time":"09:00:00","end_time":"12:00:00"}""",
            buildReservationRequestBody(config),
        )
    }

    @Test
    fun confirmedResponseExtractsReservationIdAndMessage() {
        val outcome = ReservationResponseParser.parseBooking(
            200,
            """{"code":200,"message":"预约成功","data":{"id":98765,"seat_id":1234}}""",
        )
        assertEquals(BookingOutcome.Confirmed(98765L, "预约成功"), outcome)
    }

    @Test
    fun createdResponseAndNestedReservationIdAreAccepted() {
        val outcome = ReservationResponseParser.parseBooking(
            201,
            """{"code":201,"message":"created","data":{"reservation":{"id":42}}}""",
        )
        assertEquals(BookingOutcome.Confirmed(42L, "created"), outcome)
    }

    @Test
    fun applicationLevelRejectionKeepsServerMessage() {
        assertEquals(
            BookingOutcome.Rejected(400, "该座位已被预约"),
            ReservationResponseParser.parseBooking(200, """{"code":400,"message":"该座位已被预约","data":null}"""),
        )
    }

    @Test
    fun httpClientRejectionsAreDefiniteAndDoNotBecomeUnknown() {
        val conflict = ReservationResponseParser.parseBooking(409, """{"message":"当前已有未结束的预约"}""")
        assertEquals(BookingOutcome.Rejected(409, "当前已有未结束的预约"), conflict)
        val badRequest = ReservationResponseParser.parseBooking(400, "Bad Request")
        assertEquals(BookingOutcome.Rejected(400, null), badRequest)
    }

    @Test
    fun authRateLimitAndServerFailuresAreClassified() {
        assertEquals(
            BookingOutcome.Failed(MonitorError.AUTH_REQUIRED, "未登录"),
            ReservationResponseParser.parseBooking(401, """{"message":"未登录"}"""),
        )
        assertEquals(
            BookingOutcome.Failed(MonitorError.RATE_LIMITED, "请求过于频繁"),
            ReservationResponseParser.parseBooking(429, """{"message":"请求过于频繁"}"""),
        )
        assertEquals(
            BookingOutcome.Failed(MonitorError.SERVER_ERROR, "internal error"),
            ReservationResponseParser.parseBooking(500, """{"message":"internal error"}"""),
        )
    }

    @Test
    fun unexpectedRedirectOrNonStandardStatusIsUnknownHttpError() {
        assertEquals(
            BookingOutcome.Failed(MonitorError.HTTP_ERROR, null),
            ReservationResponseParser.parseBooking(302, ""),
        )
        assertEquals(
            BookingOutcome.Failed(MonitorError.HTTP_ERROR, null),
            ReservationResponseParser.parseBooking(304, ""),
        )
    }

    @Test
    fun malformedSuccessBodyIsUnknownRatherThanConfirmed() {
        val outcome = ReservationResponseParser.parseBooking(200, "<html>not json</html>")
        assertTrue(outcome is BookingOutcome.Failed)
        assertEquals(MonitorError.INVALID_RESPONSE, (outcome as BookingOutcome.Failed).error)
        assertNull((ReservationResponseParser.parseBooking(200, "{}") as BookingOutcome.Failed).message)
    }

    @Test
    fun sessionTokenCaptureDecodesOnlyInMemoryString() {
        MonitorAuthSession.updateFromEvaluation("\"token-value\"")
        assertEquals("token-value", MonitorAuthSession.currentToken())
        MonitorAuthSession.updateFromEvaluation("\"\"")
        assertNull(MonitorAuthSession.currentToken())
        MonitorAuthSession.updateFromEvaluation("null")
        assertNull(MonitorAuthSession.currentToken())
        MonitorAuthSession.updateFromEvaluation("not-json")
        assertNull(MonitorAuthSession.currentToken())
    }
}
