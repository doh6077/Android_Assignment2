package week10.st991713105.assignment2

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay
import androidx.core.content.ContextCompat
import week10.st991713105.assignment2.ui.theme.Blue
import week10.st991713105.assignment2.ui.theme.LightBlue
import week10.st991713105.assignment2.ui.theme.Orange
import week10.st991713105.assignment2.ui.theme.Purple

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Get reference to the system SensorManager so we can access hardware sensors.
        val sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager

        // Set the main UI content using Jetpack Compose.
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    // Pass SensorManager down into the composable that builds the dashboard UI.
                    SensorDashboardScreen(sensorManager)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SensorDashboardScreen(sensorManager: SensorManager) {
    // Current Android context (needed for location client and permissions).
    val context = LocalContext.current

    // -------------------------------------------------------------------------
    // State variables for each sensor and for location
    // We store latest readings in MutableState so that the UI recomposes when
    // new sensor / location values arrive.
    // -------------------------------------------------------------------------

    // Latest barometric pressure reading (in hPa). Null means we have no data yet.
    val pressureValue = remember { mutableStateOf<Float?>(null) }

    // Latest light sensor reading (in lux). Null means we have no data yet.
    val lightValue = remember { mutableStateOf<Float?>(null) }

    // Latest accelerometer values on each axis (m/s^2). Null means no data yet.
    val accelX = remember { mutableStateOf<Float?>(null) }
    val accelY = remember { mutableStateOf<Float?>(null) }
    val accelZ = remember { mutableStateOf<Float?>(null) }

    // Latest proximity sensor reading (in cm). Null means we have no data yet.
    val proximityValue = remember { mutableStateOf<Float?>(null) }

    // Latest latitude and longitude from the fused location provider.
    val latitude = remember { mutableStateOf<Double?>(null) }
    val longitude = remember { mutableStateOf<Double?>(null) }

    // -------------------------------------------------------------------------
    // SENSOR EVENT LISTENER (Pressure, Light, Accelerometer, Proximity)
    //
    // DisposableEffect is used so that we register the listener when this
    // composable enters the composition, and cleanly unregister it when the
    // composable leaves the composition (to avoid memory leaks).
    // -------------------------------------------------------------------------
    DisposableEffect(sensorManager) {
        // Implement SensorEventListener to receive callbacks for sensor changes.
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                // event.values contains the latest values for the sensor.
                when (event.sensor.type) {
                    Sensor.TYPE_PRESSURE -> {
                        // event.values[0] is the current pressure in hPa.
                        pressureValue.value = event.values[0]
                    }
                    Sensor.TYPE_LIGHT -> {
                        // event.values[0] is the current light level in lux.
                        lightValue.value = event.values[0]
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        // event.values[0..2] are acceleration along x, y, z axes.
                        accelX.value = event.values[0]
                        accelY.value = event.values[1]
                        accelZ.value = event.values[2]
                    }
                    Sensor.TYPE_PROXIMITY -> {
                        // event.values[0] is the distance from the sensor in cm.
                        proximityValue.value = event.values[0]
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                // Not used in this assignment, but could react to accuracy changes here.
            }
        }

        // Register only the sensors that are available on this device.
        // If a sensor does not exist (null), we simply skip registration.
        sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)?.let {
            sensorManager.registerListener(
                listener, it, SensorManager.SENSOR_DELAY_NORMAL
            )
        }
        sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)?.let {
            sensorManager.registerListener(
                listener, it, SensorManager.SENSOR_DELAY_NORMAL
            )
        }
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensorManager.registerListener(
                listener, it, SensorManager.SENSOR_DELAY_NORMAL
            )
        }
        sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.let {
            sensorManager.registerListener(
                listener, it, SensorManager.SENSOR_DELAY_NORMAL
            )
        }

        // Clean-up block: called when DisposableEffect leaves composition.
        // Here we unregister the listener to stop receiving sensor events.
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    // -------------------------------------------------------------------------
    // LOCATION (Fused Location Provider)
    //
    // We use Google’s FusedLocationProviderClient to periodically read the
    // last known location, then update the latitude/longitude state variables.
    // -------------------------------------------------------------------------
    val fusedLocationClient = remember {
        // Create the location client only once for this composable.
        LocationServices.getFusedLocationProviderClient(context)
    }

    // Check if we already have ACCESS_FINE_LOCATION permission.
    val hasLocationPermission =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    // Launcher that will show the runtime permission dialog and receive result.
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        // We don’t have to do anything here directly.
        // When permission changes, the LaunchedEffect(hasLocationPermission)
        // below will run again and either start or stop location updates.
    }

    // Ask for location permission once when the composable starts, if needed.
    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    // -------------------------------------------------------------------------
    // Periodically poll the last known location, but only if we have permission.
    // This LaunchedEffect runs a coroutine that loops every 5 seconds.
    // -------------------------------------------------------------------------
    LaunchedEffect(hasLocationPermission) {
        if (!hasLocationPermission) return@LaunchedEffect

        while (true) {
            // lastLocation is an asynchronous call; we update the state
            // in the success listener if a location is available.
            fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    latitude.value = loc.latitude
                    longitude.value = loc.longitude
                }
            }
            // Wait 5 seconds before requesting the location again.
            delay(5000)
        }
    }

    // -------------------------------------------------------------------------
    // UI LAYER
    //
    // The Scaffold provides a basic Material layout with a TopAppBar and
    // content area. Inside the content area, we show one card per sensor:
    // Pressure, Light, Acceleration, Proximity, and Location.
    // Each card reads from the state above and auto-updates when values change.
    // -------------------------------------------------------------------------
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Sensor Dashboard") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Apply padding provided by Scaffold (handles insets, etc.).
                .padding(padding)
                // Additional padding inside the content.
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // ------------------- Pressure card -------------------
            SensorCard(
                title = "Pressure",
                value = pressureValue.value?.let { "${it} hPa" } ?: "No data",
                icon = Icons.Filled.Speed,
                containerColor = Color(0xFFFFF59D)
            )

            // ------------------- Light card ----------------------
            SensorCard(
                title = "Light",
                value = lightValue.value?.let { "${it} lx" } ?: "No data",
                icon = Icons.Filled.WbSunny,
                containerColor = Blue
            )

            // ------------------- Acceleration card ---------------
            // If we have values for all three axes, format them ;
            // otherwise show a "No data" message.
            val accelText = if (
                accelX.value != null &&
                accelY.value != null &&
                accelZ.value != null
            ) {
                "x = %.2f, y = %.2f, z = %.2f m/s²".format(
                    accelX.value,
                    accelY.value,
                    accelZ.value
                )
            } else {
                "No data"
            }
            SensorCard(
                title = "Acceleration",
                value = accelText,
                icon = Icons.Filled.Speed,
                containerColor = Orange
            )

            // ------------------- Proximity card ------------------
            SensorCard(
                title = "Proximity",
                value = proximityValue.value?.let { "${it} cm" } ?: "No data",
                icon = Icons.Filled.PhoneIphone,
                // Example of using a custom color outside the theme.
                containerColor = Purple
            )

            // ------------------- Location card -------------------
            // Build a user-friendly string depending on whether we have data
            // and whether location permission is granted.
            val locText = if (latitude.value != null && longitude.value != null) {
                "Lat: %.5f\nLng: %.5f".format(latitude.value, longitude.value)
            } else {
                if (hasLocationPermission) "Getting location…" else "Location permission needed"
            }

            SensorCard(
                title = "Location",
                value = locText,
                icon = Icons.Filled.LocationOn,
                containerColor = LightBlue
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SensorCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color
) {
    // A reusable card component for displaying one sensor’s title, icon,
    // and current value. Used by all of the sensors above.
    Card(
        modifier = Modifier
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // First row: sensor icon + title.
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title
                )
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            // Second line: sensor value or message like "No data".
            Text(
                text = value,
                fontSize = 16.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
