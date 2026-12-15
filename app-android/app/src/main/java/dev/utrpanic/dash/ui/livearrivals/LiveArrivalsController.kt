package dev.utrpanic.dash.ui.livearrivals

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import dev.utrpanic.dash.domain.model.LiveArrivals
import dev.utrpanic.dash.ui.components.dashLiveArrivalsNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class LiveArrivalsController(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var updates: Job? = null

    fun stop() {
        updates?.cancel()
        updates = null
        manager.cancel(NOTIFICATION_ID)
    }

    fun show(arrivals: LiveArrivals) {
        updates?.cancel()
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ||
            !manager.areNotificationsEnabled()
        ) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "라이브 도착 정보", NotificationManager.IMPORTANCE_LOW)
        )
        val intent = Intent().apply {
            component = entryComponent(context)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_POINT, arrivals.pointId)
        }
        val tap = PendingIntent.getActivity(
            context, NOTIFICATION_ID, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        updates = scope.launch {
            var posted = false
            var useHyperIsland = hyperIslandEnabled(context)
            while (true) {
                val now = System.currentTimeMillis()
                val frame = arrivals.frameAt(now) ?: break
                // The user can dismiss the card. Never recreate it on a later minute boundary.
                if (posted && manager.activeNotifications.none { it.id == NOTIFICATION_ID }) return@launch
                // Keep the same notification through every handoff, even if the process
                // resumes late. Only the session deadline may remove it automatically.
                val timeout = frame.expiresAt - now
                try {
                    val notification = dashLiveArrivalsNotification(
                        context, CHANNEL_ID, tap, arrivals.pointName, frame.rows, timeout,
                        initialRouteNumbers = arrivals.initialRouteNumbers,
                        hyperIslandEnabled = useHyperIsland,
                    )
                    manager.notify(NOTIFICATION_ID, notification)
                } catch (error: RuntimeException) {
                    if (useHyperIsland) {
                        // Retry once with the stock notification and a fresh expiry check.
                        useHyperIsland = false
                        continue
                    }
                    if (error is SecurityException) return@launch
                    throw error
                }
                posted = true
                // SystemUI handles every second. Rebuild only on a change of row or minute.
                delay((frame.nextUpdateAt - System.currentTimeMillis()).coerceAtLeast(100L))
            }
            manager.cancel(NOTIFICATION_ID)
        }
    }

    companion object {
        const val NOTIFICATION_ID = 7201
        private const val CHANNEL_ID = "live-arrivals"
        private const val EXTRA_POINT = "pointId"

        // This private alias prevents callers of the exported launcher from choosing a point.
        private fun entryComponent(context: Context) = ComponentName(context, "dev.utrpanic.dash.OpenLiveArrivals")

        fun consumePoint(context: Context, intent: Intent, restoring: Boolean = false): String? {
            if (intent.component != entryComponent(context)) return null
            val pointId = intent.getStringExtra(EXTRA_POINT)
            intent.removeExtra(EXTRA_POINT)
            // Recents can supply the task's original, unmodified launch intent after process death.
            if (restoring || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
            return pointId
        }
    }
}
