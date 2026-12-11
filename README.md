<h1 align="center">Climark — Map-Based Weather Explorer</h1>
<p align="center"><strong>Explore locations on an interactive map and retrieve coordinate-based weather forecasts.</strong></p>
<p align="center">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&amp;logoColor=white" />
  <img alt="Android" src="https://img.shields.io/badge/Android-API%2024%2B-3DDC84?logo=android&amp;logoColor=white" />
  <img alt="Google Maps" src="https://img.shields.io/badge/Google%20Maps-Compose-4285F4?logo=googlemaps&amp;logoColor=white" />
  <img alt="Open-Meteo" src="https://img.shields.io/badge/Open--Meteo-Weather%20API-087E8B" />
  <img alt="Retrofit" src="https://img.shields.io/badge/Retrofit-3.0.0-48B983" />
</p>

## Overview

Climark is an Android application developed as a UW–Madison CS 407 mobile development project. It connects an interactive Google Maps interface to the Open-Meteo weather API, allowing users to place markers at arbitrary geographic coordinates and retrieve daily weather data for those locations.

The app brings together **geospatial interaction, runtime permissions, asynchronous REST API integration, JSON transformation and reactive mobile UI**. It uses device location when available and otherwise centers the map on Madison, Wisconsin.

## Features

| Capability | Implementation |
| --- | --- |
| Interactive map | Google Maps Compose with custom marker composables |
| Device location | Fused Location Provider, using its last known location |
| Location permissions | Fine or coarse location access through Android Activity Result APIs |
| Marker management | Explicit add and delete modes; marker selection |
| Weather retrieval | Latitude/longitude requests to Open-Meteo through Retrofit |
| Weather display | Daily highs, lows, maximum precipitation probability and condition icons |
| Map interaction | Animated camera movement, recentering and dismissible forecast panel |
| Application state | Kotlin StateFlow, ViewModel and lifecycle-aware Compose collection |

### Weather visualization assets

<table>
  <tr>
    <td align="center"><img src="./app/src/main/res/drawable/sunny.png" width="70" alt="Sunny icon" /><br/>Sunny</td>
    <td align="center"><img src="./app/src/main/res/drawable/partlycloudy.png" width="70" alt="Partly cloudy icon" /><br/>Partly cloudy</td>
    <td align="center"><img src="./app/src/main/res/drawable/foggy.png" width="70" alt="Fog icon" /><br/>Foggy</td>
    <td align="center"><img src="./app/src/main/res/drawable/drizzle.png" width="70" alt="Drizzle icon" /><br/>Drizzle</td>
  </tr>
  <tr>
    <td align="center"><img src="./app/src/main/res/drawable/rainy.png" width="70" alt="Rain icon" /><br/>Rainy</td>
    <td align="center"><img src="./app/src/main/res/drawable/snowy.png" width="70" alt="Snow icon" /><br/>Snowy</td>
    <td align="center"><img src="./app/src/main/res/drawable/thunderstorm.png" width="70" alt="Thunderstorm icon" /><br/>Thunderstorm</td>
    <td></td>
  </tr>
</table>

These are the seven weather graphics bundled in the original application, not screenshots or current forecast results.

## System architecture

```mermaid
flowchart TD
    U["User interaction"] --> UI["Jetpack Compose MapScreen"]
    UI --> GM["Google Maps SDK"]
    UI --> VM["MapViewModel"]
    VM --> LP["Fused Location Provider"]
    LP --> VM
    VM --> R["Retrofit weather service"]
    R --> API["Open-Meteo forecast endpoint"]
    API --> J["JSON response / Gson"]
    J --> D["DailyData to WeatherDay mapping"]
    D --> VM
    VM --> S["MapState / StateFlow"]
    S --> UI
    UI --> C["Markers and daily weather cards"]
```

| Component | Responsibility |
| --- | --- |
| [MapScreen.kt](app/src/main/java/com/cs407/climark/ui/screens/MapScreen.kt) | Map, markers, runtime permissions, camera animations and forecast rendering |
| [MapViewModel.kt](app/src/main/java/com/cs407/climark/ui/viewModels/MapViewModel.kt) | Location requests, marker state, API integration, response models and loading/error state |
| [MainActivity.kt](app/src/main/java/com/cs407/climark/MainActivity.kt) | Application entry point and Compose theme |
| [AndroidManifest.xml](app/src/main/AndroidManifest.xml) | Network/location permissions and Maps API-key configuration |

## Engineering highlights

### 1. Location-aware map initialization

Climark requests both fine and coarse location permissions and accepts either grant. The ViewModel initializes Google's Fused Location Provider and asynchronously retrieves its cached last known location using a coroutine-compatible task adapter.

```mermaid
flowchart LR
    A["Launch app"] --> B["Madison fallback camera"]
    B --> C{"Location permission granted?"}
    C -->|No| D["Keep fallback location"]
    C -->|Yes| E["Request last known location"]
    E --> F{"Location available?"}
    F -->|Yes| G["Show blue location marker and center map"]
    F -->|No| D
```

The fallback camera starts at latitude 43.0731, longitude -89.4012, with zoom 12. If a device location is returned, the map centers on it at zoom 15.

The recenter button uses the stored location or fallback coordinates; it does not request a fresh GPS reading. Cached location may be stale or unavailable.

### 2. Marker interaction and application state

The ViewModel stores markers as a list of latitude/longitude pairs. Explicit add and delete modes determine how map taps and marker clicks are handled.

```mermaid
stateDiagram-v2
    [*] --> Browse
    Browse --> AddMode: Add button
    AddMode --> Browse: Tap map / add marker
    Browse --> DeleteMode: Delete button
    DeleteMode --> Browse: Tap marker / remove marker
    DeleteMode --> Browse: Tap empty map
    AddMode --> DeleteMode: Delete button
    DeleteMode --> AddMode: Add button
    Browse --> WeatherPanel: Select marker
    WeatherPanel --> Browse: Tap map or recenter
    WeatherPanel --> AddMode: Add button
    WeatherPanel --> DeleteMode: Delete button
```

This diagram summarizes the primary interactions; the current implementation also permits a marker selection while add mode is active.

User-created markers are red, while the device location is blue. Selecting a user marker initiates a weather request and animates the camera to zoom 15 over 500 milliseconds. Recenter uses a 600-millisecond animation.

### 3. Coordinate-based weather API integration

The application uses Retrofit with Gson to call Open-Meteo's forecast endpoint asynchronously. The selected marker supplies the latitude and longitude directly, avoiding the need for a separate city-name geocoding workflow.

```http
GET https://api.open-meteo.com/v1/forecast
    ?latitude=<latitude>
    &longitude=<longitude>
    &daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weathercode
    &timezone=auto
    &past_days=2
    &forecast_days=4
```

| Request parameter | Purpose |
| --- | --- |
| latitude / longitude | Coordinates of the selected map marker |
| daily | Maximum/minimum temperature, maximum precipitation probability and weather condition code |
| timezone | Automatically select the queried location's time zone |
| past_days | Request two preceding days |
| forecast_days | Request four days, including the current day |

The configured request window is six days: two past days and four days starting with today, subject to the API response. The code does not request an explicit temperature unit; the forecast card displays degree symbols without a Celsius/Fahrenheit label.

The API is contacted when a marker is selected. No historical archive database, weather caching or custom backend is implemented.

### 4. Transforming column-oriented JSON into daily records

The API response represents each daily variable as a separate array. The application converts the parallel arrays into a list of typed `WeatherDay` objects that can be consumed directly by Compose.

```mermaid
flowchart LR
    A["API daily JSON"] --> B["Gson data classes"]
    B --> C["Find minimum array length"]
    C --> D["Combine fields by index"]
    D --> E["List of WeatherDay"]
    E --> F["LazyRow forecast cards"]
```

Taking the minimum of all five array lengths prevents index-out-of-bounds access when the arrays differ in size. It also means extra values in longer arrays are ignored.

Each normalized day contains:

- ISO date
- Maximum temperature
- Minimum temperature
- Maximum precipitation probability
- Weather condition code

The resulting cards show a weekday label, condition graphic, precipitation probability, and high/low temperature. The current day is highlighted using the device's local date.

### 5. Asynchronous requests and reactive rendering

`MapViewModel` exposes a StateFlow of `MapState`, which contains marker positions, current location, interaction modes, selected marker, daily weather records, loading flags and an error field.

```mermaid
sequenceDiagram
    actor User
    participant UI as MapScreen
    participant VM as MapViewModel
    participant API as Open-Meteo
    User->>UI: Select marker
    UI->>VM: Pass coordinates
    VM-->>UI: Set selected marker and loading state
    UI->>UI: Animate map camera
    VM->>API: Request daily weather
    alt Successful response
        API-->>VM: Daily JSON arrays
        VM->>VM: Convert to WeatherDay records
        VM-->>UI: Publish result state
        UI-->>User: Render scrollable forecast
    else Request fails
        API-->>VM: Error
        VM-->>UI: Clear loading and store error
    end
```

Network and location requests run within `viewModelScope`. Compose observes the state with `collectAsStateWithLifecycle()`. This separates the UI from API response processing and keeps loading state explicit.

## Technology stack

| Layer | Technology / declared version |
| --- | --- |
| Language | Kotlin 2.0.21, JVM target 11 |
| UI | Jetpack Compose, Material 3 |
| Mapping | Google Maps Compose 4.4.1 |
| Maps SDK | Play Services Maps 19.0.0 |
| Location | Play Services Location 21.3.0 |
| Networking | Retrofit 3.0.0, Gson converter 3.0.0 |
| Weather data | Open-Meteo forecast API |
| State and concurrency | Android ViewModel, StateFlow, Kotlin coroutines |
| API-key configuration | Maps Platform Secrets Gradle Plugin 2.0.1 |
| Build | Gradle 8.13, Android Gradle Plugin 8.13.0 |
| Android | Declared minimum API 24; compile and target API 36 |

## Repository structure

```text
Android-Maps-Weather-API-App/
├── app/src/main/
│   ├── java/com/cs407/climark/
│   │   ├── MainActivity.kt
│   │   └── ui/
│   │       ├── screens/
│   │       │   └── MapScreen.kt       Map interactions and forecast UI
│   │       ├── viewModels/
│   │       │   └── MapViewModel.kt    State, API models and Retrofit service
│   │       └── theme/                 Compose styling
│   ├── res/drawable/                  Weather condition graphics
│   └── AndroidManifest.xml            Location and network configuration
├── app/build.gradle.kts               Dependencies and secrets configuration
├── local.defaults.properties          Placeholder configuration
├── gradle/                            Build wrapper and version catalog
└── README.md
```

## Run locally

### Prerequisites

- Android Studio, Android SDK 36 and a compatible Gradle runtime (JDK 17 recommended).
- A Google Maps Platform project with Maps SDK for Android enabled and an authorized API key.
- A device or Google Play-enabled emulator. API 26 or later is recommended because the current screen uses Android O date APIs without an explicit lower-version fallback.
- Internet connectivity for maps and weather requests.

```bash
git clone https://github.com/sagoyal22/Android-Maps-Weather-API-App.git
cd Android-Maps-Weather-API-App
```

### Configure the Maps API key

Create a **secrets.properties** file in the repository root:

```properties
MAPS_API_KEY=YOUR_RESTRICTED_MAPS_API_KEY
```

The Secrets Gradle Plugin reads this property and substitutes it into the Android manifest. The committed defaults file contains a placeholder rather than a working key.

Restrict the Maps key to the authorized Android application and signing certificate and the required Maps API. Keep the local secrets file out of version control. The current root ignore file does not explicitly list `secrets.properties`; add a local exclusion before creating the file, for example:

```bash
echo /secrets.properties >> .git/info/exclude
```

No actual API credential is included in this README.

### Build and use

```bash
./gradlew assembleDebug
```

On Windows, use `gradlew.bat assembleDebug`. Alternatively, open the repository in Android Studio, sync Gradle and run the app.

1. Grant location access if you want the map to center on your last known device location.
2. Tap the add-marker button, then tap a point on the map.
3. Tap the new marker to fetch its weather forecast.
4. Scroll horizontally through the daily cards.
5. Use delete mode to remove markers or recenter to return to the stored device location.

## Current scope and future improvements

- Markers are kept in ViewModel memory, not persisted in a local database across process restarts.
- The location lookup uses cached last known location rather than continuous or fresh GPS updates.
- Multiple overlapping forecast requests are not cancelled or checked against the selected marker before publishing results; older responses could overwrite newer data.
- Errors are stored in the ViewModel but are not explicitly presented in the current screen. The snackbar Cancel action is also not handled directly.
- The icon mapping groups several weather-code ranges together (including overcast code 3 under foggy and rain codes under drizzle); refining the mapping and adding explicit temperature units would improve presentation.
- Today highlighting uses the device date rather than the selected location's returned time zone.
- The declared API 24 minimum and screen's API 26 date requirements need reconciliation.
- The repository contains example test scaffolding. This README is based on source inspection, not a verified Android build, live API call or device test.

## Skills demonstrated

REST API integration · Geospatial applications · Kotlin coroutines · JSON data modeling · Reactive state management · Android runtime permissions · Jetpack Compose · API-key configuration

Developed by [Saniya Goyal](https://github.com/sagoyal22) as a CS 407 coursework project.
