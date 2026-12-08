package com.example.bluetoothmanager.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.util.Log
import com.example.bluetoothmanager.data.DeviceCategory
import com.example.bluetoothmanager.data.DeviceConnectionState
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

@SuppressLint("MissingPermission")
class BluetoothProfileManager(private val context: Context) {

    companion object {
        private const val TAG = "BluetoothProfileManager"

        // Hidden profile constant values in android.bluetooth.BluetoothProfile
        const val PROFILE_HID_HOST = 4
        const val PROFILE_HEARING_AID = 21
        const val PROFILE_LE_AUDIO = 22
    }

    private val profileProxies = ConcurrentHashMap<Int, BluetoothProfile>()

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            Log.d(TAG, "Profile connected: profileId=$profile, proxy=$proxy")
            profileProxies[profile] = proxy
        }

        override fun onServiceDisconnected(profile: Int) {
            Log.d(TAG, "Profile disconnected: profileId=$profile")
            profileProxies.remove(profile)
        }
    }

    fun registerProfileProxies(adapter: BluetoothAdapter?) {
        if (adapter == null || !adapter.isEnabled) return

        val profilesToRegister = listOf(
            BluetoothProfile.A2DP,
            BluetoothProfile.HEADSET,
            PROFILE_HID_HOST,
            PROFILE_HEARING_AID,
            PROFILE_LE_AUDIO
        )

        for (profile in profilesToRegister) {
            try {
                adapter.getProfileProxy(context, profileListener, profile)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to get profile proxy for profileId=$profile", e)
            }
        }
    }

    fun unregisterProfileProxies(adapter: BluetoothAdapter?) {
        if (adapter == null) return
        for ((profileId, proxy) in profileProxies) {
            try {
                adapter.closeProfileProxy(profileId, proxy)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to close profile proxy for profileId=$profileId", e)
            }
        }
        profileProxies.clear()
    }

    fun isDeviceConnected(device: BluetoothDevice): Boolean {
        return getDeviceConnectionState(device) == DeviceConnectionState.CONNECTED
    }

    fun getDeviceConnectionState(device: BluetoothDevice): DeviceConnectionState {
        var isConnecting = false
        var isDisconnecting = false

        for ((_, proxy) in profileProxies) {
            try {
                val state = proxy.getConnectionState(device)
                when (state) {
                    BluetoothProfile.STATE_CONNECTED -> return DeviceConnectionState.CONNECTED
                    BluetoothProfile.STATE_CONNECTING -> isConnecting = true
                    BluetoothProfile.STATE_DISCONNECTING -> isDisconnecting = true
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error checking profile state for device ${device.address}", e)
            }
        }

        if (isConnecting) return DeviceConnectionState.CONNECTING
        if (isDisconnecting) return DeviceConnectionState.DISCONNECTING

        // Fallback: check device via reflection isConnected() if available
        try {
            val isConnectedMethod: Method? = device.javaClass.getMethod("isConnected")
            if (isConnectedMethod != null) {
                val connected = isConnectedMethod.invoke(device) as? Boolean
                if (connected == true) return DeviceConnectionState.CONNECTED
            }
        } catch (_: Exception) {
        }

        return DeviceConnectionState.DISCONNECTED
    }

    fun connectDevice(device: BluetoothDevice): Boolean {
        Log.d(TAG, "Attempting to connect to device ${device.name ?: device.address}")
        var success = false

        // Attempt 1: Reflection on profile proxies (A2DP, Headset, HID, etc.)
        for ((profileId, proxy) in profileProxies) {
            try {
                val connectMethod = proxy.javaClass.getMethod("connect", BluetoothDevice::class.java)
                connectMethod.isAccessible = true
                val result = connectMethod.invoke(proxy, device) as? Boolean
                Log.d(TAG, "connect() on profile $profileId returned $result")
                if (result == true) {
                    success = true
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed connect() via profile proxy $profileId: ${e.message}")
            }
        }

        // Attempt 2: Reflection directly on BluetoothDevice.connect() if available
        if (!success) {
            try {
                val connectMethod = device.javaClass.getMethod("connect")
                connectMethod.isAccessible = true
                connectMethod.invoke(device)
                Log.d(TAG, "connect() directly on BluetoothDevice invoked successfully")
                success = true
            } catch (e: Exception) {
                Log.w(TAG, "Failed connect() directly on BluetoothDevice: ${e.message}")
            }
        }

        return success
    }

    fun disconnectDevice(device: BluetoothDevice): Boolean {
        Log.d(TAG, "Attempting to disconnect device ${device.name ?: device.address}")
        var success = false

        // Attempt 1: Reflection on profile proxies
        for ((profileId, proxy) in profileProxies) {
            try {
                val disconnectMethod = proxy.javaClass.getMethod("disconnect", BluetoothDevice::class.java)
                disconnectMethod.isAccessible = true
                val result = disconnectMethod.invoke(proxy, device) as? Boolean
                Log.d(TAG, "disconnect() on profile $profileId returned $result")
                if (result == true) {
                    success = true
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed disconnect() via profile proxy $profileId: ${e.message}")
            }
        }

        // Attempt 2: Reflection directly on BluetoothDevice.disconnect() if available
        if (!success) {
            try {
                val disconnectMethod = device.javaClass.getMethod("disconnect")
                disconnectMethod.isAccessible = true
                disconnectMethod.invoke(device)
                Log.d(TAG, "disconnect() directly on BluetoothDevice invoked successfully")
                success = true
            } catch (e: Exception) {
                Log.w(TAG, "Failed disconnect() directly on BluetoothDevice: ${e.message}")
            }
        }

        return success
    }

    fun removeBond(device: BluetoothDevice): Boolean {
        return try {
            val removeBondMethod = device.javaClass.getMethod("removeBond")
            removeBondMethod.isAccessible = true
            val result = removeBondMethod.invoke(device) as? Boolean
            result == true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to remove bond from device ${device.address}", e)
            false
        }
    }

    fun createBond(device: BluetoothDevice): Boolean {
        return try {
            device.createBond()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create bond with device ${device.address}", e)
            false
        }
    }

    fun determineCategory(device: BluetoothDevice): DeviceCategory {
        val btClass = device.bluetoothClass
        val name = (device.name ?: "").lowercase()

        if (name.contains("headphone") || name.contains("headset") || name.contains("earbud") ||
            name.contains("speaker") || name.contains("soundbar") || name.contains("audio")
        ) {
            return DeviceCategory.AUDIO
        }

        if (name.contains("gamepad") || name.contains("controller") || name.contains("remote") ||
            name.contains("joystick")
        ) {
            return DeviceCategory.GAMEPAD
        }

        if (name.contains("keyboard") || name.contains("mouse") || name.contains("trackpad")) {
            return DeviceCategory.KEYBOARD
        }

        if (btClass != null) {
            val major = btClass.majorDeviceClass
            when (major) {
                android.bluetooth.BluetoothClass.Device.Major.AUDIO_VIDEO -> return DeviceCategory.AUDIO
                android.bluetooth.BluetoothClass.Device.Major.PERIPHERAL -> {
                    val subClass = btClass.deviceClass
                    return if ((subClass and 0x0540) == 0x0540) DeviceCategory.GAMEPAD
                    else if ((subClass and 0x0500) == 0x0500) DeviceCategory.KEYBOARD
                    else DeviceCategory.GAMEPAD
                }
                android.bluetooth.BluetoothClass.Device.Major.PHONE -> return DeviceCategory.PHONE
                android.bluetooth.BluetoothClass.Device.Major.WEARABLE -> return DeviceCategory.WEARABLE
            }
        }

        return DeviceCategory.GENERIC
    }
}
