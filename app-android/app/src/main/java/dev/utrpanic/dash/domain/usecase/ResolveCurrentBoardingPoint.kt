package dev.utrpanic.dash.domain.usecase

import dev.utrpanic.dash.domain.location.UserLocation
import dev.utrpanic.dash.domain.location.UserLocationProvider
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.domain.repository.BoardingPointRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class ResolveCurrentBoardingPoint(
    private val repository: BoardingPointRepository,
    private val locationProvider: UserLocationProvider,
) {
    suspend operator fun invoke(
        useLastKnownLocation: Boolean = false,
        livePointId: String? = null,
    ): CurrentBoardingPointResolution {
        val configuration = repository.loadConfiguration()
        val livePoint = configuration.boardingPoints.firstOrNull { it.id == livePointId && it.hasSelectedRoutes }
        if (livePoint != null) {
            if (configuration.currentBoardingPointId != livePoint.id) {
                repository.saveConfiguration(configuration.copy(currentBoardingPointId = livePoint.id))
            }
            return CurrentBoardingPointResolution(livePoint, SelectionSource.LIVE_ARRIVALS)
        }
        val location = try {
            if (useLastKnownLocation) locationProvider.lastKnownLocation() else locationProvider.currentLocation()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        currentCoroutineContext().ensureActive()
        val nearest = location?.takeIf {
            it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0
        }?.let { nearestValidPoint(configuration.boardingPoints, it) }
        if (nearest != null) {
            if (configuration.currentBoardingPointId != nearest.id) {
                repository.saveConfiguration(configuration.copy(currentBoardingPointId = nearest.id))
            }
            val source = if (useLastKnownLocation) SelectionSource.LAST_KNOWN_LOCATION else SelectionSource.CURRENT_LOCATION
            return CurrentBoardingPointResolution(nearest, source)
        }

        val stored = configuration.boardingPoints.firstOrNull {
            it.id == configuration.currentBoardingPointId
        }
        return CurrentBoardingPointResolution(stored, SelectionSource.STORED_FALLBACK)
    }

    private fun nearestValidPoint(
        points: List<BoardingPoint>,
        location: UserLocation,
    ): BoardingPoint? = points.asSequence()
        .filter(BoardingPoint::hasSelectedRoutes)
        .filter { it.centerLatitude != null && it.centerLongitude != null }
        .minByOrNull { point ->
            distanceSquared(
                location.latitude,
                location.longitude,
                requireNotNull(point.centerLatitude),
                requireNotNull(point.centerLongitude),
            )
        }

    private fun distanceSquared(
        firstLatitude: Double,
        firstLongitude: Double,
        secondLatitude: Double,
        secondLongitude: Double,
    ): Double {
        val latitudeDelta = Math.toRadians(secondLatitude - firstLatitude)
        val longitudeDelta = Math.toRadians(secondLongitude - firstLongitude)
        val firstLatitudeRadians = Math.toRadians(firstLatitude)
        val secondLatitudeRadians = Math.toRadians(secondLatitude)
        val haversine = sin(latitudeDelta / 2).pow(2) +
            cos(firstLatitudeRadians) * cos(secondLatitudeRadians) * sin(longitudeDelta / 2).pow(2)
        return asin(sqrt(haversine)).pow(2)
    }
}

data class CurrentBoardingPointResolution(
    val boardingPoint: BoardingPoint?,
    val source: SelectionSource,
)

enum class SelectionSource {
    LIVE_ARRIVALS,
    CURRENT_LOCATION,
    LAST_KNOWN_LOCATION,
    STORED_FALLBACK,
}
