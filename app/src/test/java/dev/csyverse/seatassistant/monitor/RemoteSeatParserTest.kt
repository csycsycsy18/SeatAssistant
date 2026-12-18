package dev.csyverse.seatassistant.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteSeatParserTest {
    @Test
    fun parsesVenuesAndRegionsFromSuccessfulResponses() {
        val venues = RemoteSeatParser.parseVenues(
            """{"code":200,"message":"成功","data":[
                {"id":1,"name":"文峰图书馆","status":1,"open_time":"08:00:00"},
                {"id":2,"name":"老图书馆","status":1},
                {"id":3,"name":"停用馆","status":0}
            ]}""",
        )
        assertEquals(
            ProviderResult.Success(listOf(VenueOption(1, "文峰图书馆"), VenueOption(2, "老图书馆"))),
            venues,
        )

        val regions = RemoteSeatParser.parseRegions(
            """{"code":200,"message":"成功","data":[
                {"id":23,"venue_id":1,"name":"5FA","floor":5,"status":1},
                {"id":24,"venue_id":1,"name":"5FB","floor":5,"status":1},
                {"id":12,"venue_id":2,"name":"2FA","floor":2,"status":1}
            ]}""",
            venueId = 1,
        )
        assertEquals(
            ProviderResult.Success(
                listOf(
                    RegionOption(23, 1, "5F / 5FA"),
                    RegionOption(24, 1, "5F / 5FB"),
                ),
            ),
            regions,
        )
    }

    @Test
    fun apiErrorCodesAndMalformedBodiesMapToFailures() {
        assertEquals(
            ProviderResult.Failure(MonitorError.AUTH_REQUIRED),
            RemoteSeatParser.parseVenues("""{"code":401,"message":"请先登录"}"""),
        )
        assertEquals(
            ProviderResult.Failure(MonitorError.RATE_LIMITED),
            RemoteSeatParser.parseRegions("""{"code":429,"message":"slow down"}""", 1),
        )
        assertEquals(
            ProviderResult.Failure(MonitorError.SERVER_ERROR),
            RemoteSeatParser.parseSeats("""{"code":500,"message":"error"}"""),
        )
        assertEquals(
            ProviderResult.Failure(MonitorError.INVALID_RESPONSE),
            RemoteSeatParser.parseVenues("not json"),
        )
        assertEquals(
            ProviderResult.Failure(MonitorError.INVALID_RESPONSE),
            RemoteSeatParser.parseSeats("""{"code":200,"message":"ok"}"""),
        )
    }

    @Test
    fun parsesSeatsWithoutRetainingUserOrReservationIdentifiers() {
        val response = """
            {"code":200,"message":"成功","data":{"region":{"id":23,"name":"5FA"},"seats":[
              {"id":4424,"region_id":23,"seat_number":"W-Z5090","type":1,"status":2,"device_type":"seat","is_available":false,"current_user_id":777,"current_reservation_id":888},
              {"id":4425,"region_id":23,"seat_number":"W-Z5091","type":1,"status":1,"device_type":"seat","is_available":true},
              {"id":5000,"region_id":23,"seat_number":"TABLE-1","type":1,"status":1,"device_type":"table","is_available":true}
            ]}}
        """.trimIndent()
        val result = RemoteSeatParser.parseSeats(response)
        val records = (result as ProviderResult.Success).value
        assertEquals(2, records.size)
        assertEquals(
            RemoteSeatRecord(
                id = 4424,
                regionId = 23,
                seatNumber = "W-Z5090",
                type = 1,
                status = 2,
                isAvailable = false,
                deviceType = "seat",
            ),
            records[0],
        )
        assertFalse(records[0].isAvailable!!)
        assertTrue(records[1].isAvailable!!)
    }

    @Test
    fun availabilityMatchesOriginalSelectableRulesAndConservativeUnknowns() {
        fun record(
            id: Int = 1,
            status: Int? = 1,
            available: Boolean? = true,
            type: Int = 1,
            number: String = "W-Z5001",
        ) = RemoteSeatRecord(id, 23, number, type, status, available, "seat")

        assertEquals(MonitorResult.AVAILABLE, RemoteSeatParser.evaluateSeat(listOf(record()), 1, 23, "W-Z5001"))
        assertEquals(
            MonitorResult.UNAVAILABLE,
            RemoteSeatParser.evaluateSeat(listOf(record(available = false)), 1, 23, "W-Z5001"),
        )
        assertEquals(
            MonitorResult.UNAVAILABLE,
            RemoteSeatParser.evaluateSeat(listOf(record(status = 0, available = true)), 1, 23, "W-Z5001"),
        )
        assertEquals(
            MonitorResult.UNAVAILABLE,
            RemoteSeatParser.evaluateSeat(listOf(record(status = 2, available = true)), 1, 23, "W-Z5001"),
        )
        assertEquals(
            MonitorResult.UNAVAILABLE,
            RemoteSeatParser.evaluateSeat(listOf(record(status = 3, available = true)), 1, 23, "W-Z5001"),
        )
        assertEquals(
            MonitorResult.UNKNOWN,
            RemoteSeatParser.evaluateSeat(listOf(record(status = null)), 1, 23, "W-Z5001"),
        )
        assertEquals(
            MonitorResult.UNKNOWN,
            RemoteSeatParser.evaluateSeat(listOf(record(available = null)), 1, 23, "W-Z5001"),
        )
        assertEquals(
            MonitorResult.UNKNOWN,
            RemoteSeatParser.evaluateSeat(listOf(record(type = 2)), 1, 23, "W-Z5001"),
        )
        assertEquals(
            MonitorResult.UNKNOWN,
            RemoteSeatParser.evaluateSeat(listOf(record(number = "W-Z5999")), 1, 23, "W-Z5001"),
        )
        assertEquals(
            MonitorResult.UNKNOWN,
            RemoteSeatParser.evaluateSeat(listOf(record(id = 2)), 1, 23, "W-Z5001"),
        )
        assertEquals(
            MonitorResult.UNKNOWN,
            RemoteSeatParser.evaluateSeat(listOf(record()), 1, 24, "W-Z5001"),
        )
    }

    @Test
    fun parses108SeatSampleAndPreservesKnownStatistics() {
        val seatsJson = buildString {
            append("""{"code":200,"message":"成功","data":{"region":{"id":23},"seats":[""")
            var id = 1000
            fun appendSeat(status: Int, available: Boolean) {
                if (id > 1000) append(',')
                append(
                    """{"id":$id,"region_id":23,"seat_number":"S-$id","type":1,"status":$status,"device_type":"seat","is_available":$available}""",
                )
                id++
            }
            repeat(13) { appendSeat(1, true) }
            repeat(7) { appendSeat(1, false) }
            repeat(66) { appendSeat(2, true) }
            repeat(22) { appendSeat(2, false) }
            append("]}}")
        }
        val records = (RemoteSeatParser.parseSeats(seatsJson) as ProviderResult.Success).value
        assertEquals(108, records.size)
        assertEquals(79, records.count { it.isAvailable == true })
        assertEquals(29, records.count { it.isAvailable == false })
        val availableBySelectableRule = records.count {
            RemoteSeatParser.evaluateSeat(listOf(it), it.id, 23, it.seatNumber) == MonitorResult.AVAILABLE
        }
        // Only status=1 and is_available=true is selectable; status=2 is never treated as available.
        assertEquals(13, availableBySelectableRule)
    }

    @Test
    fun httpStatusMappingCoversReadOnlyFailureModes() {
        assertEquals(null, monitorErrorForHttpStatus(200))
        assertEquals(MonitorError.AUTH_REQUIRED, monitorErrorForHttpStatus(401))
        assertEquals(MonitorError.AUTH_REQUIRED, monitorErrorForHttpStatus(403))
        assertEquals(MonitorError.RATE_LIMITED, monitorErrorForHttpStatus(429))
        assertEquals(MonitorError.HTTP_ERROR, monitorErrorForHttpStatus(404))
        assertEquals(MonitorError.SERVER_ERROR, monitorErrorForHttpStatus(500))
        assertEquals(MonitorError.SERVER_ERROR, monitorErrorForHttpStatus(503))
    }
}
