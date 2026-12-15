package dev.utrpanic.dash

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.utrpanic.dash.data.local.InitialBoardingPoints
import dev.utrpanic.dash.domain.model.LiveArrivals
import dev.utrpanic.dash.domain.model.UpcomingBus
import dev.utrpanic.dash.ui.livearrivals.LiveArrivalsController
import java.time.Instant
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LiveArrivalsTransitionTest {
    @get:Rule val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext.applicationContext
    private val controller = LiveArrivalsController(context)
    private val manager = context.getSystemService(NotificationManager::class.java)

    private fun startSession(): Notification {
        val point = InitialBoardingPoints.configuration.boardingPoints.first()
        val stop = point.routes.keys.single()
        val buses = listOf("88" to 2, "160" to 5, "600" to 8, "662" to 10).map { (number, seconds) ->
            val route = point.routes.getValue(stop).first { it.number == number }
            UpcomingBus(point, stop, route, seconds.seconds, number, 0)
        }
        val updatedAt = Instant.now()
        instrumentation.runOnMainSync { controller.show(LiveArrivals(point, updatedAt, buses)) }
        val firstArrival = updatedAt.toEpochMilli() + 2_000L
        val first = requireNotNull(manager.awaitLiveCard(firstArrival))
        first.assertLiveTimer(point.name, "88", firstArrival, "160번 곧 도착 · 600번 곧 도착")
        return first
    }

    @Test
    fun oldLaunchIntentCannotReselectPointOnTaskRestore() {
        val launch = Intent().apply {
            component = ComponentName(context, "dev.utrpanic.dash.OpenLiveArrivals")
            putExtra("pointId", "previous")
        }
        val original = Intent(launch)
        assertEquals("previous", LiveArrivalsController.consumePoint(context, launch))
        assertNull(LiveArrivalsController.consumePoint(context, launch))
        assertNull(LiveArrivalsController.consumePoint(context, Intent(original), restoring = true))
        val history = Intent(original).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        assertNull(LiveArrivalsController.consumePoint(context, history))
        val freshTap = Intent(original).putExtra("pointId", "new")
        assertEquals("new", LiveArrivalsController.consumePoint(context, freshTap))
        val launcher = Intent(context, MainActivity::class.java).putExtra("pointId", "external")
        assertNull(LiveArrivalsController.consumePoint(context, launcher))
    }

    @Test
    fun delayedHandoffRemovesExpiredBusesWithoutBackfillingTheFourth() {
        try {
            val first = startSession()
            assertTrue(first.timeoutAfter > 5_000L)
            // Simulate delivery after the old arrival + 500 ms safety timeout.
            instrumentation.runOnMainSync { SystemClock.sleep(2_800L) }
            val secondArrival = first.`when` + 3_000L
            val second = requireNotNull(manager.awaitLiveCard(secondArrival))
            val point = InitialBoardingPoints.configuration.boardingPoints.first()
            second.assertLiveTimer(point.name, "160", secondArrival, "600번 곧 도착")
            assertTrue(second.timeoutAfter in 3_000L..5_500L)
            val lastArrival = secondArrival + 3_000L
            val last = requireNotNull(manager.awaitLiveCard(lastArrival))
            last.assertLiveTimer(point.name, "600", lastArrival, null)
            assertTrue(last.timeoutAfter in 1L..3_000L)
            manager.awaitLiveCard(null)
        } finally {
            instrumentation.runOnMainSync { controller.stop() }
        }
    }

    @Test
    fun dismissedCardIsNotRepostedWhenFirstBusPasses() {
        try {
            startSession()
            manager.cancel(LiveArrivalsController.NOTIFICATION_ID)
            manager.awaitLiveCard(null)
            SystemClock.sleep(2_800L)
            assertTrue(manager.activeNotifications.none { it.id == LiveArrivalsController.NOTIFICATION_ID })
        } finally {
            instrumentation.runOnMainSync { controller.stop() }
        }
    }
}
