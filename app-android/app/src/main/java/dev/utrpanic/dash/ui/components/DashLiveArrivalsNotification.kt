package dev.utrpanic.dash.ui.components

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import dev.utrpanic.dash.R
import dev.utrpanic.dash.domain.model.LiveArrivalRow
import dev.utrpanic.dash.ui.theme.BrandMint

internal val LiveArrivalRow.remainingLabel: String
    get() = if (remainingMinutes == 0) "곧 도착" else "${remainingMinutes}분"

internal fun dashLiveArrivalsNotification(
    context: Context,
    channelId: String,
    contentIntent: PendingIntent,
    pointName: String,
    rows: List<LiveArrivalRow>,
    timeoutMillis: Long,
    initialRouteNumbers: List<String>,
    hyperIslandEnabled: Boolean = false,
): Notification {
    val active = rows.first { it.isTimer }
    val followingRows = rows.filterNot { it.isTimer }
    val following = followingRows.joinToString(" · ") { row ->
        "${row.routeNumber}번 ${row.remainingLabel}"
    }
    val builder = Notification.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_live_arrivals)
        .setColor(BrandMint.toArgb())
        .setCategory(Notification.CATEGORY_STATUS)
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .setContentTitle("${active.routeNumber}번")
        .setContentIntent(contentIntent)
        .setOnlyAlertOnce(true)
        .setOngoing(true)
        .setTimeoutAfter(timeoutMillis)
        .setShowWhen(true)
        .setWhen(active.arrivalEpochMillis)
        .setUsesChronometer(true)
        .setChronometerCountDown(true)
    if (following.isNotEmpty()) {
        builder.setContentText(pointName)
            .setStyle(Notification.BigTextStyle().bigText(following))
    }
    if (hyperIslandEnabled) {
        builder.dashHyperIsland(context, following, active, timeoutMillis, followingRows, initialRouteNumbers)
    }
    if (!builder.extras.containsKey(HyperIslandParam)) {
        if (Build.VERSION.SDK_INT >= 37) {
            builder.setRequestPromotedOngoing(true)
        } else if (Build.VERSION.SDK_INT == 36) {
            // The builder method was added in 36.1. Android 16 also reads the same extra directly.
            builder.extras.putBoolean("android.requestPromotedOngoing", true)
        }
    }
    return builder.build()
}
