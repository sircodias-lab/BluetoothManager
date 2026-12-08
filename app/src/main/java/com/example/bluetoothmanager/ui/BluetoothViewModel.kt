package com.example.bluetoothmanager.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bluetoothmanager.bluetooth.BluetoothController
import com.example.bluetoothmanager.data.BluetoothDeviceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class BluetoothUiState(
    val pairedDevices: List<BluetoothDeviceInfo> = emptyList(),
    val discoveredDevices: List<BluetoothDeviceInfo> = emptyList(),
    val isScanning: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
    val statusMessage: String? = null
)

class BluetoothViewModel(application: Application) : AndroidViewModel(application) {

    private val controller = BluetoothController(application.applicationContext)

    private val _hasPermissions = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<BluetoothUiState> = combine(
        controller.pairedDevices,
        controller.discoveredDevices,
        controller.isScanning,
        controller.isBluetoothEnabled,
        _hasPermissions,
        _statusMessage
    ) { args: Array<Any?> ->
        val paired = args[0] as List<BluetoothDeviceInfo>
        val discovered = args[1] as List<BluetoothDeviceInfo>
        val isScanning = args[2] as Boolean
        val isEnabled = args[3] as Boolean
        val hasPerms = args[4] as Boolean
        val statusMsg = args[5] as String?

        BluetoothUiState(
            pairedDevices = paired,
            discoveredDevices = discovered,
            isScanning = isScanning,
            isBluetoothEnabled = isEnabled,
            hasPermissions = hasPerms,
            statusMessage = statusMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BluetoothUiState()
    )

    fun onPermissionsResult(granted: Boolean) {
        _hasPermissions.value = granted
        if (granted) {
            controller.start()
        }
    }

    fun refresh() {
        controller.refreshPairedDevices()
    }

    fun startScan() {
        if (controller.startDiscovery()) {
            _statusMessage.value = "Scanning for nearby Bluetooth devices..."
        } else {
            _statusMessage.value = "Unable to start Bluetooth scan."
        }
    }

    fun stopScan() {
        controller.stopDiscovery()
    }

    fun connectDevice(device: BluetoothDeviceInfo) {
        _statusMessage.value = "Connecting to ${device.name}..."
        controller.connectDevice(device)
    }

    fun disconnectDevice(device: BluetoothDeviceInfo) {
        _statusMessage.value = "Disconnecting ${device.name}..."
        controller.disconnectDevice(device)
    }

    fun unpairDevice(device: BluetoothDeviceInfo) {
        _statusMessage.value = "Removing ${device.name}..."
        controller.unpairDevice(device)
    }

    fun pairDevice(device: BluetoothDeviceInfo) {
        _statusMessage.value = "Pairing with ${device.name}..."
        controller.pairDevice(device)
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        controller.stop()
    }
}
