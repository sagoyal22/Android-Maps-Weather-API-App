package com.cs407.climark.ui.viewModels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await


data class MapState(
    // A list of markers currently displayed on the map
    val markers: List<LatLng> = emptyList(),
    // Stores the user's most recent location (if available)
    val currentLocation: LatLng? = null,
    // Tracks whether location permissions are granted
    val locationPermissionGranted: Boolean = false,
    // Indicates when location or map data is being loaded
    val isLoading: Boolean = false,
    // Stores any error message encountered
    val error: String? = null,

    val isAddMarkerMode: Boolean = false,
    val isDeleteMarkerMode: Boolean = false
)

class MapViewModel : ViewModel() {
    // Backing property (private) for state: MutableStateFlow allows us
    // to update data internally
    private val _uiState = MutableStateFlow(MapState())
    // Publicly exposed immutable StateFlow for the UI layer to observe changes safely
    val uiState = _uiState.asStateFlow()

    // FusedLocationProviderClient interacts with Android's location services
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    // Initializes the location client when a valid Context becomes available
    fun initializeLocationClient(context: Context) {
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
    }


    fun getCurrentLocation() {
        viewModelScope.launch {
            try {
                // Step 1: Set loading state and clear any previous errors
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)

                // Step 2: Try to get the last known location
                val locationResult = fusedLocationClient.lastLocation

                // Step 3: Wait for the task to complete and get the result
                val location = locationResult.await()

                if (location != null) {
                    // Step 4: If successful, update current location in the UI state
                    val currentLatLng = LatLng(location.latitude, location.longitude)
                    _uiState.value = _uiState.value.copy(
                        currentLocation = currentLatLng,
                        isLoading = false,
                        error = null
                    )
                } else {
                    // Step 5: Handle null location gracefully
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = "Unable to retrieve location. Try again later."
                    )
                }
            } catch (e: SecurityException) {
                // Handle missing location permission
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Location permission not granted."
                )
            } catch (e: Exception) {
                // Step 6: Handle any other exceptions
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Error retrieving location: ${e.localizedMessage}"
                )
            }
        }
    }

    fun updateLocationPermission(granted: Boolean) {
        _uiState.value = _uiState.value.copy(locationPermissionGranted = granted)
    }
    /** Enters one-shot add-marker mode (next tap adds a marker). */
    fun startAddMarkerMode() {
        _uiState.value = _uiState.value.copy(
            isAddMarkerMode = true,
            isDeleteMarkerMode = false
        )
    }

    fun startDeleteMarkerMode() {
        _uiState.value = _uiState.value.copy(
            isDeleteMarkerMode = true,
            isAddMarkerMode = false
        )
    }

    fun cancelModes() {
        _uiState.value = _uiState.value.copy(
            isAddMarkerMode = false,
            isDeleteMarkerMode = false
        )
    }


    /** Handle a plain map tap (used for add flow and to cancel delete flow) */
    fun handleMapTap(tap: LatLng) {
        val state = _uiState.value
        when {
            state.isAddMarkerMode -> {
                _uiState.value = state.copy(
                    markers = state.markers + tap,
                    isAddMarkerMode = false
                )
            }
            state.isDeleteMarkerMode -> {
                // Tapping outside markers cancels delete mode
                _uiState.value = state.copy(isDeleteMarkerMode = false)
            }
            else -> Unit
        }
    }

    /** Handle a user marker click while in delete mode */
    fun handleMarkerClick(marker: LatLng) {
        val state = _uiState.value
        if (state.isDeleteMarkerMode) {
            _uiState.value = state.copy(
                markers = state.markers.filterNot { it == marker },
                isDeleteMarkerMode = false
            )
        }
    }
}



