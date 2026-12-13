package dev.utrpanic.dash.ui.addbusstop

import androidx.lifecycle.viewModelScope
import dev.utrpanic.dash.domain.location.UserLocation
import dev.utrpanic.dash.domain.model.BusStop
import dev.utrpanic.dash.domain.model.BusStopId
import dev.utrpanic.dash.domain.repository.BusStopRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddBusStopViewModelTest {
    @Test
    fun retryDistinguishesEmptySuccessFromFailureForTheSelectedStop() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val stop = BusStop(BusStopId.Gyeonggi(1), "강남역", latitude = 37.5, longitude = 127.0)
        val stops = object : BusStopRepository {
            override suspend fun searchStops(query: String) = listOf(stop)
            override suspend fun fetchNearbyStops(latitude: Double, longitude: Double) = listOf(stop)
        }
        val requests = mutableListOf<BusStop>()
        val model = AddBusStopViewModel({ UserLocation(37.5, 127.0) }, stops) { requested ->
            requests.add(requested)
            if (requests.size == 1) error("temporary failure")
            emptyList()
        }
        try {
            model.selectStop(stop)
            assertTrue(model.state.value.isLoadingStopRoutes)
            runCurrent()
            assertTrue(model.state.value.didStopRoutesFail)
            assertFalse(model.state.value.isLoadingStopRoutes)
            model.retrySelectedStopRoutes()
            assertTrue(model.state.value.isLoadingStopRoutes)
            assertFalse(model.state.value.didStopRoutesFail)
            runCurrent()
            assertEquals(listOf(stop, stop), requests)
            assertEquals(stop, model.state.value.selectedStop)
            assertTrue(model.state.value.selectedStopRoutes.isEmpty())
            assertFalse(model.state.value.isLoadingStopRoutes)
            assertFalse(model.state.value.didStopRoutesFail)
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun lateNearbyResponseDoesNotReplaceSearchResults() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val nearby = CompletableDeferred<List<BusStop>>()
        val found = BusStop(BusStopId.Gyeonggi(1), "강남역", latitude = 37.5, longitude = 127.0)
        val stops = object : BusStopRepository {
            override suspend fun searchStops(query: String) = listOf(found)
            override suspend fun fetchNearbyStops(latitude: Double, longitude: Double) =
                withContext(NonCancellable) { nearby.await() }
        }
        val model = AddBusStopViewModel({ UserLocation(37.5, 127.0) }, stops, { emptyList() })
        try {
            runCurrent()
            model.updateStopQuery("강남")
            advanceTimeBy(350)
            runCurrent()
            assertEquals(listOf(found), model.state.value.availableStops)
            nearby.complete(emptyList())
            runCurrent()
            assertEquals(listOf(found), model.state.value.availableStops)
        } finally {
            nearby.complete(emptyList())
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }
}
