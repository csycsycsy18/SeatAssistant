package dev.csyverse.seatassistant.monitor

private data class MockSeatOption(
    val id: Int,
    val regionId: Int,
    val seatNumber: String,
    val mockAvailable: Boolean,
)

/** Local-only sample data for Batch B. No network request reads or changes this catalog. */
internal object MockMonitorData {
    val venues = listOf(
        VenueOption(id = 1, name = "文峰图书馆"),
        VenueOption(id = 2, name = "老图书馆"),
    )

    val regions = listOf(
        RegionOption(id = 101, venueId = 1, name = "5F / 5FA"),
        RegionOption(id = 102, venueId = 1, name = "5F / 5FB"),
        RegionOption(id = 103, venueId = 1, name = "4F / 4FA"),
        RegionOption(id = 201, venueId = 2, name = "2F / 2FA"),
    )

    private val mockSeats = listOf(
        MockSeatOption(id = 1001, regionId = 101, seatNumber = "W-Z5089", mockAvailable = false),
        MockSeatOption(id = 1002, regionId = 101, seatNumber = "W-Z5090", mockAvailable = true),
        MockSeatOption(id = 1003, regionId = 101, seatNumber = "W-Z5102", mockAvailable = true),
        MockSeatOption(id = 1004, regionId = 101, seatNumber = "W-Z5103", mockAvailable = false),
        MockSeatOption(id = 1011, regionId = 102, seatNumber = "W-Z5150", mockAvailable = true),
        MockSeatOption(id = 1012, regionId = 102, seatNumber = "W-Z5151", mockAvailable = false),
        MockSeatOption(id = 1021, regionId = 103, seatNumber = "W-Z4050", mockAvailable = true),
        MockSeatOption(id = 1022, regionId = 103, seatNumber = "W-Z4051", mockAvailable = true),
        MockSeatOption(id = 2001, regionId = 201, seatNumber = "L-2F-001", mockAvailable = true),
        MockSeatOption(id = 2002, regionId = 201, seatNumber = "L-2F-002", mockAvailable = false),
    )

    fun venue(venueId: Int): VenueOption? = venues.firstOrNull { it.id == venueId }

    fun region(regionId: Int): RegionOption? = regions.firstOrNull { it.id == regionId }

    fun regionsForVenue(venueId: Int): List<RegionOption> =
        regions.filter { it.venueId == venueId }

    fun seatsForRegion(regionId: Int): List<SeatOption> =
        mockSeats.filter { it.regionId == regionId }.map {
            SeatOption(id = it.id, regionId = it.regionId, seatNumber = it.seatNumber, type = 1)
        }

    fun check(seatId: Int, regionId: Int): MonitorResult {
        val seat = mockSeats.firstOrNull { it.id == seatId } ?: return MonitorResult.UNKNOWN
        if (seat.regionId != regionId) return MonitorResult.UNKNOWN
        return if (seat.mockAvailable) MonitorResult.AVAILABLE else MonitorResult.UNAVAILABLE
    }
}
