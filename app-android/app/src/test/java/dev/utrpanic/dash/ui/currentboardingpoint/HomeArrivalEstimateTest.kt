package dev.utrpanic.dash.ui.currentboardingpoint

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeArrivalEstimateTest {
    @Test
    fun labelsUseWholeMinutesAndDistinguishImminentArrivals() {
        val cases = listOf(
            Triple(0L, "곧 도착", "곧 도착"),
            Triple(59L, "곧 도착", "곧 도착"),
            Triple(60L, "1", "1분"),
            Triple(119L, "1", "1분"),
            Triple(120L, "2", "2분"),
        )
        for ((seconds, value, spoken) in cases) {
            val estimate = HomeArrivalEstimate(seconds, null)
            assertEquals(value, estimate.valueText)
            assertEquals(spoken, estimate.spokenText)
            assertNull(estimate.arrivalTime)
        }
    }

    @Test
    fun arrivalUsesTheOriginalUpdateTimestamp() {
        val updated = Instant.ofEpochSecond(1_800_000_000)
        val expected = updated.plusSeconds(119)
        val first = HomeArrivalEstimate(119, updated)
        val rebuilt = HomeArrivalEstimate(119, updated)
        assertEquals(expected, first.arrivalTime)
        assertEquals(expected, rebuilt.arrivalTime)
    }
}
