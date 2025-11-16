package week10.st991713105.assignment2

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import week10.st991713105.assignment2.ui.theme.Assignment2Theme
import week10.st991713105.assignment2.ui.theme.SensorInfo

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SensorListScreen(sensorManager)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SensorListScreen(sensorManager: SensorManager) {
    // keep a reactive list of sensors
    val sensors = remember { mutableStateListOf<SensorInfo>() }

    // Populate once when composition happens
    LaunchedEffect(sensorManager) {
        sensors.clear()
        val list = sensorManager.getSensorList(Sensor.TYPE_ALL)
        list.forEach { s ->
            sensors.add(
                SensorInfo(
                    name = s.name ?: "Unknown",
                    vendor = s.vendor ?: "Unknown",
                    type = s.type,
                    version = s.version,
                    powerMw = s.power,
                    resolution = s.resolution
                )
            )
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Device sensors") }) }) {
            padding ->
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            // Apply the padding from Scaffold here
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            items(sensors, key = { it.name + it.type }) { sensor ->
                SensorCard(sensor)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SensorCard(sensor: SensorInfo) {
    Card {
        Column(modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)) {
            Text(text = sensor.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(text = "Vendor: ${sensor.vendor}")
            Text(text = "Type: ${sensor.type} | Version: ${sensor.version}")
            Text(text = "Resolution: ${sensor.resolution}")
            Text(text = "Power: ${sensor.powerMw} mA")
        }
    }
}
