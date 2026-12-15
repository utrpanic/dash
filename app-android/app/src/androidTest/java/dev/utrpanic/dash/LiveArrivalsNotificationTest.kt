package dev.utrpanic.dash

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.utrpanic.dash.data.local.InitialBoardingPoints
import dev.utrpanic.dash.domain.model.LiveArrivals
import dev.utrpanic.dash.domain.model.UpcomingBus
import dev.utrpanic.dash.ui.components.dashLiveArrivalsNotification
import dev.utrpanic.dash.ui.livearrivals.LiveArrivalsController
import java.time.Instant
import kotlin.time.Duration.Companion.seconds
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LiveArrivalsNotificationTest {
    @get:Rule val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val point = InitialBoardingPoints.configuration.boardingPoints.first()
    private val stop = point.routes.keys.single()
    private val buses = listOf("88" to 134, "160" to 314, "600" to 554).map { (number, seconds) ->
        val route = point.routes.getValue(stop).first { it.number == number }
        UpcomingBus(point, stop, route, seconds.seconds, number, 0)
    }

    @Test
    fun showsThreePredictionsWithAppContentIntent() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val controller = LiveArrivalsController(context.applicationContext)
        val manager = context.getSystemService(NotificationManager::class.java)
        val args = InstrumentationRegistry.getArguments()
        val elapsed = args.getString("elapsedSeconds")?.toLong() ?: 0L
        val updatedAt = Instant.now().minusSeconds(elapsed)
        val arrivals = LiveArrivals(point, updatedAt, buses)
        try {
            instrumentation.runOnMainSync { controller.show(arrivals) }
            val active = buses.first { it.timeUntilArrival.inWholeSeconds > elapsed }
            val expectedWhen = updatedAt.toEpochMilli() + active.timeUntilArrival.inWholeMilliseconds
            val notification = requireNotNull(manager.awaitLiveCard(expectedWhen))
            val elapsedAtPost = buses.last().timeUntilArrival.inWholeMilliseconds - notification.timeoutAfter
            val following = buses.dropWhile { it != active }.drop(1)
            val summary = following.joinToString(" · ") { bus ->
                val minutes = (bus.timeUntilArrival.inWholeMilliseconds - elapsedAtPost) / 60_000
                val estimate = if (minutes == 0L) "곧 도착" else "${minutes}분"
                "${bus.busRoute.number}번 $estimate"
            }.ifEmpty { null }
            notification.assertLiveTimer(point.name, active.busRoute.number, expectedWhen, summary)
            assertEquals(context.packageName, requireNotNull(notification.contentIntent).creatorPackage)
            assertTrue(notification.timeoutAfter in 1L..600_000L)
        } finally {
            if (args.getString("keepNotification") != "true") instrumentation.runOnMainSync { controller.stop() }
        }
    }

    // Inspect OEM metadata without publishing it on unsupported devices.
    private fun build(
        enabled: Boolean,
        elapsed: Long,
        predictions: List<UpcomingBus> = buses,
        host: Context = context,
    ): Notification {
        val now = Instant.now()
        val arrivals = LiveArrivals(point, now.minusSeconds(elapsed), predictions)
        val frame = requireNotNull(arrivals.frameAt(now.toEpochMilli()))
        val tap = PendingIntent.getActivity(
            host, 410, Intent(host, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return dashLiveArrivalsNotification(
            host, "test", tap, point.name, frame.rows, frame.expiresAt - now.toEpochMilli(),
            initialRouteNumbers = arrivals.initialRouteNumbers,
            hyperIslandEnabled = enabled,
        )
    }

    @Test
    fun optionalIslandFollowsTheStandardTimerAndChangesRouteAfterArrival() {
        val stages = listOf(
            Triple(0L, "88", "160번 5분 · 600번 9분"),
            Triple(148L, "160", "600번 6분"),
            Triple(314L, "600", null),
        )
        for ((elapsed, number, summary) in stages) {
            val startedAt = System.currentTimeMillis()
            val before = SystemClock.elapsedRealtime()
            val notification = build(true, elapsed)
            val after = SystemClock.elapsedRealtime()
            val builtAt = System.currentTimeMillis()
            notification.assertPromotionRequested(false)
            notification.assertLiveTimer(point.name, number, notification.`when`, summary)
            val extras = notification.extras
            val raw = requireNotNull(extras.getString("miui.focus.param"))
            val params = JSONObject(raw).getJSONObject("param_v2")
            assertEquals("bus", params.getString("business"))
            assertFalse(params.getBoolean("islandFirstFloat"))
            assertFalse(params.getBoolean("enableFloat"))
            assertFalse(params.has("baseInfo"))
            val highlight = params.getJSONObject("highlightInfo")
            assertFalse(highlight.has("title"))
            assertEquals("${number}번", highlight.getString("content"))
            if (summary == null) {
                assertFalse(highlight.has("subContent"))
            } else {
                assertEquals(summary, highlight.getString("subContent"))
            }
            val island = params.getJSONObject("param_island")
            val custom = JSONObject(requireNotNull(extras.getString("miui.focus.param.custom")))
            assertTrue(custom.getBoolean("isShowNotification"))
            assertEquals("${number}번", custom.getString("ticker"))
            assertEquals(island.toString(), custom.getJSONObject("param_island").toString())
            assertEquals(554L - elapsed, island.getLong("islandTimeout"))
            assertEquals((554L - elapsed + 59) / 60, params.getLong("timeout"))
            val big = island.getJSONObject("bigIslandArea")
            val left = big.getJSONObject("imageTextInfoLeft")
            assertEquals("${number}번", left.getJSONObject("textInfo").getString("title"))
            val timer = big.getJSONObject("sameWidthDigitInfo").getJSONObject("timerInfo")
            val cardTimer = highlight.getJSONObject("timerInfo")
            val baseline = timer.getLong("timerSystemCurrent")
            assertTrue(baseline in startedAt..builtAt)
            assertTrue(baseline < notification.`when`)
            for (countdown in listOf(timer, cardTimer)) {
                assertEquals(-1, countdown.getInt("timerType"))
                assertEquals(notification.`when`, countdown.getLong("timerWhen"))
                assertEquals(baseline, countdown.getLong("timerSystemCurrent"))
            }
            val picture = left.getJSONObject("picInfo").getString("pic")
            assertEquals("miui.focus.pic_bus", picture)
            assertEquals(picture, highlight.getString("picFunction"))
            val icon = extras.getBundle("miui.focus.pics")?.getParcelable(picture, Icon::class.java)
            assertEquals(R.drawable.ic_live_arrivals, requireNotNull(icon).resId)
            val remaining = notification.`when` - baseline
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                for (key in listOf("miui.focus.rv", "miui.focus.rvNight")) {
                    val remote = requireNotNull(extras.getParcelable(key, RemoteViews::class.java))
                    val card = remote.apply(context, FrameLayout(context))
                    assertEquals("${number}번", card.requireViewById<TextView>(R.id.focus_route).text.toString())
                    val clock = card.requireViewById<Chronometer>(R.id.focus_timer)
                    assertTrue(clock.isCountDown)
                    assertTrue(clock.base - remaining in before..after)
                    val following = card.requireViewById<View>(R.id.focus_following)
                    assertEquals(if (summary == null) View.GONE else View.VISIBLE, following.visibility)
                }
            }
        }
    }

    @Test
    fun focusCardKeepsTimerAlignedAndSeparatesFollowingRoutes() {
        val examples = listOf("11-2" to 82, "11-1" to 150, "5618" to 285)
        val stages = listOf(
            Triple(0L, "11-2", listOf("11-1번" to "2분", "5618번" to "4분")),
            Triple(83L, "11-1", listOf("5618번" to "3분")),
            Triple(150L, "5618", emptyList<Pair<String, String>>()),
        )
        val predictions = examples.mapIndexed { i, (number, seconds) ->
            buses[i].copy(busRoute = buses[i].busRoute.copy(number = number), timeUntilArrival = seconds.seconds)
        }
        val longRoutes = predictions.mapIndexed { i, bus ->
            bus.copy(busRoute = bus.busRoute.copy(number = "M12345-${i + 1}"), timeUntilArrival = (15 + i * 30).seconds)
        }
        fun hostAt(scale: Float) = context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { fontScale = scale },
        )
        val normal = hostAt(1f)
        val enlarged = hostAt(1.3f)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (key in listOf("miui.focus.rv", "miui.focus.rvNight")) {
                val positions = stages.map { (elapsed, route, following) ->
                    val notification = build(true, elapsed, predictions, normal)
                    notification.verifyFocusCard(normal, key, route, following)
                }
                assertEquals(1, positions.distinct().size)
                // A single long number anywhere in the original three fixes the layout for the session.
                for (index in predictions.indices) {
                    val mixed = predictions.toMutableList()
                    mixed[index] = predictions[index].copy(busRoute = longRoutes[index].busRoute)
                    for ((elapsed, _, _) in stages) {
                        val card = build(true, elapsed, mixed, normal).extras.getParcelable(key, RemoteViews::class.java)
                        assertEquals(R.layout.dash_focus_card_long, requireNotNull(card).layoutId)
                    }
                }
                build(true, 0, longRoutes, enlarged).verifyFocusCard(
                    enlarged, key, "M12345-1", listOf("M12345-2번" to "곧 도착", "M12345-3번" to "1분"), large = true,
                )
                val wide = predictions.toMutableList()
                wide[1] = wide[1].copy(busRoute = wide[1].busRoute.copy(number = "1234567890123"))
                build(true, 0, wide, enlarged).verifyFocusCard(
                    enlarged, key, "11-2", listOf("1234567890123" to "2분", "5618번" to "4분"), large = true,
                )
            }
        }
    }

    private fun Notification.verifyFocusCard(
        host: Context,
        key: String,
        route: String,
        following: List<Pair<String, String>>,
        large: Boolean = false,
    ): Int {
        val remote = requireNotNull(extras.getParcelable(key, RemoteViews::class.java))
        val card = remote.apply(host, FrameLayout(host)) as ViewGroup
        val width = (320 * host.resources.displayMetrics.density).toInt()
        card.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        card.layout(0, 0, width, card.measuredHeight)

        fun bounds(id: Int): Rect {
            val view = card.requireViewById<View>(id)
            return Rect(0, 0, view.width, view.height).also { card.offsetDescendantRectToMyCoords(view, it) }
        }
        fun assertVisible(id: Int, visible: Boolean) {
            assertEquals(if (visible) View.VISIBLE else View.GONE, card.requireViewById<View>(id).visibility)
        }
        fun assertLabel(id: Int, expected: String) {
            val text = card.requireViewById<TextView>(id)
            assertEquals(expected, text.text.toString())
            assertTrue("$expected must be visible on one line", text.width > 0 && text.lineCount == 1)
            val layout = requireNotNull(text.layout)
            assertEquals("$expected must not be ellipsized", 0, layout.getEllipsisCount(0))
            assertEquals("$expected must not be clipped", expected.length, layout.getLineEnd(0))
            assertTrue("$expected exceeds its view", layout.getLineWidth(0) <= layout.width + 1f)
        }
        assertLabel(R.id.focus_route, "${route}번")
        val timer = bounds(R.id.focus_timer)
        val primary = bounds(R.id.focus_route)
        if (large) {
            assertEquals(R.layout.dash_focus_card_long, remote.layoutId)
            assertTrue(primary.bottom <= timer.top)
        } else {
            assertEquals(R.layout.dash_focus_card, remote.layoutId)
            assertTrue(primary.right <= timer.left)
        }
        assertVisible(R.id.focus_divider, following.isNotEmpty())
        assertVisible(R.id.focus_following, following.isNotEmpty())
        assertVisible(R.id.focus_second, following.isNotEmpty())
        assertVisible(R.id.focus_third, following.size == 2)
        if (following.isNotEmpty()) {
            val divider = bounds(R.id.focus_divider)
            assertTrue(maxOf(timer.right, primary.right) <= divider.left && divider.right <= bounds(R.id.focus_second).left)
        }
        if (following.size == 2) assertTrue(bounds(R.id.focus_second).bottom <= bounds(R.id.focus_third).top)
        following.forEachIndexed { index, (number, label) ->
            val routeId = if (index == 0) R.id.focus_second_route else R.id.focus_third_route
            val timeId = if (index == 0) R.id.focus_second_time else R.id.focus_third_time
            assertLabel(routeId, number)
            assertLabel(timeId, label)
            assertTrue(bounds(routeId).right <= bounds(timeId).left && bounds(timeId).right <= width)
        }
        return timer.left
    }

    @Test
    fun oversizedOemPayloadLeavesStandardTimerIntact() {
        // The UTF-8 route appears in multiple OEM fields. Keep the standard title under 1,024 characters.
        val number = "가".repeat(900)
        assertTrue(number.toByteArray(Charsets.UTF_8).size * 2 > 3_072)
        val first = buses.first()
        val notification = build(true, 0, listOf(first.copy(busRoute = first.busRoute.copy(number = number))))
        notification.assertPromotionRequested(true)
        notification.assertLiveTimer(point.name, number, notification.`when`, null)
        assertFalse(notification.extras.keySet().any { it.startsWith("miui.focus.") })
    }

    @Test
    fun deniedOrUnsupportedUsesOnlyStandardTimer() {
        val notification = build(false, 0)
        notification.assertPromotionRequested(true)
        notification.assertLiveTimer(point.name, "88", notification.`when`, "160번 5분 · 600번 9분")
        assertFalse(notification.extras.keySet().any { it.startsWith("miui.focus.") })
    }

    @Test
    fun simultaneousArrivalsLeaveOnlyTheThirdBus() {
        val predictions = listOf(buses[0], buses[1].copy(timeUntilArrival = 134.seconds), buses[2])
        val first = build(false, 0, predictions)
        first.assertLiveTimer(point.name, "88", first.`when`, "160번 2분 · 600번 9분")
        val last = build(false, 134, predictions)
        last.assertLiveTimer(point.name, "600", last.`when`, null)
    }

    private fun Notification.assertPromotionRequested(expected: Boolean) {
        if (Build.VERSION.SDK_INT >= 36) {
            // The typed getter is only available from 36.1. Check the request, not the OS decision.
            assertEquals(expected, extras.getBoolean("android.requestPromotedOngoing", false))
        }
    }
}

// NotificationManager may briefly return the previous session with the same notification ID.
internal fun NotificationManager.awaitLiveCard(expectedWhen: Long?): Notification? {
    val deadline = SystemClock.elapsedRealtime() + 5_000
    while (true) {
        val card = activeNotifications.firstOrNull { it.id == LiveArrivalsController.NOTIFICATION_ID }?.notification
        if (card?.`when` == expectedWhen) return card
        check(SystemClock.elapsedRealtime() < deadline) {
            "Expected live card at $expectedWhen, found ${card?.`when`}"
        }
        SystemClock.sleep(50)
    }
}

internal fun Notification.assertLiveTimer(
    pointName: String,
    number: String,
    arrivalMillis: Long,
    summary: String?,
) {
    assertEquals("${number}번", extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
    assertEquals(if (summary == null) null else pointName, extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
    assertEquals(summary, extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString())
    if (summary == null) {
        assertNull(extras.getString(Notification.EXTRA_TEMPLATE))
    } else {
        assertEquals(Notification.BigTextStyle::class.java.name, extras.getString(Notification.EXTRA_TEMPLATE))
    }
    assertEquals(arrivalMillis, `when`)
    assertTrue(extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
    assertTrue(extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
}
