package dev.utrpanic.dash.ui.currentboardingpoint

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.utrpanic.dash.domain.location.UserLocationProvider
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.domain.model.BoardingPointConfiguration
import dev.utrpanic.dash.domain.model.LiveArrivals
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

enum class CurrentBoardingPointFailure(val message: String) {
    Location("탑승 지점을 불러오지 못했습니다."),
    OpenEditor("탑승 지점을 불러오지 못했습니다."),
    OpenList("탑승 지점을 불러오지 못했습니다."),
    SwitchPoint("탑승 지점을 변경하지 못했습니다."),
    Arrivals("도착 정보를 불러오지 못했습니다."),
}

data class CurrentBoardingPointUiState(
    val isLoadingConfiguration: Boolean = true,
    val currentBoardingPoint: BoardingPoint? = null,
    val upcomingBuses: List<UpcomingBus> = emptyList(),
    val isRefreshing: Boolean = false,
    val isSwitchingPoint: Boolean = false,
    val failure: CurrentBoardingPointFailure? = null,
    val lastUpdatedAt: Instant? = null,
    val boardingPoints: List<BoardingPoint> = emptyList(),
) {
    val errorMessage: String? get() = failure?.message

    internal fun liveArrivals(): LiveArrivals? {
        val point = currentBoardingPoint ?: return null
        val updated = lastUpdatedAt ?: return null
        if (failure != null || isLoadingConfiguration || isSwitchingPoint || upcomingBuses.isEmpty()) return null
        return LiveArrivals(point, updated, upcomingBuses)
    }
}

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

    private var retryWithLastKnownLocation = true
    private var failedPointId: String? = null
    private var retryLivePointId: String? = null

    fun resolveInitialLocation(livePointId: String? = null) =
        resolveLocation(useLastKnownLocation = true, livePointId = livePointId)

    fun openLiveArrivals(pointId: String) {
        // A matching warm home already refreshes on foreground entry.
        if (state.value.currentBoardingPoint?.id == pointId && locationJob?.isActive != true) return
        resolveInitialLocation(pointId)
    }

    fun resolveFromCurrentLocation() = resolveLocation(useLastKnownLocation = false)

    private fun resolveLocation(useLastKnownLocation: Boolean, livePointId: String? = null) {
        if (openingJob?.isActive == true || switchJob?.isActive == true) return
        val previous = locationJob?.takeIf { it.isActive }
        if (previous != null && livePointId == null) return
        retryWithLastKnownLocation = useLastKnownLocation
        retryLivePointId = livePointId
        locationJob = viewModelScope.launch {
            mutableState.update { it.copy(isLoadingConfiguration = true, failure = null) }
            try {
                previous?.cancelAndJoin()
                val resolution = resolveCurrent(useLastKnownLocation, livePointId)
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
                    it.copy(isLoadingConfiguration = false, failure = CurrentBoardingPointFailure.Location)
                }
            }
        }
    }

    fun prepareBoardingPoints(forEditing: Boolean = false, onLoaded: (BoardingPointConfiguration) -> Unit) {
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
                val failure = if (forEditing) CurrentBoardingPointFailure.OpenEditor else CurrentBoardingPointFailure.OpenList
                mutableState.update { it.copy(isLoadingConfiguration = false, failure = failure) }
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
                failure = null,
            )
        }
        if (changed || forceRefresh) refresh(replaceRequest = true)
    }

    fun selectBoardingPoint(pointId: String) {
        val current = state.value
        if (openingJob?.isActive == true || switchJob?.isActive == true) return
        if (current.currentBoardingPoint?.id == pointId ||
            current.boardingPoints.none { it.id == pointId && it.hasSelectedRoutes }
        ) return
        switchJob = viewModelScope.launch {
            mutableState.update { it.copy(isSwitchingPoint = true, isLoadingConfiguration = false, failure = null) }
            try {
                locationJob?.cancelAndJoin()
                val configuration = boardingPointRepository.loadConfiguration()
                if (configuration.boardingPoints.none { it.id == pointId && it.hasSelectedRoutes }) {
                    applyConfiguration(configuration)
                    return@launch
                }
                val updated = configuration.copy(currentBoardingPointId = pointId)
                boardingPointRepository.saveConfiguration(updated)
                ensureActive()
                applyConfiguration(updated)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failedPointId = pointId
                // A late response for the old point must not clear the retry action.
                refreshJob?.cancel()
                mutableState.update { it.copy(isRefreshing = false, failure = CurrentBoardingPointFailure.SwitchPoint) }
            } finally {
                mutableState.update { it.copy(isSwitchingPoint = false) }
            }
        }
    }

    fun retry(onEdit: () -> Unit, onManage: () -> Unit) {
        when (state.value.failure) {
            CurrentBoardingPointFailure.Location -> resolveLocation(retryWithLastKnownLocation, retryLivePointId)
            CurrentBoardingPointFailure.OpenEditor -> onEdit()
            CurrentBoardingPointFailure.OpenList -> onManage()
            CurrentBoardingPointFailure.SwitchPoint -> failedPointId?.let(::selectBoardingPoint)
            CurrentBoardingPointFailure.Arrivals -> refresh()
            null -> Unit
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
                it.copy(upcomingBuses = emptyList(), lastUpdatedAt = null, isRefreshing = false, failure = null)
            }
        }
        if (point == null || !point.hasSelectedRoutes) return
        refreshJob = viewModelScope.launch {
            mutableState.update { it.copy(isRefreshing = true, failure = null) }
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
                        it.copy(isRefreshing = false, failure = CurrentBoardingPointFailure.Arrivals)
                    }
                }
        }
    }
}
