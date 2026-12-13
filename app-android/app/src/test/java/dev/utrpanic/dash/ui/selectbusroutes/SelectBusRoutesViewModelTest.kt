package dev.utrpanic.dash.ui.selectbusroutes

import androidx.lifecycle.viewModelScope
import dev.utrpanic.dash.domain.model.BusRoute
import dev.utrpanic.dash.domain.model.BusStop
import dev.utrpanic.dash.domain.model.BusStopId
import dev.utrpanic.dash.domain.model.ServiceRegion
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SelectBusRoutesViewModelTest {
    @Test
    fun refreshedRouteNamesMatchSavedSelectionAndPreservePendingEdits() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val stop = BusStop(BusStopId.Gyeonggi(1), "정류장", latitude = 37.5, longitude = 127.0)
        val saved = BusRoute(1, "100", ServiceRegion.GYEONGGI)
        val removed = BusRoute(2, "101", ServiceRegion.GYEONGGI)
        val updated = saved.copy(number = "110")
        val response = CompletableDeferred<List<BusRoute>>()
        val model = SelectBusRoutesViewModel(stop, setOf(saved, removed)) { response.await() }
        try {
            runCurrent()
            model.toggleRoute(removed)
            response.complete(listOf(updated))
            runCurrent()
            assertEquals(setOf(updated), model.state.value.selectedRoutes)
            assertEquals(setOf(updated, removed), model.state.value.routeOptions.toSet())
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }
}
