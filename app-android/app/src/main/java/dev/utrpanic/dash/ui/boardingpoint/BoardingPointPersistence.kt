package dev.utrpanic.dash.ui.boardingpoint

import dev.utrpanic.dash.domain.model.BoardingPointConfiguration
import dev.utrpanic.dash.domain.repository.BoardingPointRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal suspend fun runBoardingPointWrite(
    write: suspend () -> BoardingPointConfiguration,
    onFailure: () -> Unit,
    onFinished: () -> Unit,
): BoardingPointConfiguration? = try {
    write().also { currentCoroutineContext().ensureActive() }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    currentCoroutineContext().ensureActive()
    onFailure()
    null
} finally {
    onFinished()
}

internal suspend fun BoardingPointRepository.deletePoint(id: String): BoardingPointConfiguration {
    val configuration = loadConfiguration()
    check(configuration.boardingPoints.size > 1)
    val remaining = configuration.boardingPoints.filterNot { it.id == id }
    check(remaining.size < configuration.boardingPoints.size && remaining.isNotEmpty())
    val currentId = configuration.currentBoardingPointId.takeUnless { it == id } ?: remaining.first().id
    return configuration.copy(boardingPoints = remaining, currentBoardingPointId = currentId)
        .also { saveConfiguration(it) }
}
