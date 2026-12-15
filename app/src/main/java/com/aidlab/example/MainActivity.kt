/**
 * Created by Michal Baranski on 03.11.2016.
 * Copyright (c) 2016-2024 Aidlab. MIT License.
 */

package com.aidlab.example

import android.Manifest
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.aidlab.sdk.Acquisition
import com.aidlab.sdk.Aidlab
import com.aidlab.sdk.AidlabException
import com.aidlab.sdk.AidlabMeasurement
import com.aidlab.sdk.Discovery
import com.aidlab.sdk.EventType
import com.aidlab.sdk.scan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart.UNDISPATCHED
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class DeviceData(
    val name: String,
    val firmwareRevision: MutableState<String>,
    val hardwareRevision: MutableState<String>,
    val address: MutableState<String>,
    val battery: MutableState<Int?>,
    val wearState: MutableState<String?>,
    val heartRate: MutableState<Int?>,
    val rr: MutableState<Int?>,
    val respirationRate: MutableState<Int?>,
    val skinTemperature: MutableState<Float?>,
    val activity: MutableState<String?>,
    val steps: MutableState<Long>,
    val exercise: MutableState<String?>,
    val ecgSamples: MutableState<List<Float>>,
)

class MainActivity : ComponentActivity() {
    private val devices = mutableStateListOf<Discovery.AidlabResult>()
    private var data by mutableStateOf<DeviceData?>(null)
    private var scanning by mutableStateOf(false)
    private var search: Job? = null
    private var connection: Job? = null
    private var activeDevice: Aidlab? = null
    private val permissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.all { it }) {
                startScan()
            } else {
                message("Bluetooth permission is required")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val current = data
                if (current == null) {
                    DeviceScanScreen(
                        isScanning = scanning,
                        detectedDevices = devices,
                        onScanClick = ::requestPermissions,
                        onStopScanClick = { search?.cancel() },
                        onDeviceClick = ::connect,
                    )
                } else {
                    DeviceDetailsScreen(
                        device = current,
                        onDisconnect = { lifecycleScope.launch { activeDevice?.disconnect() } },
                    )
                }
            }
        }
    }

    override fun onStop() {
        search?.cancel()
        super.onStop()
    }

    private fun requestPermissions() {
        permissions.launch(arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT))
    }

    private fun startScan() {
        if (scanning || connection?.isActive == true) return
        search =
            lifecycleScope.launch {
                scanning = true
                devices.clear()
                try {
                    scan(this@MainActivity)
                        .filterIsInstance<Discovery.AidlabResult>()
                        .collect { devices.add(it) }
                } catch (error: AidlabException) {
                    message("Scan failed: ${error.message}")
                } finally {
                    scanning = false
                }
            }
    }

    private fun connect(result: Discovery.AidlabResult) {
        if (connection?.isActive == true) return
        search?.cancel()
        connection =
            lifecycleScope.launch {
                try {
                    display(result)
                } catch (error: AidlabException) {
                    message(error.message ?: "Connection failed")
                } finally {
                    activeDevice = null
                    result.device.disconnect()
                    data = null
                }
            }
    }

    private suspend fun display(result: Discovery.AidlabResult) =
        coroutineScope {
            val device = result.device
            activeDevice = device
            val ended = async(start = UNDISPATCHED) { device.disconnections.first() }
            launch(start = UNDISPATCHED) { device.errors.collect { message(it.message ?: "Device error") } }
            val current =
                DeviceData(
                    name = result.name ?: "Aidlab",
                    firmwareRevision = mutableStateOf(""),
                    hardwareRevision = mutableStateOf(""),
                    address = mutableStateOf(device.address),
                    battery = mutableStateOf(null),
                    wearState = mutableStateOf(null),
                    heartRate = mutableStateOf(null),
                    rr = mutableStateOf(null),
                    respirationRate = mutableStateOf(null),
                    skinTemperature = mutableStateOf(null),
                    activity = mutableStateOf("Unknown"),
                    steps = mutableStateOf(0L),
                    exercise = mutableStateOf(null),
                    ecgSamples = mutableStateOf(emptyList()),
                )
            observe(device, current)
            device.connect()
            current.firmwareRevision.value = device.firmwareRevision.orEmpty()
            current.hardwareRevision.value = device.hardwareRevision.orEmpty()
            data = current
            val profile = device.capabilities
            val live =
                setOf(
                    AidlabMeasurement.ECG,
                    AidlabMeasurement.HEART_RATE,
                    AidlabMeasurement.RESPIRATION_RATE,
                    AidlabMeasurement.RR,
                    AidlabMeasurement.SKIN_TEMPERATURE,
                    AidlabMeasurement.STEPS,
                ) intersect profile.live
            val events = setOf(EventType.WEAR_STATE, EventType.EXERCISE, EventType.ACTIVITY) intersect profile.events
            device.collect(live = live, store = live intersect profile.store, events = events)
            message("Disconnected: ${ended.await()}")
            coroutineContext.cancelChildren()
        }

    private fun CoroutineScope.observe(
        device: Aidlab,
        current: DeviceData,
    ) {
        val readings = device.measurements
        launch(start = UNDISPATCHED) { device.batteryLevel.collect { current.battery.value = it } }
        launch(start = UNDISPATCHED) {
            readings.heartRate.collect { if (it.acquisition == Acquisition.LIVE) current.heartRate.value = it.bpm }
        }
        launch(start = UNDISPATCHED) {
            readings.rr.collect { if (it.acquisition == Acquisition.LIVE) current.rr.value = it.milliseconds }
        }
        launch(start = UNDISPATCHED) {
            readings.respirationRate.collect {
                if (it.acquisition == Acquisition.LIVE) current.respirationRate.value = it.breathsPerMinute
            }
        }
        launch(start = UNDISPATCHED) {
            readings.skinTemperature.collect {
                if (it.acquisition == Acquisition.LIVE) current.skinTemperature.value = it.celsius
            }
        }
        launch(start = UNDISPATCHED) {
            readings.steps.collect { if (it.acquisition == Acquisition.LIVE) current.steps.value += it.count }
        }
        launch(start = UNDISPATCHED) {
            val samples = ArrayDeque<Float>()
            var nextDraw = 0L
            readings.ecg.collect {
                if (it.acquisition == Acquisition.LIVE) {
                    samples.addLast(it.volts)
                    if (samples.size > 2000) samples.removeFirst()
                    if (it.timestampMs >= nextDraw) {
                        nextDraw = it.timestampMs + 33
                        current.ecgSamples.value = samples.toList()
                    }
                }
            }
        }
        launch(start = UNDISPATCHED) {
            device.events.wearState.collect {
                if (it.acquisition == Acquisition.LIVE) current.wearState.value = it.details.wearState.toString()
            }
        }
        launch(start = UNDISPATCHED) {
            device.events.exercise.collect {
                if (it.acquisition == Acquisition.LIVE) current.exercise.value = it.details.exercise.toString()
            }
        }
        observeActivity(device, current)
    }

    private fun CoroutineScope.observeActivity(
        device: Aidlab,
        current: DeviceData,
    ) {
        launch(start = UNDISPATCHED) {
            var activeActivityId: Any? = null
            device.events.activity.collect {
                if (it.acquisition == Acquisition.LIVE) {
                    if (it.endMs == null) {
                        activeActivityId = it.id
                        current.activity.value = it.details.activity.toString()
                    } else if (it.id == activeActivityId) {
                        activeActivityId = null
                        current.activity.value = "Unknown"
                    }
                }
            }
        }
    }

    private fun message(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }
}
