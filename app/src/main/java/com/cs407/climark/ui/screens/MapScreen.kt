package com.cs407.climark.ui.screens

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

@Composable
fun MapScreen(
    viewModel: MapViewModel = viewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Fallback camera (UW–Madison) – camera only, not a default marker
    val defaultLocation = LatLng(43.0731, -89.4012)

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLocation, 12f)
    }

    // ---- Permissions bootstrap ----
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


    // Keep camera in sync the first time we actually get a location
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
                if (uiState.isDeleteMarkerMode) {
                    // Tap outside → cancel deletion mode
                    viewModel.cancelModes()
                } else {
                    // Normal flow: maybe add marker if add-mode is active
                    viewModel.handleMapTap(latLng)
                }
            }
        )  {
            // 1) Current location as a blue dot (if available)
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
                        true  // consume
                    } else {
                        false // no-op in normal mode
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

        // Column of FABs (kept clear of Google’s zoom controls)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Add marker
            FloatingActionButton(
                onClick = { viewModel.startAddMarkerMode() },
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
                onClick = { viewModel.startDeleteMarkerMode() },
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
            ) {
                Icon(Icons.Filled.LocationOn, contentDescription = "Your location")
            }
        }
    }
}
    }