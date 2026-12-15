package dev.utrpanic.dash.ui.livearrivals

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull

private val xiaomiBrands = setOf("xiaomi", "redmi", "poco")

internal fun isXiaomiDevice(manufacturer: String, brand: String): Boolean =
    manufacturer.lowercase() in xiaomiBrands || brand.lowercase() in xiaomiBrands

internal fun canShowHyperIsland(protocol: () -> Int, permission: () -> Boolean): Boolean = try {
    protocol() >= 3 && permission()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    false
}

internal suspend fun CoroutineScope.hyperIslandEnabled(context: Context): Boolean {
    if (!isXiaomiDevice(Build.MANUFACTURER, Build.BRAND)) return false
    // The provider call can block in Binder. Bound only the wait, not the blocking call.
    val check = async(Dispatchers.IO) {
        val resolver = context.contentResolver
        canShowHyperIsland(
            protocol = { Settings.System.getInt(resolver, "notification_focus_protocol", 0) },
            permission = {
                val uri = Uri.parse("content://miui.statusbar.notification.public")
                val args = Bundle().apply { putString("package", context.packageName) }
                resolver.call(uri, "canShowFocus", null, args)?.getBoolean("canShowFocus", false) == true
            },
        )
    }
    return try {
        withTimeoutOrNull(500L) { check.await() } == true
    } finally {
        check.cancel()
    }
}
