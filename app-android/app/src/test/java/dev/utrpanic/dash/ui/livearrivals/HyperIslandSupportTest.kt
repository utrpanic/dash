package dev.utrpanic.dash.ui.livearrivals

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HyperIslandSupportTest {
    @Test
    fun limitsQueriesToXiaomiDevices() {
        assertTrue(isXiaomiDevice("Xiaomi", "generic"))
        assertTrue(isXiaomiDevice("generic", "POCO"))
        assertTrue(isXiaomiDevice("REDMI", "Redmi"))
        assertFalse(isXiaomiDevice("Google", "google"))
        assertFalse(isXiaomiDevice("Samsung", "Xiaomi-compatible"))
    }

    @Test
    fun requiresProtocolThreeOrLaterAndExplicitPermission() {
        var queried = false
        assertFalse(canShowHyperIsland({ 2 }) { queried = true; true })
        assertFalse(queried)
        assertFalse(canShowHyperIsland({ 3 }) { false })
        assertTrue(canShowHyperIsland({ 3 }) { true })
        assertTrue(canShowHyperIsland({ 4 }) { true })
    }

    @Test
    fun unavailableSettingsOrProviderUseStandardNotification() {
        assertFalse(canShowHyperIsland({ throw SecurityException() }) { true })
        assertFalse(canShowHyperIsland({ 3 }) { throw IllegalArgumentException() })
    }

    @Test(expected = CancellationException::class)
    fun cancellationDoesNotContinueWithStandardNotification() {
        canShowHyperIsland({ 3 }) { throw CancellationException() }
    }
}
