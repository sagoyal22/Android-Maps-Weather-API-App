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
import retrofit2.converter.gson.GsonConverterFactory

// ---------- UI models ----------

data class WeatherDay(
    val dateIso: String,
    val maxTemp: Double,
    val minTemp: Double,
    val precipProbMax: Int,
    val weatherCode: Int
)

data class MapState(
    val markers: List<LatLng> = emptyList(),
    val currentLocation: LatLng? = null,
    val locationPermissionGranted: Boolean = false,

    val isLoading: Boolean = false,
    val error: String? = null,

    val isAddMarkerMode: Boolean = false,
    val isDeleteMarkerMode: Boolean = false,

    val selectedMarker: LatLng? = null,
    val weatherDays: List<WeatherDay> = emptyList(),
    val showWeatherCard: Boolean = false,
    val isWeatherLoading: Boolean = false,
)


class MapViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MapState())
    val uiState = _uiState.asStateFlow()

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    fun initializeLocationClient(context: Context) {
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
    }

    fun getCurrentLocation() {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                val location = fusedLocationClient.lastLocation.await()
                if (location != null) {
                    _uiState.value = _uiState.value.copy(
                        currentLocation = LatLng(location.latitude, location.longitude),
                        isLoading = false
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = "Unable to retrieve location. Try again later."
                    )
                }
            } catch (e: SecurityException) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Location permission not granted."
                )
            } catch (e: Exception) {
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

    // ---- Modes ----
    fun startAddMarkerMode() {
        _uiState.value = _uiState.value.copy(
            isAddMarkerMode = true,
            isDeleteMarkerMode = false,
            showWeatherCard = false
        )
    }

    fun startDeleteMarkerMode() {
        _uiState.value = _uiState.value.copy(
            isDeleteMarkerMode = true,
            isAddMarkerMode = false,
            showWeatherCard = false
        )
    }

    fun cancelModes() {
        _uiState.value = _uiState.value.copy(
            isAddMarkerMode = false,
            isDeleteMarkerMode = false
        )
    }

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
                _uiState.value = state.copy(isDeleteMarkerMode = false)
            }
            else -> Unit
        }
    }

    fun handleMarkerClick(marker: LatLng) {
        val state = _uiState.value
        if (state.isDeleteMarkerMode) {
            _uiState.value = state.copy(
                markers = state.markers.filterNot { it == marker },
                isDeleteMarkerMode = false
            )
        }
    }

    fun selectMarkerAndLoadWeather(latLng: LatLng) {
        _uiState.value = _uiState.value.copy(
            selectedMarker = latLng,
            showWeatherCard = true,
            isWeatherLoading = true,
            weatherDays = emptyList(),
            error = null
        )

        viewModelScope.launch {
            try {
                val resp = RetrofitInstance.weatherApi.getWeatherData(
                    latitude = latLng.latitude,
                    longitude = latLng.longitude
                )
                val days = resp.toWeatherDays()
                _uiState.value = _uiState.value.copy(
                    weatherDays = days,
                    isWeatherLoading = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isWeatherLoading = false,
                    error = "Failed to fetch weather: ${e.localizedMessage}"
                )
            }
        }
    }

    fun dismissWeatherCard() {
        _uiState.value = _uiState.value.copy(
            showWeatherCard = false,
            isWeatherLoading = false,
            weatherDays = emptyList(),
            selectedMarker = null
        )
    }
}

// ---------- WEATHER API  ----------

data class WeatherApiResponse(
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val daily: DailyData
)

data class DailyData(
    val time: List<String>,
    val temperature_2m_max: List<Double>,
    val temperature_2m_min: List<Double>,
    val precipitation_probability_max: List<Int>,
    val weathercode: List<Int>
)

private fun WeatherApiResponse.toWeatherDays(): List<WeatherDay> {
    val size = listOf(
        daily.time.size,
        daily.temperature_2m_max.size,
        daily.temperature_2m_min.size,
        daily.precipitation_probability_max.size,
        daily.weathercode.size
    ).minOrNull() ?: 0

    return (0 until size).map { i ->
        WeatherDay(
            dateIso = daily.time[i],
            maxTemp = daily.temperature_2m_max[i],
            minTemp = daily.temperature_2m_min[i],
            precipProbMax = daily.precipitation_probability_max[i],
            weatherCode = daily.weathercode[i]
        )
    }
}

interface WeatherApiService {
    @retrofit2.http.GET("v1/forecast")
    suspend fun getWeatherData(
        @retrofit2.http.Query("latitude") latitude: Double,
        @retrofit2.http.Query("longitude") longitude: Double,
        @retrofit2.http.Query("daily")
        daily: String = "temperature_2m_max,temperature_2m_min,precipitation_probability_max,weathercode",
        @retrofit2.http.Query("timezone") timezone: String = "auto",
        @retrofit2.http.Query("past_days") pastDays: Int = 2,
        @retrofit2.http.Query("forecast_days") forecastDays: Int = 4
    ): WeatherApiResponse
}

object RetrofitInstance {
    private const val BASE_URL = "https://api.open-meteo.com/"

    val weatherApi: WeatherApiService by lazy {
        retrofit2.Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WeatherApiService::class.java)
    }
}
