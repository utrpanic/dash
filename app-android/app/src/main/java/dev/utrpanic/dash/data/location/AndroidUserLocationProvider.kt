package dev.utrpanic.dash.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import dev.utrpanic.dash.domain.location.UserLocation
import dev.utrpanic.dash.domain.location.UserLocationProvider
import dev.utrpanic.dash.domain.location.UserLocationUnavailableException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AndroidUserLocationProvider(context: Context) : UserLocationProvider {
    private val applicationContext = context.applicationContext
    private val locationManager = applicationContext.getSystemService(LocationManager::class.java)

    private val providers = listOf(
        LocationManager.FUSED_PROVIDER,
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
    )

    override suspend fun lastKnownLocation(): UserLocation? = withContext(Dispatchers.IO) {
        checkPermission()
        val enabled = locationManager.getProviders(true)
        val latest = providers.filter { it in enabled }
            .mapNotNull { locationManager.getLastKnownLocation(it) }
            .filter { it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
            .maxByOrNull { it.elapsedRealtimeNanos } ?: return@withContext null
        UserLocation(latest.latitude, latest.longitude)
    }

    private fun checkPermission() {
        val hasFineLocation = ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFineLocation && !hasCoarseLocation) throw SecurityException("Location permission is not granted")
    }

    override suspend fun currentLocation(): UserLocation {
        checkPermission()
        val enabled = locationManager.getProviders(true)
        val provider = providers.firstOrNull { it in enabled }
            ?: throw UserLocationUnavailableException()

        return suspendCancellableCoroutine { continuation ->
            val cancellationSignal = CancellationSignal()
            continuation.invokeOnCancellation { cancellationSignal.cancel() }
            locationManager.getCurrentLocation(
                provider,
                cancellationSignal,
                applicationContext.mainExecutor,
            ) { location ->
                if (location == null) {
                    continuation.resumeWithException(UserLocationUnavailableException())
                } else {
                    continuation.resume(UserLocation(location.latitude, location.longitude))
                }
            }
        }
    }
}
