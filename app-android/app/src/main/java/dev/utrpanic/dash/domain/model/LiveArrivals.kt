package dev.utrpanic.dash.domain.model

import java.time.Instant

internal data class LiveArrivalRow(
    val routeNumber: String,
    val arrivalEpochMillis: Long,
    val remainingMinutes: Int,
    val isTimer: Boolean,
)

internal data class LiveArrivalsFrame(
    val rows: List<LiveArrivalRow>,
    val nextUpdateAt: Long,
    val expiresAt: Long,
)

internal class LiveArrivals(
    point: BoardingPoint,
    updatedAt: Instant,
    buses: List<UpcomingBus>,
) {
    val pointId = point.id
    val pointName = point.name
    private val updatedAtEpochMillis = updatedAt.toEpochMilli()

    // Select once at query time. Expired buses never make room for a fourth prediction.
    private val arrivals = buses.filter {
        it.boardingPoint.id == point.id && it.timeUntilArrival.inWholeMilliseconds > 0
    }
        .sortedByArrival().take(3).map {
            it.busRoute.number to updatedAtEpochMillis + it.timeUntilArrival.inWholeMilliseconds
        }
    val initialRouteNumbers = arrivals.map { it.first }

    fun frameAt(now: Long): LiveArrivalsFrame? {
        val lastArrival = arrivals.lastOrNull()?.second ?: return null
        val expiresAt = minOf(lastArrival, updatedAtEpochMillis + 600_000L)
        if (now !in updatedAtEpochMillis until expiresAt) return null
        val upcoming = arrivals.dropWhile { it.second <= now }
        var nextUpdate = minOf(expiresAt, upcoming.first().second)
        val rows = upcoming.mapIndexed { index, (routeNumber, arrival) ->
            val remaining = arrival - now
            val minutes = (remaining / 60_000).toInt()
            if (index > 0 && remaining >= 60_000) {
                // Exactly 60 seconds still reads "1분". Change only after that boundary.
                nextUpdate = minOf(nextUpdate, now + remaining % 60_000 + 1)
            }
            LiveArrivalRow(routeNumber, arrival, minutes, index == 0)
        }
        return LiveArrivalsFrame(rows, nextUpdate, expiresAt)
    }
}
