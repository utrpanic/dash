package dev.utrpanic.dash.ui.boardingpoints

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.domain.model.BoardingPointConfiguration
import dev.utrpanic.dash.domain.repository.BoardingPointRepository
import dev.utrpanic.dash.ui.boardingpoint.deletePoint
import dev.utrpanic.dash.ui.boardingpoint.runBoardingPointWrite
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BoardingPointsUiState(
    val configuration: BoardingPointConfiguration,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
)

class BoardingPointsViewModel(
    private val repository: BoardingPointRepository,
    initial: BoardingPointConfiguration,
) : ViewModel() {
    private val mutableState = MutableStateFlow(BoardingPointsUiState(initial))
    val state = mutableState.asStateFlow()

    fun applyConfiguration(configuration: BoardingPointConfiguration) {
        mutableState.update { it.copy(configuration = configuration, errorMessage = null) }
    }

    fun select(point: BoardingPoint, onSelected: (BoardingPointConfiguration) -> Unit) {
        persist("탑승 지점을 선택하지 못했습니다.", onSelected) {
            val configuration = repository.loadConfiguration()
            check(configuration.boardingPoints.any { it.id == point.id })
            configuration.copy(currentBoardingPointId = point.id).also { repository.saveConfiguration(it) }
        }
    }

    fun delete(point: BoardingPoint, onDeleted: (BoardingPointConfiguration) -> Unit) {
        if (state.value.configuration.boardingPoints.size <= 1) return
        persist("탑승 지점을 삭제하지 못했습니다.", onDeleted) { repository.deletePoint(point.id) }
    }

    private fun persist(
        failureMessage: String,
        onSuccess: (BoardingPointConfiguration) -> Unit,
        write: suspend () -> BoardingPointConfiguration,
    ) {
        if (state.value.isSaving) return
        mutableState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            val configuration = runBoardingPointWrite(
                write = write,
                onFailure = { mutableState.update { it.copy(errorMessage = failureMessage) } },
                onFinished = { mutableState.update { it.copy(isSaving = false) } },
            ) ?: return@launch
            applyConfiguration(configuration)
            onSuccess(configuration)
        }
    }
}
