package dev.utrpanic.dash.ui.currentboardingpoint

import androidx.lifecycle.viewModelScope
import dev.utrpanic.dash.domain.location.UserLocation
import dev.utrpanic.dash.domain.location.UserLocationProvider
import dev.utrpanic.dash.domain.model.*
import dev.utrpanic.dash.domain.repository.*
import dev.utrpanic.dash.ui.boardingpoints.BoardingPointsViewModel
import dev.utrpanic.dash.ui.editboardingpoint.EditBoardingPointViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CurrentBoardingPointViewModelTest {
    private val route = BusRoute(1, "1", ServiceRegion.GYEONGGI)
    private fun point(id: Long) = BoardingPoint(
        "$id", "지점 $id",
        mapOf(BusStop(BusStopId.Gyeonggi(id), "정류장 $id", latitude = 36.0 + id, longitude = 127.0) to setOf(route)),
    )
    private val first = point(1)
    private val second = point(2)

    @Test
    fun initialSelectionUsesOnlyCacheAndLocationButtonUsesLiveFix() = scenario {
        cache = UserLocation(38.0, 127.0)
        model.resolveInitialLocation()
        runCurrent()
        assertEquals(second, model.state.value.currentBoardingPoint)
        assertEquals(second.id, repository.loadConfiguration().currentBoardingPointId)
        assertEquals(0, liveReads)
        requests.single().succeed(60)
        runCurrent()
        assertEquals(second, model.state.value.upcomingBuses.single().boardingPoint)
        model.resolveFromCurrentLocation()
        runCurrent()
        assertEquals(first, model.state.value.currentBoardingPoint)
        assertEquals(1, cacheReads)
        assertEquals(1, liveReads)
        assertEquals(listOf(2L, 1L), requests.map { it.stop.id.stopId })
    }

    @Test
    fun notificationTapPrecedesCachedLocationEvenAfterLoadRetry() = scenario {
        cache = UserLocation(37.0, 127.0)
        failLoading = true
        model.resolveInitialLocation(second.id)
        runCurrent()
        failLoading = false
        model.retry({}, {})
        runCurrent()
        assertEquals(0, cacheReads)
        assertEquals(0, liveReads)
        assertEquals(second.id, repository.loadConfiguration().currentBoardingPointId)
        assertEquals(second, model.state.value.currentBoardingPoint)
        assertEquals(2L, requests.single().stop.id.stopId)
    }

    @Test
    fun warmCardTapWinsOverPendingLocationAndDoesNotRepeatForegroundRefresh() = scenario {
        select(first)
        requests.single().succeed(60)
        runCurrent()
        locationResult = CompletableDeferred()
        model.resolveFromCurrentLocation()
        runCurrent()
        model.openLiveArrivals(second.id)
        runCurrent()
        locationResult!!.complete(location)
        runCurrent()
        assertEquals(second, model.state.value.currentBoardingPoint)
        assertEquals(second.id, repository.loadConfiguration().currentBoardingPointId)
        model.openLiveArrivals(second.id)
        runCurrent()
        assertEquals(listOf(1L, 2L), requests.map { it.stop.id.stopId })
        assertEquals(0, cacheReads)
    }

    @Test
    fun deletedNotificationTargetFallsBackToNormalStartup() = scenario {
        cache = UserLocation(38.0, 127.0)
        model.resolveInitialLocation("deleted")
        runCurrent()
        assertEquals(1, cacheReads)
        assertEquals(0, liveReads)
        assertEquals(second, model.state.value.currentBoardingPoint)
        assertEquals(2L, requests.single().stop.id.stopId)
    }

    @Test
    fun retryingInitialLoadNeverRequestsLiveLocation() = scenario {
        failLoading = true
        model.resolveInitialLocation()
        runCurrent()
        failLoading = false
        model.retry({}, {})
        runCurrent()
        assertEquals(first, model.state.value.currentBoardingPoint)
        assertEquals(1, cacheReads)
        assertEquals(0, liveReads)
        assertEquals(1L, requests.single().stop.id.stopId)
    }

    @Test
    fun selectingByIdSkipsCurrentEmptyAndUnknownPointsAndIgnoresLateArrivals() = scenario {
        val empty = BoardingPoint("empty", "노선 없음", emptyMap())
        val third = point(3).copy(name = second.name)
        val initial = BoardingPointConfiguration(listOf(first, empty, second, third), first.id)
        repository.saveConfiguration(initial)
        model.applyConfiguration(initial)
        runCurrent()
        val savesBefore = saves
        for (id in listOf(first.id, empty.id, "missing")) model.selectBoardingPoint(id)
        runCurrent()
        assertEquals(savesBefore, saves)
        assertEquals(1, requests.size)

        model.selectBoardingPoint(third.id)
        runCurrent()
        assertEquals(savesBefore + 1, saves)
        assertEquals(third.id, repository.loadConfiguration().currentBoardingPointId)
        assertEquals(listOf(1L, 3L), requests.map { it.stop.id.stopId })
        requests[1].succeed(120)
        runCurrent()
        requests[0].succeed(60)
        runCurrent()
        assertEquals(third, model.state.value.upcomingBuses.single().boardingPoint)
    }

    @Test
    fun failedDirectChoiceRetriesExactTargetAfterOldArrivalCompletes() = scenario {
        val third = point(3)
        val initial = BoardingPointConfiguration(listOf(first, second, third), first.id)
        repository.saveConfiguration(initial)
        model.applyConfiguration(initial)
        runCurrent()
        failSaving = true
        model.selectBoardingPoint(third.id)
        runCurrent()
        requests.single().succeed(120)
        runCurrent()
        assertEquals(CurrentBoardingPointFailure.SwitchPoint, model.state.value.failure)
        assertEquals(first, model.state.value.currentBoardingPoint)
        assertFalse(model.state.value.isSwitchingPoint)
        failSaving = false
        model.retry({}, {})
        runCurrent()
        assertEquals(third, model.state.value.currentBoardingPoint)
        assertEquals(listOf(1L, 3L), requests.map { it.stop.id.stopId })
    }

    @Test
    fun switchingStartsNewRequestAndIgnoresLateSuccess() = scenario {
        select(first)
        select(second)
        assertEquals(listOf(1L, 2L), requests.map { it.stop.id.stopId })
        requests[1].succeed(120)
        runCurrent()
        val expected = model.state.value
        requests[0].succeed(60)
        runCurrent()
        assertEquals(expected, model.state.value)
        assertEquals(second, model.state.value.upcomingBuses.single().boardingPoint)
    }

    @Test
    fun staleFailureDoesNotStopCurrentLoadingOrShowError() = scenario {
        select(first)
        model.selectBoardingPoint(second.id)
        runCurrent()
        assertEquals(second, model.state.value.currentBoardingPoint)
        requests[0].result.completeExceptionally(IllegalStateException("old request"))
        runCurrent()
        assertTrue(model.state.value.isRefreshing)
        assertNull(model.state.value.errorMessage)
        requests[1].succeed(120)
        runCurrent()
        assertFalse(model.state.value.isRefreshing)
        assertNull(model.state.value.errorMessage)
    }

    @Test
    fun returningToSamePointRejectsOriginalRequest() = scenario {
        select(first)
        select(second)
        select(first)
        requests[2].succeed(180)
        runCurrent()
        val expected = model.state.value
        requests[0].succeed(60)
        requests[1].succeed(120)
        runCurrent()
        assertEquals(expected, model.state.value)
        assertEquals(180L, model.state.value.upcomingBuses.single().timeUntilArrival.inWholeSeconds)
    }

    @Test
    fun editingCurrentPointReplacesPendingRequest() = scenario {
        select(first)
        val editor = EditBoardingPointViewModel(repository, first)
        editor.removeDraftStop(first.routes.keys.single())
        editor.save { model.applyConfiguration(it) }
        runCurrent()
        assertFalse(model.state.value.isRefreshing)
        assertTrue(model.state.value.upcomingBuses.isEmpty())
        val expected = model.state.value
        requests[0].succeed(60)
        runCurrent()
        assertEquals(expected, model.state.value)
    }

    @Test
    fun relocatingAfterBackgroundRefreshShowsOnlyNewPointArrivals() = scenario {
        select(first)
        requests[0].succeed(60)
        runCurrent()
        assertEquals(first, model.state.value.upcomingBuses.single().boardingPoint)

        // Returning to the foreground starts a refresh for the old point.
        model.refresh()
        runCurrent()
        assertEquals(2, requests.size)
        assertEquals(first, model.state.value.currentBoardingPoint)

        // The location button resolves a different point while that refresh is in flight.
        location = UserLocation(second.centerLatitude!!, second.centerLongitude!!)
        model.resolveFromCurrentLocation()
        runCurrent()
        assertEquals(second, model.state.value.currentBoardingPoint)
        assertTrue(model.state.value.upcomingBuses.isEmpty())
        assertTrue(model.state.value.isRefreshing)
        assertEquals(listOf(1L, 1L, 2L), requests.map { it.stop.id.stopId })

        requests[1].succeed(90)
        runCurrent()
        assertTrue(model.state.value.upcomingBuses.isEmpty())
        assertTrue(model.state.value.isRefreshing)
        requests[2].succeed(120)
        runCurrent()
        assertEquals(second, model.state.value.upcomingBuses.single().boardingPoint)
        assertFalse(model.state.value.isRefreshing)
    }

    @Test
    fun duplicateRefreshIsSkippedAndCurrentFailureIsShown() = scenario {
        select(first)
        model.refresh()
        runCurrent()
        assertEquals(1, requests.size)
        requests[0].result.completeExceptionally(IllegalStateException("current request"))
        runCurrent()
        assertFalse(model.state.value.isRefreshing)
        assertEquals("도착 정보를 불러오지 못했습니다.", model.state.value.errorMessage)
        model.retry({}, {})
        runCurrent()
        assertEquals(2, requests.size)
        requests.last().succeed(180)
        runCurrent()
        assertNull(model.state.value.failure)
    }

    @Test
    fun locationAndSwitchRetriesRepeatFailedOperationWithAnExistingPoint() = scenario {
        select(first)
        requests.single().succeed(60)
        runCurrent()
        location = UserLocation(second.centerLatitude!!, second.centerLongitude!!)
        failLoading = true
        model.resolveFromCurrentLocation()
        runCurrent()
        assertEquals(CurrentBoardingPointFailure.Location, model.state.value.failure)
        failLoading = false
        model.retry({}, {})
        runCurrent()
        assertEquals(second, model.state.value.currentBoardingPoint)

        failLoading = true
        model.selectBoardingPoint(first.id)
        runCurrent()
        assertEquals(CurrentBoardingPointFailure.SwitchPoint, model.state.value.failure)
        failLoading = false
        model.retry({}, {})
        runCurrent()
        assertEquals(first, model.state.value.currentBoardingPoint)
    }

    @Test
    fun openingFailureRetriesRequestedDestination() = scenario {
        failLoading = true
        val retried = mutableListOf<String>()
        model.prepareBoardingPoints(forEditing = true) { error("unexpected success") }
        runCurrent()
        model.retry({ retried += "edit" }, { retried += "list" })
        model.prepareBoardingPoints { error("unexpected success") }
        runCurrent()
        model.retry({ retried += "edit" }, { retried += "list" })
        assertEquals(listOf("edit", "list"), retried)
    }

    @Test
    fun directSelectionOverridesPendingLiveLocationAndPersistsChoice() = scenario {
        select(first)
        requests.single().succeed(60)
        runCurrent()
        locationResult = CompletableDeferred()
        model.resolveFromCurrentLocation()
        runCurrent()
        assertTrue(model.state.value.isLoadingConfiguration)
        assertEquals(1, liveReads)
        model.selectBoardingPoint(second.id)
        runCurrent()
        assertFalse(model.state.value.isLoadingConfiguration)
        assertEquals(second, model.state.value.currentBoardingPoint)
        locationResult!!.complete(location)
        runCurrent()
        assertEquals(second, model.state.value.currentBoardingPoint)
        assertEquals(second.id, repository.loadConfiguration().currentBoardingPointId)
        assertEquals(listOf(1L, 2L), requests.map { it.stop.id.stopId })
    }

    @Test
    fun openingListCancelsPendingLocationBeforeAcceptingManualChoice() = scenario {
        locationResult = CompletableDeferred()
        model.resolveFromCurrentLocation()
        runCurrent()
        var opened: BoardingPointConfiguration? = null
        model.prepareBoardingPoints { opened = it }
        runCurrent()
        assertEquals(first.id, opened?.currentBoardingPointId)
        assertFalse(model.state.value.isLoadingConfiguration)
        select(second)
        locationResult!!.complete(location)
        runCurrent()
        assertEquals(second, model.state.value.currentBoardingPoint)
        assertEquals(second.id, repository.loadConfiguration().currentBoardingPointId)
    }

    private fun scenario(block: suspend Fixture.() -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val fixture = Fixture(this)
        try {
            fixture.block()
        } finally {
            fixture.requests.forEach { it.result.complete(emptyList()) }
            fixture.model.viewModelScope.cancel()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private inner class Fixture(private val scope: TestScope) {
        val requests = mutableListOf<Request>()
        var cache: UserLocation? = null
        var cacheReads = 0
        var liveReads = 0
        var locationResult: CompletableDeferred<UserLocation>? = null
        var location = UserLocation(first.centerLatitude!!, first.centerLongitude!!)
        private var configuration = BoardingPointConfiguration(listOf(first, second), first.id)
        var failLoading = false
        var failSaving = false
        var saves = 0
        val repository = object : BoardingPointRepository {
            override suspend fun loadConfiguration(): BoardingPointConfiguration {
                check(!failLoading)
                return configuration
            }
            override suspend fun saveConfiguration(configuration: BoardingPointConfiguration) {
                check(!failSaving)
                saves++
                this@Fixture.configuration = configuration
            }
        }
        val model = CurrentBoardingPointViewModel(
            boardingPointRepository = repository,
            locationProvider = object : UserLocationProvider {
                override suspend fun lastKnownLocation(): UserLocation? {
                    cacheReads++
                    return cache
                }
                override suspend fun currentLocation(): UserLocation {
                    liveReads++
                    return locationResult?.await() ?: location
                }
            },
            busArrivalRepository = BusArrivalRepository { stop, _ ->
                val request = Request(stop)
                requests += request
                // Simulate an API operation that finishes even after cancellation.
                withContext(NonCancellable) { request.result.await() }
            },
        )

        fun runCurrent() = scope.runCurrent()
        fun select(point: BoardingPoint) {
            BoardingPointsViewModel(repository, configuration).select(point) { model.applyConfiguration(it, forceRefresh = true) }
            runCurrent()
        }
    }

    private inner class Request(val stop: BusStop) {
        val result = CompletableDeferred<List<BusArrival>>()
        fun succeed(seconds: Int) {
            result.complete(listOf(BusArrival(
                stop.id.stopId, route, 1, "",
                BusArrivalPrediction(null, seconds, null, "", null, null, "", null), null,
            )))
        }
    }
}
