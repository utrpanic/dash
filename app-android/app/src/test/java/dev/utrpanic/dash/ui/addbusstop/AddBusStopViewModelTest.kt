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
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddBusStopViewModelTest {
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
