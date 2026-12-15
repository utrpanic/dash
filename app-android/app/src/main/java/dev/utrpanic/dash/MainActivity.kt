package dev.utrpanic.dash

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.utrpanic.dash.ui.currentboardingpoint.CurrentBoardingPointViewModel
import dev.utrpanic.dash.ui.livearrivals.LiveArrivalsController
import dev.utrpanic.dash.ui.navigation.DashNavigation
import dev.utrpanic.dash.ui.navigation.DashNavigationViewModel
import dev.utrpanic.dash.ui.theme.DashTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as DashApplication).container
    private val navigation by viewModels<DashNavigationViewModel>()
    private val home by viewModels<CurrentBoardingPointViewModel> {
        viewModelFactory {
            initializer {
                CurrentBoardingPointViewModel(
                    container.boardingPointRepository, container.locationProvider, container.busArrivalRepository,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DashTheme {
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions(),
                ) { home.resolveInitialLocation() }

                LaunchedEffect(Unit) {
                    if (savedInstanceState != null && !home.state.value.isLoadingConfiguration) return@LaunchedEffect
                    val livePointId = LiveArrivalsController.consumePoint(
                        this@MainActivity, intent, restoring = savedInstanceState != null,
                    )
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (livePointId != null || granted) {
                        home.resolveInitialLocation(livePointId)
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    }
                }

                val notificationPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) {}
                val state by home.state.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.RESUMED)
                val onHome = navigation.backStack.size == 1
                LaunchedEffect(state.lastUpdatedAt, onHome) {
                    if (!onHome || state.liveArrivals()?.frameAt(System.currentTimeMillis()) == null) return@LaunchedEffect
                    val settings = getSharedPreferences("live-arrivals", MODE_PRIVATE)
                    if (!settings.getBoolean("permissionRequested", false) &&
                        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        settings.edit().putBoolean("permissionRequested", true).apply()
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                DashNavigation(container, home, navigation)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val pointId = LiveArrivalsController.consumePoint(this, intent) ?: return
        home.openLiveArrivals(pointId)
    }

    override fun onStart() {
        super.onStart()
        container.liveArrivals.stop()
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations || navigation.backStack.size != 1) return
        home.state.value.liveArrivals()?.let(container.liveArrivals::show)
    }
}
