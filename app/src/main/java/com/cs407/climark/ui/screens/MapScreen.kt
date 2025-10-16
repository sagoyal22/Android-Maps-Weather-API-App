package com.cs407.climark.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState


@Composable
fun MapScreen() {
    // Defines a state object that controls the camera's position on the map
    val initLocation = LatLng(1.35, 103.87)  // Hardcoded coordinates (Singapore)
    val cameraPositionState = rememberCameraPositionState {

// Sets the initial position and zoom level of the map
        position = CameraPosition.fromLatLngZoom(initLocation, 12f)
        // The GoogleMap composable displays the map UI inside your Compose layout
    }
    GoogleMap(
        modifier = Modifier.fillMaxSize(),
        cameraPositionState = cameraPositionState
    ) {
        // Add a simple marker to the map at the coordinates of initLocation.
        // The 'state' holds the position of the marker.
        // 'title' and 'snippet' define the text shown when the user taps the marker.
        MarkerComposable(
            state = MarkerState(position = initLocation),
            content = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            Color.Blue,
                            shape = CircleShape
                        )
                        .border(
                            3.dp,
                            Color.White,
                            CircleShape
                        )
                )
            }
        )
    }
}
