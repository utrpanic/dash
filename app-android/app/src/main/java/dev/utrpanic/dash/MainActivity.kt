package dev.utrpanic.dash

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.utrpanic.dash.ui.navigation.DashNavigation
import dev.utrpanic.dash.ui.currentboardingpoint.CurrentBoardingPointViewModel
import dev.utrpanic.dash.ui.theme.DashTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DashTheme {
                val container = (application as DashApplication).container
                val home = viewModel {
                    CurrentBoardingPointViewModel(container.boardingPointRepository, container.locationProvider, container.busArrivalRepository)
                }
                val context = LocalContext.current
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions(),
                ) { home.resolveFromCurrentLocation() }

                LaunchedEffect(Unit) {
                    if (savedInstanceState != null && !home.state.value.isLoadingConfiguration) return@LaunchedEffect
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        home.resolveFromCurrentLocation()
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    }
                }

                DashNavigation(container, home)
            }
        }
    }
}
