package dev.utrpanic.dash.ui.navigation

import android.widget.Toast
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.utrpanic.dash.DashContainer
import dev.utrpanic.dash.domain.model.BoardingPoint
import dev.utrpanic.dash.domain.model.BoardingPointConfiguration
import dev.utrpanic.dash.ui.addbusstop.AddBusStopScreen
import dev.utrpanic.dash.ui.addbusstop.AddBusStopViewModel
import dev.utrpanic.dash.ui.boardingpoints.BoardingPointsScreen
import dev.utrpanic.dash.ui.boardingpoints.BoardingPointsViewModel
import dev.utrpanic.dash.ui.currentboardingpoint.CurrentBoardingPointScreen
import dev.utrpanic.dash.ui.currentboardingpoint.CurrentBoardingPointViewModel
import dev.utrpanic.dash.ui.editboardingpoint.EditBoardingPointScreen
import dev.utrpanic.dash.ui.editboardingpoint.EditBoardingPointViewModel
import dev.utrpanic.dash.ui.navigation.DashDestination.*
import dev.utrpanic.dash.ui.selectbusroutes.SelectBusRoutesScreen
import dev.utrpanic.dash.ui.selectbusroutes.SelectBusRoutesViewModel

private const val NavigationFadeDurationMillis = 300

private fun navigationFadeTransition() =
    fadeIn(tween(NavigationFadeDurationMillis)) togetherWith
        fadeOut(tween(NavigationFadeDurationMillis))

@Composable
fun DashNavigation(
    container: DashContainer,
    home: CurrentBoardingPointViewModel,
    navigation: DashNavigationViewModel = viewModel(),
) {
    NavDisplay(
        backStack = navigation.backStack,
        onBack = { navigation.pop() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        transitionSpec = { navigationFadeTransition() },
        popTransitionSpec = { navigationFadeTransition() },
        predictivePopTransitionSpec = { navigationFadeTransition() },
        entryProvider = { entry ->
            NavEntry(entry, contentKey = entry.key) {
                when (entry) {
                    is CurrentBoardingPoint -> {
                        val state by home.state.collectAsStateWithLifecycle()
                        fun edit() {
                            home.prepareBoardingPoints(forEditing = true) { configuration ->
                                val point = configuration.boardingPoints.firstOrNull {
                                    it.id == configuration.currentBoardingPointId
                                } ?: return@prepareBoardingPoints
                                navigation.push(entry, EditBoardingPoint(point, configuration.boardingPoints.size > 1) {
                                    home.applyConfiguration(it)
                                })
                            }
                        }
                        fun manage() {
                            home.prepareBoardingPoints { navigation.push(entry, BoardingPoints(it)) }
                        }
                        CurrentBoardingPointScreen(
                            state = state,
                            onSelectNext = home::selectNextBoardingPoint,
                            onRefresh = home::refresh,
                            onLocate = home::resolveFromCurrentLocation,
                            onEdit = ::edit,
                            onManage = ::manage,
                            onRetry = { home.retry(::edit, ::manage) },
                        )
                    }
                    is BoardingPoints -> {
                        val model = viewModel { BoardingPointsViewModel(container.boardingPointRepository, entry.initial) }
                        val state by model.state.collectAsStateWithLifecycle()
                        SideEffect { entry.isSaving = { model.state.value.isSaving } }
                        val context = LocalContext.current
                        LaunchedEffect(state.errorMessage) {
                            state.errorMessage?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                        }
                        fun edit(point: BoardingPoint?) {
                            val canDelete = point != null && state.configuration.boardingPoints.size > 1
                            navigation.push(entry, EditBoardingPoint(point, canDelete) {
                                model.applyConfiguration(it)
                                home.applyConfiguration(it)
                            })
                        }
                        BoardingPointsScreen(
                            points = state.configuration.boardingPoints,
                            currentId = state.configuration.currentBoardingPointId,
                            onBack = { navigation.pop(entry) },
                            onSelect = { point ->
                                if (navigation.canLeave(entry)) model.select(point) {
                                    home.applyConfiguration(it, forceRefresh = true)
                                    navigation.pop(entry)
                                }
                            },
                            onEdit = ::edit,
                            onDelete = { point ->
                                if (navigation.canLeave(entry)) model.delete(point) { home.applyConfiguration(it) }
                            },
                            onAdd = { edit(null) },
                        )
                    }
                    is EditBoardingPoint -> {
                        val model = viewModel { EditBoardingPointViewModel(container.boardingPointRepository, entry.point) }
                        val state by model.state.collectAsStateWithLifecycle()
                        SideEffect { entry.isSaving = { model.state.value.isSaving } }
                        fun finish(configuration: BoardingPointConfiguration) {
                            entry.onChanged(configuration)
                            navigation.pop(entry)
                        }
                        EditBoardingPointScreen(
                            draft = state.draft,
                            canDelete = entry.canDelete,
                            isSaving = state.isSaving,
                            errorMessage = state.errorMessage,
                            onBack = { navigation.pop(entry) },
                            onNameChange = model::updateDraftName,
                            onRemoveStop = model::removeDraftStop,
                            onSave = { if (navigation.canLeave(entry)) model.save(::finish) },
                            onDelete = { if (navigation.canLeave(entry)) model.delete(::finish) },
                            onAddStop = { navigation.push(entry, AddBusStop(model::addStop)) },
                            onSelectRoutes = { stop ->
                                val selected = model.state.value.draft.routes[stop].orEmpty()
                                navigation.push(entry, SelectBusRoutes(stop, selected) { model.setRoutes(stop, it) })
                            },
                        )
                    }
                    is AddBusStop -> {
                        val model = viewModel {
                            AddBusStopViewModel(container.locationProvider, container.busStopRepository, container.busRouteRepository)
                        }
                        val state by model.state.collectAsStateWithLifecycle()
                        AddBusStopScreen(
                            state = state,
                            onBack = { navigation.pop(entry) },
                            onQueryChange = model::updateStopQuery,
                            onSelect = model::selectStop,
                            onRetryRoutes = model::retrySelectedStopRoutes,
                            onAdd = {
                                val stop = model.state.value.selectedStop
                                if (stop != null && navigation.pop(entry)) entry.onAdded(stop)
                            },
                        )
                    }
                    is SelectBusRoutes -> {
                        val model = viewModel {
                            SelectBusRoutesViewModel(entry.stop, entry.selected, container.busRouteRepository)
                        }
                        val state by model.state.collectAsStateWithLifecycle()
                        SelectBusRoutesScreen(
                            state = state,
                            onBack = { navigation.pop(entry) },
                            onToggle = model::toggleRoute,
                            onRetry = model::retryRouteOptions,
                            onComplete = {
                                val selected = model.state.value.selectedRoutes
                                if (selected.isNotEmpty() && navigation.pop(entry)) entry.onSelected(selected)
                            },
                        )
                    }
                }
            }
        },
    )
}
