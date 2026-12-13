package dev.utrpanic.dash.ui.navigation

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.domain.model.BoardingPointConfiguration
import dev.utrpanic.dash.domain.model.BusRoute
import dev.utrpanic.dash.domain.model.BusStop
import java.util.UUID

// Only the stack and entry arguments survive activity recreation here.
// Result handlers belong to the parent entry and never capture an Activity or a Composable.
sealed class DashDestination {
    val key = UUID.randomUUID().toString()
    var isSaving: () -> Boolean = { false }

    class CurrentBoardingPoint : DashDestination()
    class BoardingPoints(val initial: BoardingPointConfiguration) : DashDestination()
    class EditBoardingPoint(
        val point: BoardingPoint?,
        val canDelete: Boolean,
        val onChanged: (BoardingPointConfiguration) -> Unit,
    ) : DashDestination()
    class AddBusStop(val onAdded: (BusStop) -> Unit) : DashDestination()
    class SelectBusRoutes(
        val stop: BusStop,
        val selected: Set<BusRoute>,
        val onSelected: (Set<BusRoute>) -> Unit,
    ) : DashDestination()
}

class DashNavigationViewModel : ViewModel() {
    private val entries = mutableStateListOf<DashDestination>(DashDestination.CurrentBoardingPoint())
    val backStack: List<DashDestination> get() = entries

    fun canLeave(source: DashDestination) = entries.last() === source && !source.isSaving()

    fun push(source: DashDestination, destination: DashDestination) {
        if (canLeave(source)) entries.add(destination)
    }

    fun pop(source: DashDestination = entries.last()): Boolean {
        if (entries.size == 1 || !canLeave(source)) return false
        entries.removeAt(entries.lastIndex)
        return true
    }
}
