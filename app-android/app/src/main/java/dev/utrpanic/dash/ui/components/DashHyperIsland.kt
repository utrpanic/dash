package dev.utrpanic.dash.ui.components

import android.app.Notification
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import dev.utrpanic.dash.R
import dev.utrpanic.dash.domain.model.LiveArrivalRow
import dev.utrpanic.dash.ui.theme.BrandMint
import dev.utrpanic.dash.ui.theme.DashDarkSecondaryText
import dev.utrpanic.dash.ui.theme.DashDarkText
import dev.utrpanic.dash.ui.theme.DashSecondaryText
import dev.utrpanic.dash.ui.theme.DashText
import dev.utrpanic.dash.ui.theme.MintOnLight
import org.json.JSONException
import org.json.JSONObject

internal const val HyperIslandParam = "miui.focus.param"
private const val BusPicture = "miui.focus.pic_bus"
private const val MaxPayloadBytes = 3072

/** The controller checks the Xiaomi notification protocol and focus permission before use. */
internal fun Notification.Builder.dashHyperIsland(
    context: Context,
    following: String,
    active: LiveArrivalRow,
    timeoutMillis: Long,
    followingRows: List<LiveArrivalRow>,
    initialRouteNumbers: List<String>,
) {
    val now = System.currentTimeMillis()
    if (!active.isTimer || active.arrivalEpochMillis <= now || timeoutMillis <= 0) return

    // Finish the optional OEM extras before modifying the standard notification.
    val extras = try {
        val route = "${active.routeNumber}번"
        val base = SystemClock.elapsedRealtime() + (active.arrivalEpochMillis - now)
        val params = islandParams(route, following, now, active.arrivalEpochMillis, timeoutMillis)
        val payload = JSONObject().put("param_v2", params).toString()
        val custom = JSONObject()
            .put("ticker", route)
            .put("tickerPic", BusPicture)
            .put("enableFloat", false)
            .put("updatable", true)
            .put("isShowNotification", true)
            .put("islandFirstFloat", false)
            .put("timeout", params.getLong("timeout"))
            .put("param_island", params.getJSONObject("param_island"))
            .toString()
        if (payload.toByteArray(Charsets.UTF_8).size > MaxPayloadBytes ||
            custom.toByteArray(Charsets.UTF_8).size > MaxPayloadBytes
        ) return
        val pictures = Bundle().apply {
            putParcelable(BusPicture, Icon.createWithResource(context, R.drawable.ic_live_arrivals))
        }
        val layout = focusLayout(context, initialRouteNumbers)
        val firstLabel = layout.first.labels.getValue(active.routeNumber)
        Bundle().apply {
            putString(HyperIslandParam, payload)
            putString("miui.focus.param.custom", custom)
            putString("miui.focus.ticker", route)
            putBundle("miui.focus.pics", pictures)
            putParcelable("miui.focus.rv", focusCard(context, layout, firstLabel, followingRows, base, dark = false))
            putParcelable("miui.focus.rvNight", focusCard(context, layout, firstLabel, followingRows, base, dark = true))
        }
    } catch (_: JSONException) {
        return
    } catch (_: RuntimeException) {
        return
    }
    addExtras(extras)
}

private data class RouteColumn(val sizePx: Float, val labels: Map<String, String>)
private data class FocusLayout(val resource: Int, val first: RouteColumn, val following: RouteColumn)

private fun focusLayout(context: Context, numbers: List<String>): FocusLayout {
    val metrics = context.resources.displayMetrics
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    // Use the narrow 320dp host as a baseline, even if the app window is wider.
    // Every original route can become the first bus. Size the columns once for that set.
    fun fit(sp: Float, budgetDp: Float, minDp: Float, typeface: Typeface): RouteColumn {
        val budget = budgetDp * metrics.density
        val minPx = minDp * metrics.density
        paint.typeface = typeface
        paint.textSize = minPx
        val labels = numbers.associateWith { number ->
            // Only the Korean suffix may be omitted. Longer numbers wrap instead of truncating.
            val label = "${number}번"
            if (paint.measureText(label) > budget) number else label
        }
        paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics)
        val width = labels.values.maxOf { paint.measureText(it) }
        val size = if (width <= budget) paint.textSize else (paint.textSize * budget / width).coerceAtLeast(minPx)
        return RouteColumn(size, labels)
    }
    // 45% of the leading 52% column after padding and the timer gap leaves ~60dp.
    paint.typeface = Typeface.DEFAULT_BOLD
    paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 18f, metrics)
    val stacked = numbers.any { paint.measureText("${it}번") > 59f * metrics.density }
    return if (stacked) {
        FocusLayout(
            R.layout.dash_focus_card_long,
            fit(16f, 116f, 12f, Typeface.DEFAULT_BOLD),
            fit(14f, 88f, 11f, Typeface.DEFAULT),
        )
    } else {
        FocusLayout(
            R.layout.dash_focus_card,
            fit(18f, 59f, 12f, Typeface.DEFAULT_BOLD),
            fit(14f, 65f, 11f, Typeface.DEFAULT),
        )
    }
}

private fun focusCard(
    context: Context,
    layout: FocusLayout,
    route: String,
    following: List<LiveArrivalRow>,
    base: Long,
    dark: Boolean,
): RemoteViews = RemoteViews(context.packageName, layout.resource).apply {
    val accent = if (dark) BrandMint else MintOnLight
    setTextViewText(R.id.focus_route, route)
    setTextViewTextSize(R.id.focus_route, TypedValue.COMPLEX_UNIT_PX, layout.first.sizePx)
    setTextColor(R.id.focus_route, (if (dark) DashDarkText else DashText).toArgb())
    setTextColor(R.id.focus_timer, accent.toArgb())
    setChronometerCountDown(R.id.focus_timer, true)
    setChronometer(R.id.focus_timer, base, null, true)
    val secondary = if (dark) DashDarkSecondaryText else DashSecondaryText
    val visibility = if (following.isEmpty()) View.GONE else View.VISIBLE
    setViewVisibility(R.id.focus_following, visibility)
    setViewVisibility(R.id.focus_divider, visibility)
    setInt(R.id.focus_divider, "setBackgroundColor", secondary.copy(alpha = 0.25f).toArgb())

    fun bindRow(row: LiveArrivalRow?, containerId: Int, routeId: Int, timeId: Int) {
        setViewVisibility(containerId, if (row == null) View.GONE else View.VISIBLE)
        setTextViewText(routeId, row?.let { layout.following.labels.getValue(it.routeNumber) }.orEmpty())
        setTextViewTextSize(routeId, TypedValue.COMPLEX_UNIT_PX, layout.following.sizePx)
        setTextViewText(timeId, row?.remainingLabel.orEmpty())
        setTextColor(routeId, secondary.toArgb())
        setTextColor(timeId, secondary.toArgb())
    }
    bindRow(following.getOrNull(0), R.id.focus_second, R.id.focus_second_route, R.id.focus_second_time)
    bindRow(following.getOrNull(1), R.id.focus_third, R.id.focus_third_route, R.id.focus_third_time)
}

private fun islandParams(route: String, following: String, now: Long, arrival: Long, timeoutMillis: Long): JSONObject {
    // Xiaomi uses seconds for the island and minutes for the focus notification.
    // Round up so the last partial interval never becomes the OEM default (zero).
    val seconds = (timeoutMillis - 1) / 1_000 + 1
    val minutes = (timeoutMillis - 1) / 60_000 + 1
    val picture = JSONObject().put("type", 1).put("pic", BusPicture)
    val timer = JSONObject()
        .put("timerType", -1)
        .put("timerSystemCurrent", now)
        .put("timerWhen", arrival)
    val bigIsland = JSONObject()
        .put(
            "imageTextInfoLeft",
            JSONObject()
                .put("type", 1)
                .put("picInfo", picture)
                .put("textInfo", JSONObject().put("title", route)),
        )
        .put("sameWidthDigitInfo", JSONObject().put("type", 1).put("timerInfo", timer))
    val island = JSONObject()
        .put("islandProperty", 1)
        .put("islandTimeout", seconds)
        .put("bigIslandArea", bigIsland)
        .put("smallIslandArea", JSONObject().put("picInfo", picture))
    // The focus card renders independently from the island. Use the same target for both timers.
    val highlightInfo = JSONObject()
        .put("timerInfo", timer)
        .put("picFunction", BusPicture)
        .put("content", route)
    if (following.isNotEmpty()) highlightInfo.put("subContent", following)
    return JSONObject()
        .put("protocol", 1)
        .put("business", "bus")
        .put("islandFirstFloat", false)
        .put("enableFloat", false)
        .put("updatable", true)
        .put("timeout", minutes)
        .put("ticker", route)
        .put("tickerPic", BusPicture)
        .put("highlightInfo", highlightInfo)
        .put("param_island", island)
}
