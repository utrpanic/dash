package dev.utrpanic.dash.ui.selectbusroutes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.utrpanic.dash.domain.model.BusRoute
import dev.utrpanic.dash.domain.model.BusRouteNaturalComparator
import dev.utrpanic.dash.domain.model.BusStop
import dev.utrpanic.dash.domain.repository.BusRouteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SelectBusRoutesUiState(
    val busStop: BusStop,
    val routeOptions: List<BusRoute>,
    val selectedRoutes: Set<BusRoute>,
    val isLoadingRoutes: Boolean = true,
    val routeLoadErrorMessage: String? = null,
)

class SelectBusRoutesViewModel(
    stop: BusStop,
    selectedRoutes: Set<BusRoute>,
    private val busRouteRepository: BusRouteRepository,
) : ViewModel() {
    private val storedRoutes = selectedRoutes.distinctBy { it.region to it.id }
    private val mutableState = MutableStateFlow(
        SelectBusRoutesUiState(
            busStop = stop,
            routeOptions = storedRoutes.sortedWith(BusRouteNaturalComparator),
            selectedRoutes = storedRoutes.toSet(),
        ),
    )
    val state = mutableState.asStateFlow()
    private var fetchJob: Job? = null

    init {
        retryRouteOptions()
    }

    fun retryRouteOptions() {
        fetchJob?.cancel()
        mutableState.update { it.copy(isLoadingRoutes = true, routeLoadErrorMessage = null) }
        fetchJob = viewModelScope.launch {
            try {
                val fetched = busRouteRepository.fetchRoutes(state.value.busStop)
                ensureActive()
                val candidates = (fetched + storedRoutes).distinctBy { it.region to it.id }
                    .sortedWith(BusRouteNaturalComparator)
                mutableState.update { current ->
                    val selectedIds = current.selectedRoutes.map { it.region to it.id }.toSet()
                    current.copy(
                        routeOptions = candidates,
                        selectedRoutes = candidates.filter { (it.region to it.id) in selectedIds }.toSet(),
                        isLoadingRoutes = false,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                ensureActive()
                mutableState.update {
                    it.copy(isLoadingRoutes = false, routeLoadErrorMessage = "버스 노선을 불러오지 못했습니다.")
                }
            }
        }
    }

    fun toggleRoute(route: BusRoute) {
        mutableState.update {
            val selected = if (route in it.selectedRoutes) it.selectedRoutes - route else it.selectedRoutes + route
            it.copy(selectedRoutes = selected)
        }
    }
}
