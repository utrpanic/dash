package dev.utrpanic.dash.ui.editboardingpoint

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.domain.model.BoardingPointConfiguration
import dev.utrpanic.dash.domain.model.BusRoute
import dev.utrpanic.dash.domain.model.BusStop
import dev.utrpanic.dash.domain.repository.BoardingPointRepository
import dev.utrpanic.dash.ui.boardingpoint.deletePoint
import dev.utrpanic.dash.ui.boardingpoint.runBoardingPointWrite
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BoardingPointDraft(
    val originalId: String?,
    val name: String,
    val routes: Map<BusStop, Set<BusRoute>>,
    val originalName: String = name,
)

data class EditBoardingPointUiState(
    val draft: BoardingPointDraft,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
)

class EditBoardingPointViewModel(
    private val repository: BoardingPointRepository,
    point: BoardingPoint?,
) : ViewModel() {
    private val id = point?.id ?: UUID.randomUUID().toString()
    private val mutableState = MutableStateFlow(
        EditBoardingPointUiState(BoardingPointDraft(point?.id, point?.name.orEmpty(), point?.routes.orEmpty())),
    )
    val state = mutableState.asStateFlow()

    fun updateDraftName(name: String) = changeDraft { it.copy(name = name) }

    fun removeDraftStop(stop: BusStop) = changeDraft { draft ->
        val existing = draft.routes.keys.firstOrNull { it.id == stop.id } ?: return@changeDraft draft
        draft.copy(routes = draft.routes - existing)
    }

    fun addStop(stop: BusStop) = changeDraft { draft ->
        if (draft.routes.keys.any { it.id == stop.id }) draft
        else draft.copy(routes = draft.routes + (stop to emptySet()))
    }

    fun setRoutes(stop: BusStop, routes: Set<BusRoute>) {
        if (routes.isEmpty()) return
        changeDraft { draft ->
            val key = draft.routes.keys.firstOrNull { it.id == stop.id } ?: return@changeDraft draft
            draft.copy(routes = draft.routes + (key to routes))
        }
    }

    private fun changeDraft(transform: (BoardingPointDraft) -> BoardingPointDraft) {
        mutableState.update { if (it.isSaving) it else it.copy(draft = transform(it.draft)) }
    }

    fun save(onSaved: (BoardingPointConfiguration) -> Unit) {
        val draft = state.value.draft
        val name = draft.name.trim()
        if (name.isEmpty()) return
        persist("탑승 지점을 저장하지 못했습니다.", onSaved) {
            val configuration = repository.loadConfiguration()
            val point = BoardingPoint(id, name, draft.routes)
            val points = if (configuration.boardingPoints.any { it.id == id }) {
                configuration.boardingPoints.map { if (it.id == id) point else it }
            } else {
                check(draft.originalId == null)
                configuration.boardingPoints + point
            }
            configuration.copy(boardingPoints = points).also { repository.saveConfiguration(it) }
        }
    }

    fun delete(onDeleted: (BoardingPointConfiguration) -> Unit) {
        val originalId = state.value.draft.originalId ?: return
        persist("탑승 지점을 삭제하지 못했습니다.", onDeleted) { repository.deletePoint(originalId) }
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
            onSuccess(configuration)
        }
    }
}
