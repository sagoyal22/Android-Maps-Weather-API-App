package com.cs407.climark.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cs407.climark.ui.viewModels.MapViewModel
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch
import java.time.LocalDate
import com.cs407.climark.R
import com.cs407.climark.ui.viewModels.WeatherDay



@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun MapScreen(
    viewModel: MapViewModel = viewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Fallback camera (UW–Madison)
    val defaultLocation = LatLng(43.0731, -89.4012)

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLocation, 12f)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted =
            result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    result[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        viewModel.updateLocationPermission(granted)
        if (granted) {
            viewModel.initializeLocationClient(context)
            viewModel.getCurrentLocation()
        }
    }

    LaunchedEffect(Unit) {
        if (!uiState.locationPermissionGranted) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            viewModel.initializeLocationClient(context)
            viewModel.getCurrentLocation()
        }
    }

    LaunchedEffect(uiState.currentLocation) {
        uiState.currentLocation?.let { location ->
            cameraPositionState.position = CameraPosition.fromLatLngZoom(location, 15f)
        }
    }
    LaunchedEffect(uiState.isDeleteMarkerMode) {
        if (uiState.isDeleteMarkerMode) {
            snackbarHostState.showSnackbar(
                message = "Delete mode: tap a marker to remove",
                actionLabel = "Cancel",
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
        }
    }
    LaunchedEffect(uiState.isAddMarkerMode) {
        if (uiState.isAddMarkerMode) {
            snackbarHostState.showSnackbar(
                message = "Tap anywhere on the map to drop a marker",
                actionLabel = "Cancel",
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
        }
    }

    // ---------------- UI ----------------
    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { paddingValues ->
        Box(Modifier.fillMaxSize()
            .padding(paddingValues)) {

        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            onMapClick = { latLng ->
                if (uiState.showWeatherCard) {
                    viewModel.dismissWeatherCard()
                    return@GoogleMap
                }

                if (uiState.isDeleteMarkerMode) {
                    viewModel.cancelModes()
                } else {
                    // Normal flow: maybe add marker if add-mode is active
                    viewModel.handleMapTap(latLng)
                }
            }
        )  {
            uiState.currentLocation?.let { loc ->
                MarkerComposable(state = MarkerState(position = loc)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color(0xFF1E88E5), CircleShape)
                            .border(3.dp, Color.White, CircleShape)
                    )
                }
            }

            // 2) All user-added markers (red dots)
            uiState.markers.forEach { latLng ->
                MarkerComposable(state = MarkerState(position = latLng),onClick = {
                    if (uiState.isDeleteMarkerMode) {
                        viewModel.handleMarkerClick(latLng)
                        true
                    } else {
                        viewModel.selectMarkerAndLoadWeather(latLng)
                        coroutineScope.launch {
                            cameraPositionState.animate(
                                update = CameraUpdateFactory.newLatLngZoom(latLng, 15f),
                                durationMs = 500
                            )
                        }
                        true
                    }
                }) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(Color(0xFFE53935), CircleShape)
                            .border(2.dp, Color.White, CircleShape)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Add marker
            FloatingActionButton(
                onClick = { viewModel.startAddMarkerMode()
                    viewModel.dismissWeatherCard()  },
                containerColor = if (uiState.isAddMarkerMode)
                    MaterialTheme.colorScheme.secondary
                else
                    MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add marker")
            }



            // Delete marker mode
            FloatingActionButton(
                onClick = { viewModel.startDeleteMarkerMode()
                    viewModel.dismissWeatherCard()},
                containerColor = if (uiState.isDeleteMarkerMode)
                    MaterialTheme.colorScheme.error
                else
                    MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete marker")
            }

            // Re-center
            FloatingActionButton(
                onClick = {
                    viewModel.dismissWeatherCard()
                    val target = uiState.currentLocation ?: defaultLocation
                    coroutineScope.launch {
                        cameraPositionState.animate(
                            update = CameraUpdateFactory.newLatLngZoom(target, 15f),
                            durationMs = 600
                        )
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )





            {
                Icon(Icons.Filled.LocationOn, contentDescription = "Your location")
            }
        }
            if (uiState.showWeatherCard && uiState.isWeatherLoading) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp),
                    tonalElevation = 6.dp,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        text = "Loading weather…",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (uiState.showWeatherCard && !uiState.isWeatherLoading) {
                WeatherInfoCard(
                    selected = uiState.selectedMarker,
                    days = uiState.weatherDays,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                )
            }
        }
    }
}


// Main weather card
@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun WeatherInfoCard(
    selected: LatLng?,
    days: List<WeatherDay>,
    modifier: Modifier = Modifier
) {
    if (selected == null || days.isEmpty()) return

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = "Location: ${"%.2f".format(selected.latitude)}°, ${"%.2f".format(selected.longitude)}°",
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(days) { day ->
                    val isToday = isTodayIso(day.dateIso)
                    DayTile(day, isToday)
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.O)
@Composable
private fun DayTile(day: WeatherDay, isToday: Boolean) {
    val bg = if (isToday)
        MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
    else
        MaterialTheme.colorScheme.surfaceVariant

    Surface(
        color = bg,
        shape = MaterialTheme.shapes.small
    ) {
        Column(
            Modifier
                .width(96.dp)
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val label = runCatching {
                val d = LocalDate.parse(day.dateIso)
                d.dayOfWeek.name.take(3)
            }.getOrDefault(day.dateIso)

            Text(label, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))

            Image(
                painter = painterResource(id = weatherIconRes(day.weatherCode)),
                contentDescription = "Weather icon",
                modifier = Modifier.size(40.dp)
            )

            Spacer(Modifier.height(6.dp))

            Text("💧 ${day.precipProbMax}%", style = MaterialTheme.typography.labelMedium)
            Text(
                "↑ ${day.maxTemp.toInt()}°  ↓ ${day.minTemp.toInt()}°",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

private fun weatherIconRes(code: Int): Int = when (code) {
    0 -> R.drawable.sunny
    1, 2 -> R.drawable.partlycloudy
    3 -> R.drawable.foggy
    in 45..48 -> R.drawable.foggy
    in 51..67 -> R.drawable.drizzle
    in 71..77 -> R.drawable.snowy
    in 80..82 -> R.drawable.rainy
    in 95..99 -> R.drawable.thunderstorm
    else -> R.drawable.sunny
}

@RequiresApi(Build.VERSION_CODES.O)
private fun isTodayIso(isoDate: String): Boolean {
    return try {
        val today = LocalDate.now()
        val d = LocalDate.parse(isoDate)
        d == today
    } catch (_: Exception) { false }
}

data class WeatherDay(
    val dateIso: String,
    val maxTemp: Double,
    val minTemp: Double,
    val precipProbMax: Int,
    val weatherCode: Int
)