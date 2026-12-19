package dev.csyverse.seatassistant.monitor

internal sealed interface BookingOutcome {
    data class Confirmed(
        val reservationId: Long?,
        val message: String?,
    ) : BookingOutcome

    data class Rejected(
        val code: Int?,
        val message: String?,
    ) : BookingOutcome

    data class Failed(
        val error: MonitorError,
        val message: String? = null,
    ) : BookingOutcome
}

internal fun buildReservationRequestBody(config: MonitorConfig): String {
    val start = "${MonitorRules.formatMinutes(config.startMinutes)}:00"
    val end = "${MonitorRules.formatMinutes(config.endMinutes)}:00"
    return """{"seat_id":${config.seatId},"reserve_date":"${config.date}","start_time":"$start","end_time":"$end"}"""
}

internal object ReservationResponseParser {
    fun parseBooking(httpStatus: Int, body: String): BookingOutcome {
        val root = runCatching { SimpleJson.parse(body) as? Map<*, *> }.getOrNull()
        val code = (root?.get("code") as? Number)?.toInt()
        val message = (root?.get("message") as? String)
            ?.replace('\n', ' ')
            ?.trim()
            ?.take(240)
            ?.takeIf { it.isNotEmpty() }

        if (httpStatus in 200..299) {
            return when {
                code == 200 || code == 201 -> BookingOutcome.Confirmed(
                    reservationId = extractReservationId(root?.get("data")),
                    message = message ?: "预约成功",
                )

                code == 401 || code == 403 -> BookingOutcome.Failed(MonitorError.AUTH_REQUIRED, message)
                code == 429 -> BookingOutcome.Failed(MonitorError.RATE_LIMITED, message)
                code != null && code in 400..499 -> BookingOutcome.Rejected(code, message)
                code != null && code in 500..599 -> BookingOutcome.Failed(MonitorError.SERVER_ERROR, message)
                root == null -> BookingOutcome.Failed(MonitorError.INVALID_RESPONSE, message)
                else -> BookingOutcome.Failed(MonitorError.INVALID_RESPONSE, message)
            }
        }

        return when (httpStatus) {
            401, 403 -> BookingOutcome.Failed(MonitorError.AUTH_REQUIRED, message)
            429 -> BookingOutcome.Failed(MonitorError.RATE_LIMITED, message)
            in 400..499 -> BookingOutcome.Rejected(code ?: httpStatus, message)
            in 500..599 -> BookingOutcome.Failed(MonitorError.SERVER_ERROR, message)
            else -> BookingOutcome.Failed(MonitorError.HTTP_ERROR, message)
        }
    }

    private fun extractReservationId(data: Any?): Long? {
        val map = data as? Map<*, *> ?: return null
        (map["id"] as? Number)?.let { return it.toLong() }
        (map["reservation_id"] as? Number)?.let { return it.toLong() }
        val nested = map["reservation"] as? Map<*, *> ?: return null
        return (nested["id"] as? Number)?.toLong()
    }
}
