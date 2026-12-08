package com.example.bluetoothmanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bluetoothmanager.data.BluetoothDeviceInfo
import com.example.bluetoothmanager.data.DeviceCategory
import com.example.bluetoothmanager.data.DeviceConnectionState

@Composable
fun TvDeviceCard(
    device: BluetoothDeviceInfo,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onUnpair: () -> Unit,
    onPair: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isCardFocused by remember { mutableStateOf(false) }

    val borderColor = if (isCardFocused) MaterialTheme.colorScheme.primary else Color.Transparent
    val borderWidth = if (isCardFocused) 2.dp else 0.dp

    Card(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isCardFocused = it.hasFocus }
            .border(borderWidth, borderColor, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCardFocused)
                MaterialTheme.colorScheme.surfaceVariant
            else
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isCardFocused) 8.dp else 2.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Category Icon
                val icon = when (device.category) {
                    DeviceCategory.AUDIO -> Icons.Default.Headset
                    DeviceCategory.GAMEPAD -> Icons.Default.SportsEsports
                    DeviceCategory.KEYBOARD -> Icons.Default.Keyboard
                    DeviceCategory.PHONE -> Icons.Default.PhoneAndroid
                    DeviceCategory.WEARABLE -> Icons.Default.Watch
                    DeviceCategory.GENERIC -> Icons.Default.Bluetooth
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.padding(end = 16.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = device.category.name,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Column {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = device.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    StatusBadge(connectionState = device.connectionState)
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Action Buttons
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val isPaired = device.bondState == android.bluetooth.BluetoothDevice.BOND_BONDED

                if (isPaired) {
                    when (device.connectionState) {
                        DeviceConnectionState.CONNECTED -> {
                            TvActionButton(
                                onClick = onDisconnect,
                                text = "Disconnect",
                                isDestructive = true
                            )
                        }
                        else -> {
                            TvActionButton(
                                onClick = onConnect,
                                text = "Connect",
                                isPrimary = true
                            )
                        }
                    }

                    TvActionButton(
                        onClick = onUnpair,
                        text = "Unpair",
                        isSecondary = true
                    )
                } else {
                    TvActionButton(
                        onClick = onPair,
                        text = "Pair",
                        isPrimary = true
                    )
                }
            }
        }
    }
}

@Composable
fun TvActionButton(
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    isSecondary: Boolean = false,
    isDestructive: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }

    val containerColor = when {
        isFocused -> if (isDestructive) Color(0xFFD32F2F) else Color(0xFF2196F3)
        isDestructive -> MaterialTheme.colorScheme.errorContainer
        isSecondary -> MaterialTheme.colorScheme.secondaryContainer
        isPrimary -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

    val contentColor = when {
        isFocused -> Color.White
        isDestructive -> MaterialTheme.colorScheme.onErrorContainer
        isSecondary -> MaterialTheme.colorScheme.onSecondaryContainer
        isPrimary -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    val border = if (isFocused) BorderStroke(3.dp, Color.White) else BorderStroke(1.dp, Color.Transparent)

    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused },
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        border = border,
        tonalElevation = if (isFocused) 8.dp else 2.dp
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Bold,
                fontSize = 15.sp
            ),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

@Composable
fun StatusBadge(connectionState: DeviceConnectionState) {
    val (bgColor, textColor, label) = when (connectionState) {
        DeviceConnectionState.CONNECTED -> Triple(
            Color(0xFF1B5E20), // Dark green
            Color(0xFF81C784), // Light green
            "Connected"
        )
        DeviceConnectionState.CONNECTING -> Triple(
            Color(0xFFF57F17), // Dark yellow
            Color(0xFFFFF59D), // Light yellow
            "Connecting..."
        )
        DeviceConnectionState.DISCONNECTING -> Triple(
            Color(0xFFE65100), // Dark orange
            Color(0xFFFFCC80), // Light orange
            "Disconnecting..."
        )
        DeviceConnectionState.DISCONNECTED -> Triple(
            Color(0xFF37474F), // Dark grey
            Color(0xFFB0BEC5), // Light grey
            "Disconnected"
        )
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor
    ) {
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
