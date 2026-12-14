package dev.utrpanic.dash.domain.usecase

import dev.utrpanic.dash.domain.location.UserLocation
import dev.utrpanic.dash.domain.location.UserLocationProvider
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.domain.model.BoardingPointConfiguration
import dev.utrpanic.dash.domain.model.BusRoute
import dev.utrpanic.dash.domain.model.BusStop
import dev.utrpanic.dash.domain.model.BusStopId
import dev.utrpanic.dash.domain.model.ServiceRegion
import dev.utrpanic.dash.domain.repository.BoardingPointRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ResolveCurrentBoardingPointTest {
    @Test
    fun invalidOrUnavailableCachedLocationUsesStoredPointWithoutLiveRequest() = runTest {
        val first = point("first", 37.0, 127.0)
        val second = point("second", 37.02, 127.0)
        val configuration = BoardingPointConfiguration(listOf(first, second), first.id)
        val caches = listOf<() -> UserLocation?>(
            { null },
            { UserLocation(91.0, 127.0) },
            { UserLocation(37.0, Double.NaN) },
            { throw SecurityException() },
        )
        for (cache in caches) {
            var liveRequests = 0
            val provider = object : UserLocationProvider {
                override suspend fun lastKnownLocation() = cache()
                override suspend fun currentLocation(): UserLocation {
                    liveRequests++
                    return UserLocation(37.02, 127.0)
                }
            }
            val resolve = ResolveCurrentBoardingPoint(FakeRepository(configuration), provider)
            val result = resolve(useLastKnownLocation = true)
            assertEquals(first, result.boardingPoint)
            assertEquals(SelectionSource.STORED_FALLBACK, result.source)
            assertEquals(0, liveRequests)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun slowLocationWaitsForNearestPointInsteadOfFallingBack() = runTest {
        val stored = point("stored", 37.0, 127.0)
        val near = point("near", 37.5, 126.9)
        val repository = FakeRepository(BoardingPointConfiguration(listOf(stored, near), stored.id))
        val resolution = async {
            ResolveCurrentBoardingPoint(repository) {
                delay(10_000)
                UserLocation(37.5001, 126.9001)
            }()
        }

        advanceTimeBy(5_001)
        runCurrent()
        assertFalse(resolution.isCompleted)
        assertNull(repository.saved)

        advanceTimeBy(4_999)
        runCurrent()
        val result = resolution.await()
        assertEquals(near, result.boardingPoint)
        assertEquals(SelectionSource.CURRENT_LOCATION, result.source)
        assertEquals(near.id, repository.saved?.currentBoardingPointId)
    }

    @Test
    fun currentLocationAlwaysOverridesStoredSelection() = runBlocking {
        val far = point("far", 37.0, 127.0)
        val near = point("near", 37.5, 126.9)
        val repository = FakeRepository(BoardingPointConfiguration(listOf(far, near), far.id))

        val result = ResolveCurrentBoardingPoint(repository) { UserLocation(37.5001, 126.9001) }()

        assertEquals(near, result.boardingPoint)
        assertEquals(SelectionSource.CURRENT_LOCATION, result.source)
        assertEquals(near.id, repository.saved?.currentBoardingPointId)
    }

    @Test
    fun pointsWithoutSelectedRoutesAreExcludedFromAutomaticSelection() = runBlocking {
        val invalid = point("invalid", 37.5, 126.9, hasRoutes = false)
        val valid = point("valid", 37.6, 127.0)
        val repository = FakeRepository(BoardingPointConfiguration(listOf(invalid, valid), invalid.id))

        val result = ResolveCurrentBoardingPoint(repository) { UserLocation(37.5, 126.9) }()

        assertEquals(valid, result.boardingPoint)
    }

    @Test
    fun locationFailureFallsBackToStoredSelectionWithoutSaving() = runBlocking {
        val stored = point("stored", 37.0, 127.0)
        val repository = FakeRepository(BoardingPointConfiguration(listOf(stored), stored.id))

        val result = ResolveCurrentBoardingPoint(repository, UserLocationProvider { throw SecurityException() })()

        assertEquals(stored, result.boardingPoint)
        assertEquals(SelectionSource.STORED_FALLBACK, result.source)
        assertNull(repository.saved)
    }

    private fun point(id: String, latitude: Double, longitude: Double, hasRoutes: Boolean = true): BoardingPoint {
        val stop = BusStop(BusStopId.Seoul(id.hashCode().toLong(), id), id, latitude = latitude, longitude = longitude)
        val routes = if (hasRoutes) setOf(BusRoute(1, "1", ServiceRegion.SEOUL)) else emptySet()
        return BoardingPoint(id, id, mapOf(stop to routes))
    }

    private class FakeRepository(private var configuration: BoardingPointConfiguration) : BoardingPointRepository {
        var saved: BoardingPointConfiguration? = null
        override suspend fun loadConfiguration() = configuration
        override suspend fun saveConfiguration(configuration: BoardingPointConfiguration) {
            saved = configuration
            this.configuration = configuration
        }
    }
}
