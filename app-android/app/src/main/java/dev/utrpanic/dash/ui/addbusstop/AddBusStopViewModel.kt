package dev.utrpanic.dash.ui.addbusstop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.utrpanic.dash.domain.location.UserLocationProvider
import dev.utrpanic.dash.domain.model.BusRoute
import dev.utrpanic.dash.domain.model.BusStop
import dev.utrpanic.dash.domain.repository.BusRouteRepository
import dev.utrpanic.dash.domain.repository.BusStopRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddBusStopUiState(
    val query: String = "",
    val availableStops: List<BusStop> = emptyList(),
    val selectedStop: BusStop? = null,
    val selectedStopRoutes: List<BusRoute> = emptyList(),
    val isLoadingStops: Boolean = false,
    val isLoadingStopRoutes: Boolean = false,
    val stopLoadErrorMessage: String? = null,
    val didStopRoutesFail: Boolean = false,
)

class AddBusStopViewModel(
    private val locationProvider: UserLocationProvider,
    private val busStopRepository: BusStopRepository,
    private val busRouteRepository: BusRouteRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(AddBusStopUiState())
    val state = mutableState.asStateFlow()
    private var searchJob: Job? = null
    private var routesJob: Job? = null

    init {
        updateStopQuery("")
    }

    fun updateStopQuery(query: String) {
        searchJob?.cancel()
        routesJob?.cancel()
        mutableState.value = AddBusStopUiState(query = query, isLoadingStops = true)
        searchJob = viewModelScope.launch {
            try {
                val stops = if (query.isBlank()) {
                    val location = locationProvider.currentLocation()
                    ensureActive()
                    busStopRepository.fetchNearbyStops(location.latitude, location.longitude)
                } else {
                    delay(350)
                    busStopRepository.searchStops(query)
                }
                ensureActive()
                mutableState.update { it.copy(availableStops = stops.take(26), isLoadingStops = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                ensureActive()
                val message = if (query.isBlank()) {
                    "현재 위치의 정류장을 불러오지 못했습니다. 검색은 사용할 수 있습니다."
                } else {
                    "정류장 정보를 불러오지 못했습니다."
                }
                mutableState.update { it.copy(isLoadingStops = false, stopLoadErrorMessage = message) }
            }
        }
    }

    fun selectStop(stop: BusStop) {
        routesJob?.cancel()
        mutableState.update {
            it.copy(selectedStop = stop, selectedStopRoutes = emptyList(), isLoadingStopRoutes = true, didStopRoutesFail = false)
        }
        routesJob = viewModelScope.launch {
            val routes = try {
                busRouteRepository.fetchRoutes(stop)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                ensureActive()
                mutableState.update { it.copy(isLoadingStopRoutes = false, didStopRoutesFail = true) }
                return@launch
            }
            ensureActive()
            mutableState.update { it.copy(selectedStopRoutes = routes, isLoadingStopRoutes = false) }
        }
    }

    fun retrySelectedStopRoutes() {
        state.value.selectedStop?.let(::selectStop)
    }
}
