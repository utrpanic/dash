package dev.utrpanic.dash.ui.boardingpoint

import dev.utrpanic.dash.ui.boardingpoints.BoardingPointsViewModel
import dev.utrpanic.dash.ui.editboardingpoint.EditBoardingPointViewModel
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.domain.model.BoardingPointConfiguration
import dev.utrpanic.dash.domain.model.BusRoute
import dev.utrpanic.dash.domain.model.BusStop
import dev.utrpanic.dash.domain.model.BusStopId
import dev.utrpanic.dash.domain.model.ServiceRegion
import dev.utrpanic.dash.domain.repository.BoardingPointRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BoardingPointManagementTest {
    private val first = BoardingPoint("1", "집", emptyMap())
    private val second = BoardingPoint("2", "학교", emptyMap())
    private val initial = BoardingPointConfiguration(listOf(first, second), first.id)

    @Test
    fun addingUpdatedStopKeepsOriginalStopAndSelectedRoutes() {
        val original = BusStop(BusStopId.Gyeonggi(1), "구 정류장", latitude = 37.1, longitude = 127.1)
        val updated = original.copy(name = "새 정류장", latitude = 37.2, longitude = 127.2)
        val route = BusRoute(9, "9", ServiceRegion.GYEONGGI)
        val point = first.copy(routes = mapOf(original to setOf(route)))
        val edit = EditBoardingPointViewModel(MemoryRepository(initial), point)

        edit.addStop(updated)
        assertEquals(point.routes, edit.state.value.draft.routes)
        val newRoutes = setOf(BusRoute(13, "13", ServiceRegion.GYEONGGI))
        edit.setRoutes(updated, newRoutes)
        assertEquals(mapOf(original to newRoutes), edit.state.value.draft.routes)
        edit.removeDraftStop(updated)
        assertEquals(emptySet<BusStop>(), edit.state.value.draft.routes.keys)
    }

    @Test
    fun repeatedSaveKeepsOneNewPointAndOneCallback() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = MemoryRepository(initial)
            val edit = EditBoardingPointViewModel(repo, null)
            edit.updateDraftName("  학원  ")
            val saved = mutableListOf<BoardingPointConfiguration>()
            edit.save { saved.add(it) }
            edit.save { saved.add(it) }
            runCurrent()
            assertEquals(listOf(repo.configuration), saved)
            assertEquals(listOf("집", "학교", "학원"), repo.configuration.boardingPoints.map { it.name })
            assertFalse(edit.state.value.isSaving)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun deletingCurrentSelectsNextAndLastPointCannotBeDeletedFromEditor() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = MemoryRepository(initial)
            val list = BoardingPointsViewModel(repo, initial)
            var deleted: BoardingPointConfiguration? = null
            list.delete(first) { deleted = it }
            runCurrent()
            val remaining = BoardingPointConfiguration(listOf(second), second.id)
            assertEquals(remaining, deleted)
            assertEquals(remaining, list.state.value.configuration)

            val edit = EditBoardingPointViewModel(repo, second)
            edit.delete { throw AssertionError("last boarding point deleted") }
            runCurrent()
            assertEquals(remaining, repo.configuration)
            assertNotNull(edit.state.value.errorMessage)
            assertFalse(edit.state.value.isSaving)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun cancelledSelectionClearsSavingAndAllowsRetry() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = MemoryRepository(initial)
            val list = BoardingPointsViewModel(repo, initial)
            repo.writeGate = CompletableDeferred()
            list.select(second) { throw AssertionError("cancelled selection completed") }
            runCurrent()
            repo.writeGate!!.cancel(CancellationException("cancelled"))
            runCurrent()
            assertEquals(initial, list.state.value.configuration)
            assertFalse(list.state.value.isSaving)
            assertNull(list.state.value.errorMessage)

            repo.writeGate = null
            var selected: BoardingPointConfiguration? = null
            list.select(second) { selected = it }
            runCurrent()
            assertEquals(initial.copy(currentBoardingPointId = second.id), selected)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class MemoryRepository(var configuration: BoardingPointConfiguration) : BoardingPointRepository {
        var writeGate: CompletableDeferred<Unit>? = null

        override suspend fun loadConfiguration() = configuration

        override suspend fun saveConfiguration(configuration: BoardingPointConfiguration) {
            writeGate?.await()
            this.configuration = configuration
        }
    }
}
