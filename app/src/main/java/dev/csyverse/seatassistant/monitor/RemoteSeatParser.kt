package dev.csyverse.seatassistant.monitor

/**
 * Only whitelisted fields needed for cataloguing and availability are read.
 * User, reservation, and other people's identifiers in the response are deliberately ignored.
 */
internal data class RemoteSeatRecord(
    val id: Int,
    val regionId: Int,
    val seatNumber: String,
    val type: Int,
    val status: Int?,
    val isAvailable: Boolean?,
    val deviceType: String,
)

internal object RemoteSeatParser {
    fun parseVenues(body: String): ProviderResult<List<VenueOption>> =
        parseResponse(body) { root ->
            val array = root["data"].asList() ?: throw JsonParseException("Missing data array")
            buildList {
                for (item in array) {
                    val obj = item.asMap() ?: continue
                    if (obj.optInt("status", 1) == 0) continue
                    val id = obj.optInt("id", 0)
                    val name = obj.optString("name").trim()
                    if (id > 0 && name.isNotEmpty()) add(VenueOption(id, name))
                }
            }
        }

    fun parseRegions(body: String, venueId: Int): ProviderResult<List<RegionOption>> =
        parseResponse(body) { root ->
            val array = root["data"].asList() ?: throw JsonParseException("Missing data array")
            buildList {
                for (item in array) {
                    val obj = item.asMap() ?: continue
                    if (obj.optInt("status", 1) == 0) continue
                    if (obj.optInt("venue_id", venueId) != venueId) continue
                    val id = obj.optInt("id", 0)
                    val rawName = obj.optString("name").trim()
                    if (id <= 0 || rawName.isEmpty()) continue
                    val floor = obj.optInt("floor", 0)
                    val displayName = if (floor > 0) "${floor}F / $rawName" else rawName
                    add(RegionOption(id = id, venueId = venueId, name = displayName))
                }
            }
        }

    fun parseSeats(body: String, regionIdHint: Int? = null): ProviderResult<List<RemoteSeatRecord>> =
        parseResponse(body) { root ->
            val data = root["data"].asMap() ?: throw JsonParseException("Missing data object")
            val array = data["seats"].asList() ?: throw JsonParseException("Missing seats array")
            buildList {
                for (item in array) {
                    val obj = item.asMap() ?: continue
                    val deviceType = obj.optString("device_type")
                    if (deviceType != "seat") continue
                    val id = obj.requireInt("id")
                    val seatNumber = obj.requireString("seat_number")
                    val regionId = if (obj.containsKey("region_id") && obj["region_id"] != null) {
                        obj.requireInt("region_id")
                    } else {
                        regionIdHint ?: -1
                    }
                    val type = obj.optInt("type", 1)
                    val status = (obj["status"] as? Number)?.toInt()
                    val available = obj["is_available"] as? Boolean
                    add(
                        RemoteSeatRecord(
                            id = id,
                            regionId = regionId,
                            seatNumber = seatNumber,
                            type = type,
                            status = status,
                            isAvailable = available,
                            deviceType = deviceType,
                        ),
                    )
                }
            }
        }

    /**
     * Mirrors the original seat page's selectable decision:
     * - status 0 is disabled; is_available=false means occupied for the target interval.
     * - only status=1 with is_available=true and a known normal seat type is offered as AVAILABLE.
     * - type=2 (long-term seat) requires personal eligibility which this public read does not
     *   establish, so it is reported as UNKNOWN rather than guessed.
     * - missing/ill-typed fields or a changed seat number are UNKNOWN, never AVAILABLE.
     */
    fun evaluateSeat(
        records: List<RemoteSeatRecord>,
        targetSeatId: Int,
        targetRegionId: Int,
        expectedSeatNumber: String,
    ): MonitorResult {
        val seat = records.firstOrNull {
            it.id == targetSeatId && it.regionId == targetRegionId
        } ?: return MonitorResult.UNKNOWN
        if (seat.seatNumber != expectedSeatNumber || seat.deviceType != "seat") {
            return MonitorResult.UNKNOWN
        }
        if (seat.status == 0) return MonitorResult.UNAVAILABLE
        val available = seat.isAvailable ?: return MonitorResult.UNKNOWN
        if (!available) return MonitorResult.UNAVAILABLE
        val status = seat.status ?: return MonitorResult.UNKNOWN
        if (status != 1) return MonitorResult.UNAVAILABLE
        if (seat.type == 2) return MonitorResult.UNKNOWN
        return MonitorResult.AVAILABLE
    }

    private fun <T> parseResponse(
        body: String,
        block: (Map<String, Any?>) -> T,
    ): ProviderResult<T> {
        return try {
            val root = SimpleJson.parse(body).asMap()
                ?: return ProviderResult.Failure(MonitorError.INVALID_RESPONSE)
            val code = (root["code"] as? Number)?.toInt()
            val error = when (code) {
                200 -> null
                401, 403 -> MonitorError.AUTH_REQUIRED
                429 -> MonitorError.RATE_LIMITED
                in 500..599 -> MonitorError.SERVER_ERROR
                else -> MonitorError.INVALID_RESPONSE
            }
            if (error != null) {
                ProviderResult.Failure(error)
            } else {
                ProviderResult.Success(block(root))
            }
        } catch (_: JsonParseException) {
            ProviderResult.Failure(MonitorError.INVALID_RESPONSE)
        } catch (_: Exception) {
            ProviderResult.Failure(MonitorError.INVALID_RESPONSE)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun Any?.asMap(): Map<String, Any?>? = this as? Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    private fun Any?.asList(): List<Any?>? = this as? List<Any?>

    private fun Map<String, Any?>.optInt(key: String, default: Int): Int =
        (this[key] as? Number)?.toInt() ?: default

    private fun Map<String, Any?>.requireInt(key: String): Int =
        (this[key] as? Number)?.toInt() ?: throw JsonParseException("Missing/invalid $key")

    private fun Map<String, Any?>.optString(key: String): String =
        this[key] as? String ?: ""

    private fun Map<String, Any?>.requireString(key: String): String =
        this[key] as? String ?: throw JsonParseException("Missing/invalid $key")
}
