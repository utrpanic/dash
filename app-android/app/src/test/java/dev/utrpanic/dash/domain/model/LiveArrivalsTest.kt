package dev.utrpanic.dash.domain.model

import dev.utrpanic.dash.data.local.InitialBoardingPoints
import dev.utrpanic.dash.ui.currentboardingpoint.CurrentBoardingPointFailure
import dev.utrpanic.dash.ui.currentboardingpoint.CurrentBoardingPointUiState
import java.time.Instant
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveArrivalsTest {
    private val point = InitialBoardingPoints.configuration.boardingPoints.first()
    private val updated = Instant.ofEpochMilli(1_000_000)
    private fun bus(number: String, seconds: Int): UpcomingBus {
        val stop = point.routes.keys.single()
        val route = point.routes.getValue(stop).first { it.number == number }
        return UpcomingBus(point, stop, route, seconds.seconds, "$number-$seconds", 0)
    }

    @Test
    fun removesExpiredBusesAtEachDeadlineWithoutAddingTheFourth() {
        val session = LiveArrivals(
            point, updated,
            listOf(bus("600", 554), bus("160", 314), bus("88", 134), bus("662", 580), bus("88", 0), bus("88", -1)),
        )
        val initial = requireNotNull(session.frameAt(1_000_000))
        assertEquals(listOf("88", "160", "600"), initial.rows.map { it.routeNumber })
        assertEquals(1_134_000L, initial.rows.first().arrivalEpochMillis)
        assertEquals(listOf(2, 5, 9), initial.rows.map { it.remainingMinutes })
        assertEquals(1_014_001L, initial.nextUpdateAt)
        assertEquals(3, session.frameAt(1_133_999)?.rows?.size)
        val later = requireNotNull(session.frameAt(1_134_000))
        assertEquals(listOf("160", "600"), later.rows.map { it.routeNumber })
        assertEquals(listOf(3, 7), later.rows.map { it.remainingMinutes })
        assertEquals(listOf(true, false), later.rows.map { it.isTimer })
        assertEquals(1_134_001L, later.nextUpdateAt)
        assertEquals(listOf(2, 6), session.frameAt(1_134_001)?.rows?.map { it.remainingMinutes })
        val last = requireNotNull(session.frameAt(1_314_000))
        assertEquals(LiveArrivalRow("600", 1_554_000L, 4, true), last.rows.single())
        assertEquals(1_554_000L, last.nextUpdateAt)
        assertEquals(1_554_000L, last.expiresAt)
        assertEquals(listOf("88", "160", "600"), session.initialRouteNumbers)
        assertNull(session.frameAt(1_554_000))
    }

    @Test
    fun keepsDuplicateRoutesAndPromotesOnlyOneEvenWithTiedArrivals() {
        val session = LiveArrivals(point, updated, listOf(bus("88", 60), bus("88", 60), bus("160", 80)))
        assertEquals(listOf(true, false, false), session.frameAt(1_000_000)?.rows?.map { it.isTimer })
        assertEquals(listOf(0, 0, 1), session.frameAt(1_001_000)?.rows?.map { it.remainingMinutes })
        val atArrival = requireNotNull(session.frameAt(1_060_000))
        assertEquals(LiveArrivalRow("160", 1_080_000L, 0, true), atArrival.rows.single())
        assertEquals(1_080_000L, atArrival.nextUpdateAt)
        assertNull(session.frameAt(1_080_000))
    }

    @Test
    fun expiresAtTenMinutesAndNeverShowsAForeignPoint() {
        val foreign = bus("88", 10).copy(boardingPoint = InitialBoardingPoints.configuration.boardingPoints.last())
        val session = LiveArrivals(point, updated, listOf(foreign, bus("600", 900)))
        assertEquals("600", session.frameAt(1_599_999)?.rows?.single()?.routeNumber)
        assertNull(session.frameAt(1_600_000))
        assertNull(session.frameAt(999_999))
        assertNull(LiveArrivals(point, updated, listOf(foreign)).frameAt(1_000_000))
    }

    @Test
    fun unavailableOrFailedHomeDoesNotStartSession() {
        val home = CurrentBoardingPointUiState(
            currentBoardingPoint = point, isLoadingConfiguration = false,
            lastUpdatedAt = updated, upcomingBuses = listOf(bus("88", 60)),
        )
        assertEquals(point.id, home.liveArrivals()?.pointId)
        assertNull(home.copy(failure = CurrentBoardingPointFailure.Arrivals).liveArrivals())
        assertNull(home.copy(upcomingBuses = emptyList()).liveArrivals())
        assertNull(home.copy(lastUpdatedAt = null).liveArrivals())
        assertNull(home.copy(isSwitchingPoint = true).liveArrivals())
    }
}
