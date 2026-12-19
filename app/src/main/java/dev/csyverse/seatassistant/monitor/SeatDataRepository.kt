package dev.csyverse.seatassistant.monitor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.time.LocalDate
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException

internal interface SeatDataRepository {
    suspend fun loadVenues(): ProviderResult<List<VenueOption>>

    suspend fun loadRegions(venueId: Int): ProviderResult<List<RegionOption>>

    suspend fun loadSeats(
        regionId: Int,
        date: LocalDate,
        startMinutes: Int,
        endMinutes: Int,
    ): ProviderResult<List<SeatOption>>

    suspend fun checkSeat(config: MonitorConfig): ProviderResult<MonitorResult>

    suspend fun submitReservation(
        config: MonitorConfig,
        authToken: String,
    ): BookingOutcome
}

internal fun monitorErrorForHttpStatus(status: Int): MonitorError? = when (status) {
    in 200..299 -> null
    401, 403 -> MonitorError.AUTH_REQUIRED
    429 -> MonitorError.RATE_LIMITED
    in 500..599 -> MonitorError.SERVER_ERROR
    else -> MonitorError.HTTP_ERROR
}

/**
 * Read-only GET client for the same public endpoints used by the original seat page.
 * It sends no cookies or Authorization header and never logs response bodies.
 */
internal class HttpSeatRepository(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 15_000,
) : SeatDataRepository {
    override suspend fun loadVenues(): ProviderResult<List<VenueOption>> =
        request("/api/venues").parseWith(RemoteSeatParser::parseVenues)

    override suspend fun loadRegions(venueId: Int): ProviderResult<List<RegionOption>> =
        request("/api/venues/$venueId/regions").parseWith { body ->
            RemoteSeatParser.parseRegions(body, venueId)
        }

    override suspend fun loadSeats(
        regionId: Int,
        date: LocalDate,
        startMinutes: Int,
        endMinutes: Int,
    ): ProviderResult<List<SeatOption>> =
        requestSeats(regionId, date, startMinutes, endMinutes).parseWith { body ->
            when (val parsed = RemoteSeatParser.parseSeats(body, regionId)) {
                is ProviderResult.Success -> ProviderResult.Success(
                    parsed.value
                        .map { SeatOption(it.id, it.regionId, it.seatNumber, it.type) }
                        .distinctBy { it.id }
                        .sortedWith(compareBy<SeatOption> { it.seatNumber }.thenBy { it.id }),
                )

                is ProviderResult.Failure -> parsed
            }
        }

    override suspend fun checkSeat(config: MonitorConfig): ProviderResult<MonitorResult> =
        requestSeats(
            regionId = config.regionId,
            date = config.date,
            startMinutes = config.startMinutes,
            endMinutes = config.endMinutes,
        ).parseWith { body ->
            when (val parsed = RemoteSeatParser.parseSeats(body, config.regionId)) {
                is ProviderResult.Failure -> parsed
                is ProviderResult.Success -> {
                    val target = parsed.value.firstOrNull {
                        it.id == config.seatId && it.regionId == config.regionId
                    }
                    if (target == null || target.seatNumber != config.seatNumber) {
                        ProviderResult.Failure(MonitorError.SEAT_NOT_FOUND)
                    } else {
                        ProviderResult.Success(
                            RemoteSeatParser.evaluateSeat(
                                records = parsed.value,
                                targetSeatId = config.seatId,
                                targetRegionId = config.regionId,
                                expectedSeatNumber = config.seatNumber,
                            ),
                        )
                    }
                }
            }
        }

    override suspend fun submitReservation(
        config: MonitorConfig,
        authToken: String,
    ): BookingOutcome = withContext(Dispatchers.IO) {
        var connection: HttpsURLConnection? = null
        try {
            val url = URL(baseUrl.trimEnd('/') + "/api/reservations")
            if (!url.protocol.equals("https", ignoreCase = true)) {
                return@withContext BookingOutcome.Failed(MonitorError.UNKNOWN)
            }
            connection = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer $authToken")
                setRequestProperty("User-Agent", "SeatAssistant/1.0")
            }
            val payload = buildReservationRequestBody(config).toByteArray(Charsets.UTF_8)
            connection.setFixedLengthStreamingMode(payload.size)
            connection.outputStream.use { output -> output.write(payload) }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            ReservationResponseParser.parseBooking(status, body)
        } catch (_: SocketTimeoutException) {
            BookingOutcome.Failed(MonitorError.TIMEOUT)
        } catch (_: SSLException) {
            BookingOutcome.Failed(MonitorError.TLS_ERROR)
        } catch (_: UnknownHostException) {
            BookingOutcome.Failed(MonitorError.NETWORK)
        } catch (_: ConnectException) {
            BookingOutcome.Failed(MonitorError.NETWORK)
        } catch (_: IOException) {
            BookingOutcome.Failed(MonitorError.NETWORK)
        } catch (_: Exception) {
            BookingOutcome.Failed(MonitorError.UNKNOWN)
        } finally {
            connection?.disconnect()
        }
    }

    private suspend fun requestSeats(
        regionId: Int,
        date: LocalDate,
        startMinutes: Int,
        endMinutes: Int,
    ): ProviderResult<String> {
        val start = encode(formatApiTime(startMinutes))
        val end = encode(formatApiTime(endMinutes))
        val day = encode(date.toString())
        return request("/api/seats/region/$regionId?date=$day&start_time=$start&end_time=$end")
    }

    private suspend fun request(path: String): ProviderResult<String> =
        withContext(Dispatchers.IO) {
            var connection: HttpsURLConnection? = null
            try {
                val url = URL(baseUrl.trimEnd('/') + path)
                if (!url.protocol.equals("https", ignoreCase = true)) {
                    return@withContext ProviderResult.Failure(MonitorError.UNKNOWN)
                }
                connection = (url.openConnection() as HttpsURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "SeatAssistant/1.0")
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val error = monitorErrorForHttpStatus(status)
                if (error == null) {
                    ProviderResult.Success(body)
                } else {
                    ProviderResult.Failure(error)
                }
            } catch (_: SocketTimeoutException) {
                ProviderResult.Failure(MonitorError.TIMEOUT)
            } catch (_: SSLException) {
                ProviderResult.Failure(MonitorError.TLS_ERROR)
            } catch (_: UnknownHostException) {
                ProviderResult.Failure(MonitorError.NETWORK)
            } catch (_: ConnectException) {
                ProviderResult.Failure(MonitorError.NETWORK)
            } catch (_: IOException) {
                ProviderResult.Failure(MonitorError.NETWORK)
            } catch (_: Exception) {
                ProviderResult.Failure(MonitorError.UNKNOWN)
            } finally {
                connection?.disconnect()
            }
        }

    private inline fun <T> ProviderResult<String>.parseWith(
        block: (String) -> ProviderResult<T>,
    ): ProviderResult<T> = when (this) {
        is ProviderResult.Success -> block(value)
        is ProviderResult.Failure -> this
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun formatApiTime(minutes: Int): String =
        String.format(Locale.ROOT, "%02d:%02d:00", minutes / 60, minutes % 60)

    private companion object {
        const val DEFAULT_BASE_URL = "https://zw.cqupt.edu.cn"
    }
}
