package dev.utrpanic.dash.ui.currentboardingpoint

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.utrpanic.dash.domain.location.UserLocationProvider
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.domain.model.BoardingPointConfiguration
import dev.utrpanic.dash.domain.model.UpcomingBus
import dev.utrpanic.dash.domain.repository.BoardingPointRepository
import dev.utrpanic.dash.domain.repository.BusArrivalRepository
import dev.utrpanic.dash.domain.usecase.FetchUpcomingBuses
import dev.utrpanic.dash.domain.usecase.ResolveCurrentBoardingPoint
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CurrentBoardingPointUiState(
    val isLoadingConfiguration: Boolean = true,
    val currentBoardingPoint: BoardingPoint? = null,
    val upcomingBuses: List<UpcomingBus> = emptyList(),
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val lastUpdatedAt: Instant? = null,
    val boardingPoints: List<BoardingPoint> = emptyList(),
)

class CurrentBoardingPointViewModel(
    private val boardingPointRepository: BoardingPointRepository,
    locationProvider: UserLocationProvider,
    busArrivalRepository: BusArrivalRepository,
) : ViewModel() {
    private val resolveCurrent = ResolveCurrentBoardingPoint(boardingPointRepository, locationProvider)
    private val fetchUpcoming = FetchUpcomingBuses(busArrivalRepository)
    private val mutableState = MutableStateFlow(CurrentBoardingPointUiState())
    val state: StateFlow<CurrentBoardingPointUiState> = mutableState.asStateFlow()
    private var refreshJob: Job? = null
    private var refreshRequestId = 0L
    private var locationJob: Job? = null
    private var switchJob: Job? = null
    private var openingJob: Job? = null

    fun resolveFromCurrentLocation() {
        if (openingJob?.isActive == true || switchJob?.isActive == true || locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            mutableState.update { it.copy(isLoadingConfiguration = true, errorMessage = null) }
            try {
                val resolution = resolveCurrent()
                val configuration = boardingPointRepository.loadConfiguration()
                ensureActive()
                mutableState.update {
                    it.copy(
                        isLoadingConfiguration = false,
                        currentBoardingPoint = resolution.boardingPoint,
                        boardingPoints = configuration.boardingPoints,
                    )
                }
                refresh(replaceRequest = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(isLoadingConfiguration = false, errorMessage = "탑승 지점을 불러오지 못했습니다.")
                }
            }
        }
    }

    fun prepareBoardingPoints(onLoaded: (BoardingPointConfiguration) -> Unit) {
        if (openingJob?.isActive == true) return
        openingJob = viewModelScope.launch {
            // A manual choice takes precedence over an outstanding automatic location fix.
            locationJob?.cancelAndJoin()
            switchJob?.join()
            val configuration = try {
                boardingPointRepository.loadConfiguration()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.update { it.copy(isLoadingConfiguration = false, errorMessage = "탑승 지점을 불러오지 못했습니다.") }
                return@launch
            }
            applyConfiguration(configuration)
            onLoaded(configuration)
        }
    }

    fun applyConfiguration(configuration: BoardingPointConfiguration, forceRefresh: Boolean = false) {
        locationJob?.cancel()
        val current = configuration.boardingPoints.firstOrNull { it.id == configuration.currentBoardingPointId }
        val changed = current != state.value.currentBoardingPoint
        mutableState.update {
            it.copy(
                currentBoardingPoint = current,
                boardingPoints = configuration.boardingPoints,
                isLoadingConfiguration = false,
            )
        }
        if (changed || forceRefresh) refresh(replaceRequest = true)
    }

    fun selectNextBoardingPoint() {
        if (openingJob?.isActive == true || switchJob?.isActive == true || state.value.isLoadingConfiguration) return
        switchJob = viewModelScope.launch {
            try {
                val configuration = boardingPointRepository.loadConfiguration()
                val points = configuration.boardingPoints.filter(BoardingPoint::hasSelectedRoutes)
                if (points.isEmpty()) return@launch
                val index = points.indexOfFirst { it.id == state.value.currentBoardingPoint?.id }
                val next = points[(index + 1).mod(points.size)]
                val updated = configuration.copy(currentBoardingPointId = next.id)
                boardingPointRepository.saveConfiguration(updated)
                applyConfiguration(updated, forceRefresh = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.update { it.copy(errorMessage = "탑승 지점을 변경하지 못했습니다.") }
            }
        }
    }

    fun refresh() = refresh(replaceRequest = false)

    private fun refresh(replaceRequest: Boolean) {
        if (!replaceRequest && mutableState.value.isRefreshing) return
        val requestId = ++refreshRequestId
        refreshJob?.cancel()
        val point = mutableState.value.currentBoardingPoint
        if (replaceRequest) {
            mutableState.update {
                it.copy(upcomingBuses = emptyList(), lastUpdatedAt = null, isRefreshing = false, errorMessage = null)
            }
        }
        if (point == null || !point.hasSelectedRoutes) return
        refreshJob = viewModelScope.launch {
            mutableState.update { it.copy(isRefreshing = true, errorMessage = null) }
            runCatching { fetchUpcoming(point) }
                .onSuccess { buses ->
                    ensureActive()
                    mutableState.update {
                        if (requestId != refreshRequestId || it.currentBoardingPoint != point) return@update it
                        it.copy(
                            upcomingBuses = buses,
                            isRefreshing = false,
                            lastUpdatedAt = Instant.now(),
                        )
                    }
                }
                .onFailure { exception ->
                    if (exception is CancellationException) throw exception
                    ensureActive()
                    mutableState.update {
                        if (requestId != refreshRequestId || it.currentBoardingPoint != point) return@update it
                        it.copy(isRefreshing = false, errorMessage = "도착 정보를 불러오지 못했습니다.")
                    }
                }
        }
    }
}
