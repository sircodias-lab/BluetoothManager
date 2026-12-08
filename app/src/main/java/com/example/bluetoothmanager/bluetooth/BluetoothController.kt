package com.example.bluetoothmanager.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import com.example.bluetoothmanager.data.BluetoothDeviceInfo
import com.example.bluetoothmanager.data.DeviceCategory
import com.example.bluetoothmanager.data.DeviceConnectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@SuppressLint("MissingPermission")
class BluetoothController(private val context: Context) {

    companion object {
        private const val TAG = "BluetoothController"
    }

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val profileManager = BluetoothProfileManager(context)

    private val _pairedDevices = MutableStateFlow<List<BluetoothDeviceInfo>>(emptyList())
    val pairedDevices: StateFlow<List<BluetoothDeviceInfo>> = _pairedDevices.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<BluetoothDeviceInfo>>(emptyList())
    val discoveredDevices: StateFlow<List<BluetoothDeviceInfo>> = _discoveredDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _isBluetoothEnabled = MutableStateFlow(adapter?.isEnabled == true)
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            Log.d(TAG, "Broadcast received: $action")

            when (action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }

                    device?.let { handleDeviceDiscovered(it) }
                }

                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _isScanning.value = true
                }

                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                }

                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val enabled = state == BluetoothAdapter.STATE_ON
                    _isBluetoothEnabled.value = enabled
                    if (enabled) {
                        profileManager.registerProfileProxies(adapter)
                        refreshPairedDevices()
                    } else {
                        profileManager.unregisterProfileProxies(adapter)
                        _pairedDevices.value = emptyList()
                        _discoveredDevices.value = emptyList()
                    }
                }

                BluetoothDevice.ACTION_BOND_STATE_CHANGED,
                BluetoothDevice.ACTION_ACL_CONNECTED,
                BluetoothDevice.ACTION_ACL_DISCONNECTED,
                BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED -> {
                    refreshPairedDevices()
                }
            }
        }
    }

    fun start() {
        Log.d(TAG, "Starting BluetoothController")
        _isBluetoothEnabled.value = adapter?.isEnabled == true

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
        }
        context.registerReceiver(receiver, filter)

        adapter?.let {
            profileManager.registerProfileProxies(it)
        }
        refreshPairedDevices()
    }

    fun stop() {
        Log.d(TAG, "Stopping BluetoothController")
        try {
            context.unregisterReceiver(receiver)
        } catch (e: Exception) {
            Log.w(TAG, "Receiver not registered or already unregistered", e)
        }
        stopDiscovery()
        adapter?.let {
            profileManager.unregisterProfileProxies(it)
        }
    }

    fun refreshPairedDevices() {
        val currentAdapter = adapter ?: return
        if (!currentAdapter.isEnabled) {
            _pairedDevices.value = emptyList()
            return
        }

        try {
            val bonded = currentAdapter.bondedDevices ?: emptySet()
            val list = bonded.map { device ->
                val connState = profileManager.getDeviceConnectionState(device)
                val category = profileManager.determineCategory(device)
                val name = getDeviceName(device)

                BluetoothDeviceInfo(
                    address = device.address,
                    name = name,
                    bondState = device.bondState,
                    connectionState = connState,
                    category = category,
                    rawDevice = device
                )
            }
            _pairedDevices.value = list
        } catch (e: Exception) {
            Log.e(TAG, "Error refreshing paired devices", e)
        }
    }

    private fun handleDeviceDiscovered(device: BluetoothDevice) {
        if (device.bondState == BluetoothDevice.BOND_BONDED) {
            return
        }

        val name = getDeviceName(device)
        if (name.isBlank() || name == device.address) {
            // Filter out unnamed Bluetooth LE beacons / non-connectable targets if preferred
        }

        val category = profileManager.determineCategory(device)
        val info = BluetoothDeviceInfo(
            address = device.address,
            name = name.ifBlank { "Unknown Device (${device.address.takeLast(5)})" },
            bondState = device.bondState,
            connectionState = DeviceConnectionState.DISCONNECTED,
            category = category,
            rawDevice = device
        )

        _discoveredDevices.update { list ->
            if (list.any { it.address == device.address }) {
                list.map { if (it.address == device.address) info else it }
            } else {
                list + info
            }
        }
    }

    fun startDiscovery(): Boolean {
        val currentAdapter = adapter ?: return false
        if (!currentAdapter.isEnabled) return false

        _discoveredDevices.value = emptyList()
        if (currentAdapter.isDiscovering) {
            currentAdapter.cancelDiscovery()
        }
        return currentAdapter.startDiscovery()
    }

    fun stopDiscovery() {
        val currentAdapter = adapter ?: return
        if (currentAdapter.isDiscovering) {
            currentAdapter.cancelDiscovery()
        }
        _isScanning.value = false
    }

    fun connectDevice(info: BluetoothDeviceInfo): Boolean {
        val device = info.rawDevice ?: adapter?.getRemoteDevice(info.address) ?: return false
        val success = profileManager.connectDevice(device)
        refreshPairedDevices()
        return success
    }

    fun disconnectDevice(info: BluetoothDeviceInfo): Boolean {
        val device = info.rawDevice ?: adapter?.getRemoteDevice(info.address) ?: return false
        val success = profileManager.disconnectDevice(device)
        refreshPairedDevices()
        return success
    }

    fun unpairDevice(info: BluetoothDeviceInfo): Boolean {
        val device = info.rawDevice ?: adapter?.getRemoteDevice(info.address) ?: return false
        val success = profileManager.removeBond(device)
        refreshPairedDevices()
        return success
    }

    fun pairDevice(info: BluetoothDeviceInfo): Boolean {
        val device = info.rawDevice ?: adapter?.getRemoteDevice(info.address) ?: return false
        return profileManager.createBond(device)
    }

    private fun getDeviceName(device: BluetoothDevice): String {
        return try {
            val name = device.name
            if (!name.isNullOrBlank()) name else device.address
        } catch (_: Exception) {
            device.address
        }
    }
}
