package com.example.bluetoothmanager.data

import android.bluetooth.BluetoothDevice

enum class DeviceConnectionState {
    CONNECTED,
    CONNECTING,
    DISCONNECTING,
    DISCONNECTED
}

enum class DeviceCategory {
    AUDIO,
    GAMEPAD,
    KEYBOARD,
    PHONE,
    WEARABLE,
    GENERIC
}

data class BluetoothDeviceInfo(
    val address: String,
    val name: String,
    val bondState: Int, // BluetoothDevice.BOND_BONDED, BOND_BONDING, BOND_NONE
    val connectionState: DeviceConnectionState,
    val category: DeviceCategory,
    val rawDevice: BluetoothDevice? = null
)
